// Display helpers only. Prices, discounts and every rule come from the Java backend.

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const pad = (n) => String(n).padStart(2, '0');

export const money = (n) => 'RM' + (Number(n) || 0).toFixed(2);

/** "2026-12-02T18:30" (Java LocalDateTime, local time) -> Date */
export function parseLocal(iso) {
  if (!iso) return null;
  const [d, t = '00:00'] = iso.split('T');
  const [y, m, day] = d.split('-').map(Number);
  const [hh, mm, ss = 0] = t.split(':').map(Number);
  return new Date(y, m - 1, day, hh, mm, ss);
}

export const toMs = (iso) => (iso ? parseLocal(iso).getTime() : null);
export const clock = (iso) => {
  const d = parseLocal(iso);
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
};
export const dayMonth = (iso) => {
  const d = parseLocal(iso);
  return `${d.getDate()} ${MONTHS[d.getMonth()]}`;
};

/** "18:30", "tomorrow 03:55" or "5 Dec 23:59", relative to now (ms). */
export function when(iso, now) {
  const d = parseLocal(iso);
  const today = new Date(now);
  const sameDay = (a, b) => a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
  if (sameDay(d, today)) return clock(iso);
  const tomorrow = new Date(now);
  tomorrow.setDate(tomorrow.getDate() + 1);
  if (sameDay(d, tomorrow)) return `tomorrow ${clock(iso)}`;
  const yesterday = new Date(now);
  yesterday.setDate(yesterday.getDate() - 1);
  if (sameDay(d, yesterday)) return `yesterday ${clock(iso)}`;
  return `${dayMonth(iso)} ${clock(iso)}`;
}

/** 42 -> "42 min", 130 -> "2 h 10 min", 3000 -> "2 days" */
export function duration(minutes) {
  const m = Math.max(0, Math.round(minutes));
  if (m < 1) return 'under a minute';
  if (m < 60) return `${m} min`;
  if (m < 24 * 60) {
    const h = Math.floor(m / 60);
    const r = m % 60;
    return r ? `${h} h ${r} min` : `${h} h`;
  }
  const days = Math.floor(m / (24 * 60));
  return days === 1 ? '1 day' : `${days} days`;
}

export const kg = (n) => `${(Number(n) || 0).toFixed(2)} kg`;
export const plural = (n, one, many = one + 's') => `${n} ${n === 1 ? one : many}`;

/** Date (ms) -> "2026-12-02T18:30", the same shape Java sends. */
export function toIso(ms) {
  const d = new Date(ms);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** "today", "tomorrow" or "5 Dec", relative to now (ms). */
export function dayLabel(iso, now) {
  const d = parseLocal(iso);
  const start = new Date(now);
  start.setHours(0, 0, 0, 0);
  const days = Math.round((new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime() - start.getTime()) / 86_400_000);
  if (days === 0) return 'today';
  if (days === 1) return 'tomorrow';
  return dayMonth(iso);
}

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

/** "2026-12-25" (Java LocalDate) -> "Fri 25 Dec" */
export function shortDay(date) {
  const d = parseLocal(date);
  return `${WEEKDAYS[d.getDay()]} ${d.getDate()} ${MONTHS[d.getMonth()]}`;
}

/** One day -> "Fri 25 Dec"; a range -> "30 Nov to 6 Dec". */
export function dateRange(start, end) {
  if (start === end) return shortDay(start);
  return `${dayMonth(start)} to ${dayMonth(end)}`;
}

/** Crowd effect in percent -> "−50%", "+20%" or "usual" (real minus sign). */
export function signedPercent(n) {
  if (n === 0) return 'usual';
  return `${n < 0 ? '−' : '+'}${Math.abs(n)}%`;
}

/** Portions difference -> "−32", "+7" or "same". */
export function signed(n) {
  if (n === 0) return 'same';
  return `${n < 0 ? '−' : '+'}${Math.abs(n)}`;
}
