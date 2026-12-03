import { useCallback, useEffect, useRef, useState } from 'react';
import { api, serverNow } from '../api/client.js';

/** The server's clock, ticking every 15 s, for countdowns and the price line marker. */
export function useNow(intervalMs = 15_000) {
  const [now, setNow] = useState(serverNow);
  useEffect(() => {
    const id = setInterval(() => setNow(serverNow()), intervalMs);
    return () => clearInterval(id);
  }, [intervalMs]);
  return now;
}

/**
 * Loads one GET route and keeps it fresh: on mount, every `refreshMs`, when the tab
 * comes back into view, and whenever reload() is called.
 */
export function useApi(path, params, { refreshMs = 30_000, enabled = true } = {}) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(enabled);
  const key = path + '?' + new URLSearchParams(params || {}).toString();
  const keyRef = useRef(key);
  keyRef.current = key;

  const reload = useCallback(async () => {
    if (!enabled) return;
    const asked = key;
    try {
      const body = await api('GET', path, params || {});
      if (keyRef.current === asked) {
        setData(body);
        setError(null);
      }
    } catch (e) {
      if (keyRef.current === asked) setError(e);
    } finally {
      if (keyRef.current === asked) setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, enabled]);

  useEffect(() => {
    setLoading(true);
    reload();
    if (!refreshMs) return undefined;
    const id = setInterval(reload, refreshMs);
    const onVisible = () => document.visibilityState === 'visible' && reload();
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      clearInterval(id);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [reload, refreshMs]);

  return { data, error, loading, reload, setData };
}

/** Runs one action (a POST), tracking busy state and the last error. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const run = useCallback(async (fn) => {
    setBusy(true);
    setError(null);
    try {
      return await fn();
    } catch (e) {
      setError(e);
      return undefined;
    } finally {
      setBusy(false);
    }
  }, []);
  return { busy, error, setError, run };
}

/** true when the user asked the OS for reduced motion. */
export function useReducedMotion() {
  const query = '(prefers-reduced-motion: reduce)';
  const [reduced, setReduced] = useState(() => window.matchMedia?.(query).matches ?? false);
  useEffect(() => {
    const mq = window.matchMedia?.(query);
    if (!mq) return undefined;
    const on = () => setReduced(mq.matches);
    mq.addEventListener('change', on);
    return () => mq.removeEventListener('change', on);
  }, []);
  return reduced;
}
