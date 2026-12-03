import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { api, connect, getToken, onSessionLost, setToken } from './api/client.js';

// ---------------- session: which backend answered, the campus office's login, this browser's details ----------------

const SessionContext = createContext(null);
const PROFILE_KEY = 'foodsaver.profile';

/**
 * What this browser remembers to fill in forms faster: the name you reserve with, and who you
 * share as. It is only a convenience: Java keeps the real records, tied to the device key.
 */
function readProfile() {
  try {
    return JSON.parse(localStorage.getItem(PROFILE_KEY) || '{}') || {};
  } catch {
    return {};
  }
}

export function SessionProvider({ children }) {
  const [status, setStatus] = useState(null); // /api/status
  const [user, setUser] = useState(null); // only ever the campus office (admin)
  const [ready, setReady] = useState(false);
  const [notice, setNotice] = useState(null); // e.g. "session ended" message for the sign-in screen
  const [profile, setProfileState] = useState(readProfile);

  useEffect(() => {
    let alive = true;
    (async () => {
      const st = await connect();
      if (!alive) return;
      setStatus(st);
      if (getToken()) {
        try {
          const { user: me } = await api('GET', '/api/me');
          if (alive) setUser(me);
        } catch {
          setToken(null);
        }
      }
      if (alive) setReady(true);
    })();
    const off = onSessionLost((error) => {
      setUser(null);
      setNotice(error); // { exception, message }: shown on the sign-in page as an errata slip
    });
    return () => {
      alive = false;
      off();
    };
  }, []);

  const refreshStatus = useCallback(async () => {
    try {
      setStatus(await api('GET', '/api/status'));
    } catch {
      /* keep the last known status */
    }
  }, []);

  const login = useCallback(async (id, pin) => {
    const res = await api('POST', '/api/login', { id, pin });
    setToken(res.token);
    setUser(res.user);
    setNotice(null);
    return res.user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api('POST', '/api/logout');
    } catch {
      /* already gone */
    }
    setToken(null);
    setUser(null);
  }, []);

  const setProfile = useCallback((changes) => {
    setProfileState((old) => {
      const next = { ...old, ...changes };
      try {
        localStorage.setItem(PROFILE_KEY, JSON.stringify(next));
      } catch {
        /* private mode: forgotten when the tab closes */
      }
      return next;
    });
  }, []);

  const value = useMemo(
    () => ({ status, user, ready, notice, setNotice, login, logout, refreshStatus, profile, setProfile }),
    [status, user, ready, notice, login, logout, refreshStatus, profile, setProfile],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export const useSession = () => useContext(SessionContext);

// ---------------- toasts: short confirmations after an action ----------------

const ToastContext = createContext(() => {});

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const nextId = useRef(1);

  const push = useCallback((text, tone = 'ok') => {
    const id = nextId.current++;
    setToasts((list) => [...list.slice(-2), { id, text, tone, leaving: false }]);
    setTimeout(() => setToasts((list) => list.map((t) => (t.id === id ? { ...t, leaving: true } : t))), 4200);
    setTimeout(() => setToasts((list) => list.filter((t) => t.id !== id)), 4500);
  }, []);

  return (
    <ToastContext.Provider value={push}>
      {children}
      <div className="toasts" role="status" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className={`toast toast-${t.tone}${t.leaving ? ' is-leaving' : ''}`}>
            {t.text}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);
