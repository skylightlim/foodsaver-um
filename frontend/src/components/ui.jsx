import { useId } from 'react';
import { Check, Minus, Package, Plus, Soup, TriangleAlert, X } from 'lucide-react';

/** Buttons: primary (the green tint), secondary (grey fill), quiet (text only), danger. */
export function Button({ variant = 'secondary', size, busy, children, className = '', ...rest }) {
  return (
    <button
      type="button"
      className={`btn btn-${variant}${size ? ` btn-${size}` : ''}${busy ? ' is-busy' : ''} ${className}`}
      aria-busy={busy || undefined}
      disabled={busy || rest.disabled}
      {...rest}
    >
      {children}
    </button>
  );
}

/** A labelled input. The label is always visible. */
export function Field({ label, hint, children, id: given }) {
  const auto = useId();
  const id = given || auto;
  const child = typeof children === 'function' ? children(id) : children;
  return (
    <div className="field">
      <label className="field-label" htmlFor={id}>
        {label}
      </label>
      {child}
      {hint && <p className="field-hint">{hint}</p>}
    </div>
  );
}

/**
 * The "errata slip": how every error from the backend is shown.
 * It names the Java exception that was thrown and caught, then its message.
 */
export function Errata({ error, onClose }) {
  if (!error) return null;
  return (
    <div className="errata" role="alert">
      <TriangleAlert className="errata-icon" aria-hidden="true" size={18} />
      <div className="errata-body">
        <span className="errata-type">{error.exception || 'Error'}</span>
        <p>{error.message}</p>
      </div>
      {onClose && (
        <button type="button" className="icon-btn errata-close" onClick={onClose} aria-label="Dismiss this message">
          <X size={16} aria-hidden="true" />
        </button>
      )}
    </div>
  );
}

/** Segmented control, like iOS: a grey track with the chosen option raised in white. */
export function Segmented({ label, options, value, onChange, name }) {
  return (
    <div className="segmented" role="radiogroup" aria-label={label}>
      {options.map((o) => (
        <label key={o.value} className={`segment${value === o.value ? ' is-selected' : ''}`}>
          <input type="radio" name={name} value={o.value} checked={value === o.value} onChange={() => onChange(o.value)} />
          {o.icon}
          <span>{o.label}</span>
        </label>
      ))}
    </div>
  );
}

/** Number stepper with - and + buttons. */
export function Stepper({ value, min, max, onChange, label, id }) {
  return (
    <div className="stepper">
      <button type="button" className="stepper-btn" onClick={() => onChange(Math.max(min, value - 1))} disabled={value <= min} aria-label={`One less ${label}`}>
        <Minus size={18} aria-hidden="true" />
      </button>
      <input
        id={id}
        className="stepper-value"
        inputMode="numeric"
        value={value}
        aria-label={label}
        onChange={(e) => {
          const n = parseInt(e.target.value.replace(/\D/g, ''), 10);
          onChange(Number.isNaN(n) ? min : n);
        }}
      />
      <button type="button" className="stepper-btn" onClick={() => onChange(Math.min(max, value + 1))} disabled={value >= max} aria-label={`One more ${label}`}>
        <Plus size={18} aria-hidden="true" />
      </button>
    </div>
  );
}

/** Line bullet: each food type is a "line" with its own colour and icon. */
export function Bullet({ type, size = 'm' }) {
  const cooked = type === 'COOKED';
  return (
    <span className={`bullet bullet-${size} ${cooked ? 'line-cooked' : 'line-packaged'}`} title={cooked ? 'Cooked meal' : 'Packaged food'}>
      {cooked ? <Soup aria-hidden="true" /> : <Package aria-hidden="true" />}
      <span className="sr-only">{cooked ? 'Cooked meal' : 'Packaged food'}</span>
    </span>
  );
}

/** Portions left as a fixed ramp of dots (one dot per portion, up to 12). */
export function PortionDots({ quantity, listed }) {
  const shown = Math.min(quantity, 12);
  return (
    <span className="dots" aria-label={`${quantity} portion${quantity === 1 ? '' : 's'} left`}>
      <span className="dots-row" aria-hidden="true">
        {Array.from({ length: shown }, (_, i) => (
          <i key={i} />
        ))}
        {quantity === 0 && <i className="is-empty" />}
      </span>
      <span className="dots-text">
        {quantity === 0 ? 'None left' : `${quantity} left`}
        {listed ? <span className="muted"> of {listed}</span> : null}
      </span>
    </span>
  );
}

const RES_STATUS = {
  RESERVED: { label: 'Waiting for pickup', cls: 'tag-pending' },
  COLLECTED: { label: 'Collected', cls: 'tag-ok', icon: <Check size={14} aria-hidden="true" /> },
  CANCELLED: { label: 'Cancelled', cls: 'tag-off' },
  NO_SHOW: { label: 'No-show', cls: 'tag-err', icon: <X size={14} aria-hidden="true" /> },
};
const ITEM_STATUS = {
  AVAILABLE: { label: 'On the board', cls: 'tag-live' },
  'SOLD OUT': { label: 'Sold out', cls: 'tag-off' },
  EXPIRED: { label: 'Closed', cls: 'tag-off' },
  REMOVED: { label: 'Removed', cls: 'tag-off' },
};

/** Fixed state vocabulary: pending = dashed, done = tick, off = struck, error = cross. */
export function StatusTag({ status, kind = 'reservation' }) {
  const s = (kind === 'item' ? ITEM_STATUS : RES_STATUS)[status] || { label: status, cls: 'tag-off' };
  return (
    <span className={`tag ${s.cls}`}>
      {s.icon}
      {s.label}
    </span>
  );
}

/** Dots: how many no-shows someone has, out of the limit. */
export function NoShowMeter({ count, limit = 3 }) {
  return (
    <span className="meter" aria-label={`${count} of ${limit} no-shows`}>
      <span className="meter-dots" aria-hidden="true">
        {Array.from({ length: limit }, (_, i) => (
          <i key={i} className={i < count ? 'is-on' : ''} />
        ))}
      </span>
      <span className="meter-text">
        {count} of {limit} no-shows
      </span>
    </span>
  );
}

export function PageHead({ title, children, actions }) {
  return (
    <header className="page-head">
      <div className="page-head-text">
        <h1>{title}</h1>
        {children && <p className="page-lede">{children}</p>}
      </div>
      {actions && <div className="page-head-actions">{actions}</div>}
    </header>
  );
}

/** Loading placeholder rows (shape of the content, no spinner). */
export function SkeletonRows({ rows = 4 }) {
  return (
    <div className="skeleton" aria-hidden="true">
      {Array.from({ length: rows }, (_, i) => (
        <div key={i} className="skeleton-row">
          <i className="sk sk-dot" />
          <span className="sk-lines">
            <i className="sk sk-l1" />
            <i className="sk sk-l2" />
          </span>
          <i className="sk sk-price" />
        </div>
      ))}
    </div>
  );
}

export function Empty({ title, children, action }) {
  return (
    <div className="empty">
      <p className="empty-title">{title}</p>
      {children && <p className="empty-text">{children}</p>}
      {action}
    </div>
  );
}

/** Statement list: label on the left, figure on the right (tabular numbers). */
export function Statement({ rows }) {
  return (
    <dl className="statement">
      {rows.map(([label, value, note]) => (
        <div key={label} className="statement-row">
          <dt>{label}</dt>
          <dd>
            {value}
            {note && <span className="statement-note">{note}</span>}
          </dd>
        </div>
      ))}
    </dl>
  );
}
