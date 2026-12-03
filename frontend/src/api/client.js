// How the GUI talks to the Java backend.
//
// Every action is one HTTP request to WebServer.java / ApiHandler.java:
//   GET  /api/items?q=nasi&max=6          (query string)
//   POST /api/reserve                     (form body: itemId=F001&portions=2&name=Aina)
//   POST /api/photos                      (body: the photo itself, already shrunk in the browser)
//
// Nobody logs in to share or reserve food. Instead, this browser makes up a long random
// "device key" the first time it opens the app and sends it with every request (X-Device).
// Java remembers which food and which pickups belong to that key. Only the campus office
// logs in; its session token goes in X-Session.
// The answer is JSON built by JsonWriter.java. When a Java method throws one of
// our custom exceptions, the answer has { error, exception } and an HTTP error
// status, and we throw an ApiError carrying the exception's class name.
//
// When no Java backend answers (for example on GitHub Pages), the page switches
// to demo mode: demo.js answers the same requests in the browser with sample data.

const TOKEN_KEY = 'foodsaver.session';
const DEVICE_KEY = 'foodsaver.device';

let mode = null;     // 'java' | 'demo'
let base = '';       // '' = same server that served this page
let demo = null;     // demo backend, only loaded in demo mode
let serverOffset = 0; // server clock minus this computer's clock, in ms
const sessionLostListeners = new Set();

export class ApiError extends Error {
  constructor(message, exception, status) {
    super(message);
    this.exception = exception; // e.g. "InsufficientStockException"
    this.status = status;       // HTTP status, 0 when the backend could not be reached
  }
}

export function getMode() {
  return mode;
}

export function getBase() {
  return base || window.location.origin;
}

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else localStorage.removeItem(TOKEN_KEY);
  } catch {
    /* private mode: the session simply won't survive a reload */
  }
}

let deviceKey = null;

/** This browser's private device key: 32 random characters, made once and kept in localStorage. */
export function getDeviceKey() {
  if (deviceKey) return deviceKey;
  try {
    deviceKey = localStorage.getItem(DEVICE_KEY);
  } catch {
    /* private mode */
  }
  if (!deviceKey || !/^[A-Za-z0-9_-]{16,64}$/.test(deviceKey)) {
    const bytes = crypto.getRandomValues(new Uint8Array(24));
    deviceKey = btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    try {
      localStorage.setItem(DEVICE_KEY, deviceKey);
    } catch {
      /* the key then lasts until the tab closes */
    }
  }
  return deviceKey;
}

/** Where to load a listing's photo from: sample photos ship with the page, uploads come from Java. */
export function photoUrl(photo) {
  if (!photo) return null;
  if (photo.startsWith('data:') || photo.startsWith('blob:')) return photo; // demo mode keeps photos in the browser
  if (photo.startsWith('photos/') && base) return `${base}/${photo}`;
  return photo;
}

export function onSessionLost(listener) {
  sessionLostListeners.add(listener);
  return () => sessionLostListeners.delete(listener);
}

/** Current time on the server's clock (ms). */
export function serverNow() {
  return Date.now() + serverOffset;
}

function noteServerTime(body) {
  if (body && typeof body.serverTime === 'string') {
    const [d, t] = body.serverTime.split('T');
    const [y, m, day] = d.split('-').map(Number);
    const [hh, mm] = t.split(':').map(Number);
    const server = new Date(y, m - 1, day, hh, mm, 0).getTime();
    // serverTime is rounded down to the minute, so keep the clock from running behind it
    const offset = server - Date.now();
    if (Math.abs(offset - serverOffset) > 60_000 || offset > serverOffset) serverOffset = offset;
  }
}

/** Finds the backend. Returns the /api/status answer. */
export async function connect() {
  const params = new URLSearchParams(window.location.search);
  const apiParam = params.get('api'); // e.g. ?api=http://localhost:8080 from a GitHub Pages copy
  if (apiParam) base = apiParam.replace(/\/+$/, '');
  if (params.get('demo') !== '1') {
    try {
      const res = await fetch(base + '/api/status', { cache: 'no-store' });
      const body = await res.json();
      if (body && body.mode === 'java') {
        mode = 'java';
        noteServerTime(body);
        return body;
      }
    } catch {
      /* no Java backend here */
    }
  }
  const { createDemoBackend } = await import('./demo.js');
  demo = createDemoBackend();
  mode = 'demo';
  const status = demo.handle('GET', '/api/status', {}, null, getDeviceKey()).body;
  noteServerTime(status);
  return status;
}

/** Calls one API route. Throws ApiError on any problem. */
export async function api(method, path, params = {}) {
  const token = getToken();
  let status;
  let body;

  if (mode === 'demo') {
    ({ status, body } = demo.handle(method, path, params, token, getDeviceKey()));
  } else {
    const clean = {};
    for (const [k, v] of Object.entries(params)) if (v !== undefined && v !== null) clean[k] = String(v);
    const encoded = new URLSearchParams(clean).toString();
    let url = base + path;
    const init = { method, headers: { 'X-Device': getDeviceKey() }, cache: 'no-store' };
    if (token) init.headers['X-Session'] = token;
    if (method === 'GET') {
      if (encoded) url += '?' + encoded;
    } else {
      init.headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
      init.body = encoded;
    }
    let res;
    try {
      res = await fetch(url, init);
    } catch {
      throw new ApiError(
        'The Java backend is not answering. Start it again (java -cp out foodsaver.Main) and retry.',
        'ConnectionError',
        0,
      );
    }
    status = res.status;
    body = await res.json().catch(() => ({ error: 'The backend sent something that is not JSON.', exception: 'HttpError' }));
  }

  if (status >= 400) {
    if (status === 401 && token) {
      setToken(null);
      const lost = { exception: body.exception || 'AccessDeniedException', message: body.error || 'Please log in again.' };
      sessionLostListeners.forEach((fn) => fn(lost));
    }
    throw new ApiError(body.error || 'Something went wrong.', body.exception || 'HttpError', status);
  }
  noteServerTime(body);
  return body;
}

/**
 * Sends a photo (a JPEG Blob from lib/image.js) and returns its path, e.g. "photos/P0003.jpg",
 * to pass as `photo` when sharing the food. Demo mode keeps it in this browser instead.
 */
export async function uploadPhoto(blob) {
  if (mode === 'demo') {
    const dataUrl = await new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.onerror = () => reject(reader.error);
      reader.readAsDataURL(blob);
    });
    const { status, body } = demo.handle('POST', '/api/photos', { data: dataUrl }, null, getDeviceKey());
    if (status >= 400) throw new ApiError(body.error, body.exception, status);
    return body.photo;
  }
  let res;
  try {
    res = await fetch(base + '/api/photos', {
      method: 'POST',
      headers: { 'X-Device': getDeviceKey(), 'Content-Type': blob.type || 'image/jpeg' },
      body: blob,
      cache: 'no-store',
    });
  } catch {
    throw new ApiError('The Java backend is not answering, so the photo was not sent.', 'ConnectionError', 0);
  }
  const body = await res.json().catch(() => ({ error: 'The backend sent something that is not JSON.', exception: 'HttpError' }));
  if (res.status >= 400) throw new ApiError(body.error || 'The photo was not saved.', body.exception || 'HttpError', res.status);
  return body.photo;
}

/** Wipes the demo data back to the sample set (demo mode only). */
export function resetDemo() {
  if (demo) demo.reset();
}
