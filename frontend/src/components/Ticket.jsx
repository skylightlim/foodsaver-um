import { motion } from 'motion/react';
import { MapPin } from 'lucide-react';
import { useNow, useReducedMotion } from '../lib/hooks.js';
import { duration, money, toMs, when } from '../lib/format.js';
import { StatusTag } from './ui.jsx';

/**
 * The pickup ticket. The code and where to collect are always printed together.
 * `fresh` plays the one celebratory moment in the app: the ticket feeding out
 * of the row like a ticket machine, right after a reservation succeeds.
 */
export function Ticket({ reservation: r, fresh = false, actions }) {
  const now = useNow();
  const reduced = useReducedMotion();
  const pending = r.status === 'RESERVED';
  const minsLeft = r.collectBy ? (toMs(r.collectBy) - now) / 60000 : 0;

  const motionProps =
    fresh && !reduced
      ? {
          initial: { clipPath: 'inset(0 0 100% 0)', y: -12 },
          animate: { clipPath: 'inset(0 0 0% 0)', y: 0 },
          transition: { duration: 0.52, ease: [0.23, 1, 0.32, 1] },
        }
      : fresh
        ? { initial: { opacity: 0 }, animate: { opacity: 1 }, transition: { duration: 0.2 } }
        : {};

  return (
    <motion.article className={`ticket${pending ? ' is-pending' : ''}`} aria-label={`Pickup ticket ${r.code}`} {...motionProps}>
      <div className="ticket-head">
        <div>
          <span className="ticket-label">Pickup code</span>
          <span className="ticket-code">{r.code}</span>
        </div>
        <div className="ticket-when">
          {pending ? (
            <>
              <span className="ticket-label">Collect by</span>
              <span className="ticket-time">{r.collectBy ? when(r.collectBy, now) : '-'}</span>
              {r.collectBy && <span className="ticket-left">{minsLeft > 0 ? `in ${duration(minsLeft)}` : 'closing now'}</span>}
            </>
          ) : (
            <StatusTag status={r.status} />
          )}
        </div>
      </div>
      <div className="ticket-perf" aria-hidden="true" />
      <div className="ticket-body">
        <p className="ticket-item">
          <span>
            {r.quantity} × {r.itemName}
          </span>
          <strong>{r.free ? 'Free' : money(r.total)}</strong>
        </p>
        <p className="ticket-where">
          <MapPin size={15} aria-hidden="true" /> {r.stallName} · {r.location}
        </p>
        <p className="ticket-meta">
          {r.free
            ? `Shared for free · reserved ${when(r.reservedAt, now)}`
            : `Price locked at ${money(r.unitPrice)} each · you save ${money(r.savings)} · pay when you collect · reserved ${when(r.reservedAt, now)}`}
        </p>
        {pending && r.handlingTip && <p className="ticket-tip">{r.handlingTip}</p>}
        {actions && <div className="ticket-actions">{actions}</div>}
      </div>
    </motion.article>
  );
}
