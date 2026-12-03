import { useEffect, useRef, useState } from 'react';
import { clock, dayLabel, duration, money, toIso, toMs, when } from '../lib/format.js';

const HOLD_MS = 1400; // how long a preview stays after you let go, before the dot glides back to now

/**
 * The price line: the food's discount schedule drawn as a rail line.
 * Each stop is one step of the schedule that Java computed (FoodItem.getStepPercents /
 * getStepStarts, different for cooked and packaged food). The yellow marker is "now":
 * it slides along the line as closing time gets closer.
 *
 * It is also a slider: drag the marker (or tap the line, or use the arrow keys) to see the
 * price at a later time, from now up to closing time. Letting go glides it back to now. The prices it shows are the
 * step prices Java sent; nothing is calculated here.
 */
export function PriceLine({ item, now, size = 'm' }) {
  const steps = item.steps || [];
  const n = steps.length;
  const starts = steps.map((s) => toMs(s.startsAt));
  const listed = toMs(item.listedAt);
  const end = toMs(item.expiresAt);
  const ended = now >= end || !item.available;
  const interactive = !ended && n > 0;

  const trackRef = useRef(null);
  const holdTimer = useRef(0);
  const [scrub, setScrub] = useState(null); // 0..1 while previewing another time, null = showing now
  const [dragging, setDragging] = useState(false);
  useEffect(() => () => clearTimeout(holdTimer.current), []);

  // which stop are we on now (display only; the price itself comes from Java)
  let cur = 0;
  for (let i = 1; i < n; i++) if (now >= starts[i]) cur = i;
  const segStart = Math.max(starts[cur], listed);
  const segEnd = cur + 1 < n ? starts[cur + 1] : end;
  const p = segEnd > segStart ? Math.min(1, Math.max(0, (now - segStart) / (segEnd - segStart))) : 1;
  const nowPos = ended && now >= end ? 1 : (cur + p) / n;

  const pos = scrub ?? nowPos; // where the marker is drawn, 0..1
  const shownStep = scrub === null ? cur : Math.min(n - 1, Math.max(0, Math.floor(scrub * n + 1e-9)));
  const line = item.type === 'COOKED' ? 'line-cooked' : 'line-packaged';
  const deal = item.customDiscount > item.ruleDiscount;

  const endLabel = item.type === 'COOKED' ? `Closes ${when(item.expiresAt, now)}` : `Best before ${dayLabel(item.expiresAt, now)}`;
  const next = item.nextStep >= 0 ? steps[item.nextStep] : null;
  const label =
    `${item.discount}% off now.` +
    (next && !deal ? ` Next ${next.percent}% off at ${clock(next.startsAt)}.` : '') +
    ` ${endLabel}.`;

  /** The time a point on the line stands for (each stop's stretch of line covers its own time span). */
  function timeAt(f) {
    if (f >= 1) return end;
    const i = Math.min(n - 1, Math.floor(f * n));
    const a = Math.max(starts[i], listed);
    const b = i + 1 < n ? starts[i + 1] : end;
    return b > a ? a + (f * n - i) * (b - a) : a;
  }

  function preview(f) {
    const step = steps[Math.min(n - 1, Math.floor(f * n))];
    const t = timeAt(f);
    const time = item.type === 'COOKED' ? when(toIso(t), now) : dayLabel(toIso(t), now);
    if (f >= 1) return { time, text: item.type === 'COOKED' ? 'closes' : 'best before', spoken: `${endLabel}.` };
    const pct = Math.min(80, Math.max(step.percent, item.customDiscount));
    const isNow = Math.abs(f - nowPos) < 0.004;
    return {
      time: isNow ? 'Now' : time,
      text: `${money(step.price)} · ${pct}% off`,
      spoken: `${isNow ? 'Now' : `At ${time}`}: ${money(step.price)}, ${pct}% off.`,
    };
  }
  const shown = interactive && scrub !== null ? preview(scrub) : null;

  function fractionAt(clientX) {
    const r = trackRef.current.getBoundingClientRect();
    return Math.min(1, Math.max(nowPos, (clientX - r.left) / r.width)); // the past can't be previewed
  }
  function holdThenReturn() {
    clearTimeout(holdTimer.current);
    holdTimer.current = setTimeout(() => setScrub(null), HOLD_MS);
  }

  function onPointerDown(e) {
    if (!interactive || (e.pointerType === 'mouse' && e.button !== 0)) return;
    clearTimeout(holdTimer.current);
    e.currentTarget.setPointerCapture(e.pointerId);
    setScrub(fractionAt(e.clientX));
  }
  function onPointerMove(e) {
    if (!e.currentTarget.hasPointerCapture?.(e.pointerId)) return;
    setDragging(true);
    setScrub(fractionAt(e.clientX));
  }
  function onPointerEnd(e) {
    if (!e.currentTarget.hasPointerCapture?.(e.pointerId) && !dragging) return;
    setDragging(false);
    holdThenReturn();
  }
  function onKeyDown(e) {
    if (!interactive) return;
    const stops = [nowPos, ...steps.map((_, i) => i / n).filter((s) => s > nowPos + 1e-6), 1];
    let to = null;
    if (e.key === 'ArrowRight' || e.key === 'ArrowUp') to = stops.find((s) => s > pos + 1e-6) ?? 1;
    else if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') to = [...stops].reverse().find((s) => s < pos - 1e-6) ?? nowPos;
    else if (e.key === 'Home') to = nowPos;
    else if (e.key === 'End') to = 1;
    else if (e.key === 'Escape' && scrub !== null) {
      e.preventDefault();
      clearTimeout(holdTimer.current);
      setScrub(null);
      return;
    }
    if (to === null) return;
    e.preventDefault();
    clearTimeout(holdTimer.current); // keyboard previews stay until Escape or focus leaves
    setScrub(to);
  }
  function onBlur() {
    if (dragging) return;
    clearTimeout(holdTimer.current);
    setScrub(null);
  }

  const align = pos < 0.18 ? 'is-start' : pos > 0.82 ? 'is-end' : '';
  const state = `${scrub !== null ? ' is-previewing' : ''}${dragging ? ' is-dragging' : ''}`;
  const sliderProps = interactive
    ? {
        role: 'slider',
        tabIndex: 0,
        'aria-label': `Price over time. ${label}`,
        'aria-valuemin': 0,
        'aria-valuemax': 100,
        'aria-valuenow': Math.round(pos * 100),
        'aria-valuetext': shown ? shown.spoken : `Now: ${money(item.price)}, ${item.discount}% off. ${endLabel}.`,
        onPointerDown,
        onPointerMove,
        onPointerUp: onPointerEnd,
        onPointerCancel: onPointerEnd,
        onLostPointerCapture: onPointerEnd,
        onKeyDown,
        onBlur,
      }
    : { role: 'img', 'aria-label': label };

  return (
    <div className={`pline pline-${size} ${line}${ended ? ' is-ended' : ''}${state}`}>
      <div className="pline-rail" {...sliderProps}>
        <div className="pline-track" ref={trackRef}>
          <span className="pline-done" style={{ transform: `scaleX(${pos})` }} />
          {steps.map((s, i) => (
            <span
              key={s.percent}
              className={`pline-stop${i <= shownStep ? ' is-passed' : ''}${i === shownStep && !ended ? ' is-current' : ''}`}
              style={{ left: `${(i / n) * 100}%` }}
            />
          ))}
          <span className="pline-end" />
          {!ended && (
            <span className="pline-marker-rail" style={{ transform: `translateX(${pos * 100}cqw)` }}>
              <span className="pline-marker" />
            </span>
          )}
          {shown && (
            <span className={`pline-readout ${align}`} style={{ transform: `translateX(${pos * 100}cqw)` }} aria-hidden="true">
              <span className="pline-readout-box">
                <strong>{shown.time}</strong> · {shown.text}
              </span>
            </span>
          )}
        </div>
        <div className="pline-labels" aria-hidden="true">
          {steps.map((s, i) => (
            <span key={s.percent} className={i === shownStep && !ended ? 'is-current' : ''} style={{ left: `${(i / n) * 100}%` }}>
              {s.percent}%
            </span>
          ))}
        </div>
      </div>
      <span className="pline-terminus" aria-hidden="true">
        {endLabel}
      </span>
    </div>
  );
}

/** One line of text under the price line: when the price drops next, or that it is final. */
export function nextDropText(item, now) {
  if (!item.available) {
    if (item.status === 'SOLD OUT') return 'Sold out';
    if (item.status === 'REMOVED') return 'Removed by the stall';
    return 'Closed';
  }
  const minsLeft = (toMs(item.expiresAt) - now) / 60000;
  if (item.customDiscount > item.ruleDiscount) {
    return `Stall deal: ${item.customDiscount}% off · ends in ${duration(minsLeft)}`;
  }
  if (item.nextStep >= 0) {
    const step = item.steps[item.nextStep];
    const mins = (toMs(step.startsAt) - now) / 60000;
    return `Drops to RM${step.price.toFixed(2)} (${step.percent}% off) in ${duration(mins)}`;
  }
  return `Lowest price now · ends in ${duration(minsLeft)}`;
}
