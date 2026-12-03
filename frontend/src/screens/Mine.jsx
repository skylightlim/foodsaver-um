import { useState } from 'react';
import { Check, ChevronDown, Info, Sparkles } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { api } from '../api/client.js';
import { useAction, useApi, useNow, useReducedMotion } from '../lib/hooks.js';
import { duration, kg, money, toMs, when } from '../lib/format.js';
import { useToast } from '../state.jsx';
import { closesText, PriceTag } from '../components/FoodCard.jsx';
import { FoodPhoto } from '../components/FoodPhoto.jsx';
import { Ticket } from '../components/Ticket.jsx';
import { Button, Empty, Errata, NoShowMeter, SkeletonRows, StatusTag, Stepper } from '../components/ui.jsx';

/** Ask first, then do: the inline confirm used for cancelling, no-shows and removing. */
function Confirm({ label, question, yes, variant = 'danger', onYes, busy, small }) {
  const [asking, setAsking] = useState(false);
  if (!asking) {
    return (
      <Button variant="quiet" size={small ? 's' : undefined} onClick={() => setAsking(true)}>
        {label}
      </Button>
    );
  }
  return (
    <div className="confirm">
      <p>{question}</p>
      <div className="confirm-actions">
        <Button variant={variant} size="s" busy={busy} onClick={onYes}>
          {yes}
        </Button>
        <Button variant="quiet" size="s" onClick={() => setAsking(false)}>
          Back
        </Button>
      </div>
    </div>
  );
}

function CancelPickup({ r, onDone }) {
  const action = useAction();
  return (
    <>
      <Confirm
        label="Cancel reservation"
        question="Give these portions back, so someone else can have them?"
        yes="Yes, cancel"
        busy={action.busy}
        onYes={async () => {
          const res = await action.run(() => api('POST', '/api/cancel', { code: r.code }));
          if (res) onDone(`Reservation ${r.code} cancelled. The portions are back on the board.`);
        }}
      />
      <Errata error={action.error} onClose={() => action.setError(null)} />
    </>
  );
}

/** Someone coming to collect food this browser shared: confirm it, or mark a no-show. */
function PickupRow({ r, now, onDone }) {
  const action = useAction();
  const pending = r.status === 'RESERVED';
  const minsLeft = r.collectBy ? (toMs(r.collectBy) - now) / 60000 : 0;
  return (
    <li className={`pickup${pending ? ' is-pending' : ''}`}>
      <span className="pickup-code">{r.code}</span>
      <span className="pickup-who">
        <span className="pickup-name">{r.studentName}</span>
        <span className="pickup-sub">
          {r.quantity} {r.quantity === 1 ? 'portion' : 'portions'}
          {r.free ? '' : ` · ${money(r.total)} to pay`}
          {pending && r.collectBy ? ` · ${minsLeft > 0 ? `closes in ${duration(minsLeft)}` : 'closed'}` : ''}
        </span>
      </span>
      {pending ? (
        <span className="pickup-actions">
          <Button
            variant="primary"
            size="s"
            busy={action.busy}
            onClick={async () => {
              const res = await action.run(() => api('POST', '/api/shared/pickup', { code: r.code }));
              if (res) onDone(`${r.code}: ${r.studentName} collected ${r.quantity} × ${r.itemName}.`);
            }}
          >
            <Check size={15} aria-hidden="true" />
            Collected
          </Button>
          <Confirm
            small
            label="No-show"
            question={`Mark ${r.studentName} as a no-show? Three no-shows stop them reserving.`}
            yes="Mark no-show"
            busy={action.busy}
            onYes={async () => {
              const res = await action.run(() => api('POST', '/api/shared/no-show', { code: r.code }));
              if (res) onDone(`${r.code} marked as a no-show. The portions are not counted as rescued.`);
            }}
          />
        </span>
      ) : (
        <StatusTag status={r.status} />
      )}
      {action.error && (
        <span className="pickup-error">
          <Errata error={action.error} onClose={() => action.setError(null)} />
        </span>
      )}
    </li>
  );
}

function Portions({ item, onDone }) {
  const [qty, setQty] = useState(item.quantity);
  const action = useAction();
  return (
    <div className="manage-block">
      <h4 className="manage-title">Portions still free to reserve</h4>
      <div className="manage-row">
        <Stepper id={`qty-${item.id}`} value={qty} min={0} max={500} onChange={setQty} label="portions" />
        <Button
          variant="secondary"
          busy={action.busy}
          disabled={qty === item.quantity}
          onClick={async () => {
            const res = await action.run(() => api('POST', '/api/shared/quantity', { itemId: item.id, quantity: qty }));
            if (res) onDone(`${item.name}: ${res.item.quantity} portions on the board.`);
          }}
        >
          Save
        </Button>
      </div>
      <p className="field-hint">Set 0 when it is all gone.</p>
      <Errata error={action.error} onClose={() => action.setError(null)} />
    </div>
  );
}

function Discount({ item, onDone }) {
  const [advice, setAdvice] = useState(null);
  const [percent, setPercent] = useState(String(Math.min(80, item.discount + 10)));
  const ask = useAction();
  const apply = useAction();
  async function applyPercent(p) {
    const res = await apply.run(() => api('POST', '/api/shared/apply-discount', { itemId: item.id, percent: p }));
    if (res) onDone(`${item.name} is now ${money(res.item.price)} (${res.item.discount}% off).`);
  }
  return (
    <div className="manage-block">
      <h4 className="manage-title">Cut the price</h4>
      <p className="field-hint">Now {item.discount}% off. A deal can only go deeper, up to 80%, and never back up.</p>
      <div className="manage-row">
        <span className="percent">
          <label className="sr-only" htmlFor={`pct-${item.id}`}>
            Discount percent
          </label>
          <input id={`pct-${item.id}`} className="input input-percent" inputMode="numeric" value={percent} onChange={(e) => setPercent(e.target.value.replace(/\D/g, ''))} />
          <span aria-hidden="true">%</span>
        </span>
        <Button variant="secondary" busy={apply.busy} onClick={() => applyPercent(percent)}>
          Apply
        </Button>
        <Button
          variant="quiet"
          busy={ask.busy}
          onClick={async () => {
            const res = await ask.run(() => api('POST', '/api/shared/ai-discount', { itemId: item.id }));
            if (res) setAdvice(res);
          }}
        >
          <Sparkles size={16} aria-hidden="true" />
          Ask the AI
        </Button>
      </div>
      <Errata error={ask.error || apply.error} onClose={() => { ask.setError(null); apply.setError(null); }} />
      {advice && (
        <div className="advice" aria-live="polite">
          <p className="advice-head">
            <strong>{advice.suggested}% off</strong> makes it {money(advice.newPrice)}
            <span className={`source${advice.fromAI ? ' is-ai' : ''}`}>{advice.fromAI ? 'AI' : 'Offline fallback'}</span>
          </p>
          <p className="advice-reason">{advice.reason}</p>
          {!advice.fromAI && advice.fallbackReason && <p className="muted small">The AI was not used: {advice.fallbackReason}</p>}
          {advice.deeper ? (
            <Button variant="primary" size="s" busy={apply.busy} onClick={() => applyPercent(advice.suggested)}>
              Apply {advice.suggested}%
            </Button>
          ) : (
            <p className="muted small">That is not deeper than the current {advice.currentDiscount}%, so nothing to apply.</p>
          )}
        </div>
      )}
    </div>
  );
}

function Remove({ item, onDone }) {
  const action = useAction();
  return (
    <div className="manage-block">
      <h4 className="manage-title">Take it off the board</h4>
      <Confirm
        label="Remove"
        question={item.reservations > 0 ? 'It stays in the history so the reports stay correct.' : 'Nobody reserved it, so it is deleted.'}
        yes="Remove"
        busy={action.busy}
        onYes={async () => {
          const res = await action.run(() => api('POST', '/api/shared/remove', { itemId: item.id }));
          if (res) onDone(`${item.name}: ${res.message}`);
        }}
      />
      <Errata error={action.error} onClose={() => action.setError(null)} />
    </div>
  );
}

/** One listing this browser shared, with the people coming for it. */
function SharedFood({ entry, now, onDone }) {
  const { item, pickups } = entry;
  const reduced = useReducedMotion();
  const [open, setOpen] = useState(false);
  const waiting = pickups.filter((r) => r.status === 'RESERVED');
  const done = pickups.filter((r) => r.status !== 'RESERVED');
  const live = item.available;
  return (
    <li className="shared">
      <div className="shared-head">
        <FoodPhoto item={item} className="shared-photo" sizes="72px" />
        <div className="shared-what">
          <p className="shared-name">{item.name}</p>
          <p className="shared-sub">
            {item.place} · {closesText(item, now)}
          </p>
          <p className="shared-sub">
            {item.quantity} of {item.quantityListed} left on the board
            {waiting.length > 0 ? ` · ${waiting.length} coming` : ''}
          </p>
        </div>
        <PriceTag item={item} />
      </div>

      {pickups.length > 0 ? (
        <ul className="pickups" aria-label={`People collecting ${item.name}`}>
          {[...waiting, ...done.slice(0, 4)].map((r) => (
            <PickupRow key={r.code} r={r} now={now} onDone={onDone} />
          ))}
        </ul>
      ) : (
        <p className="shared-none">{live ? 'Nobody has reserved it yet. Their name and pickup code will show up here.' : 'Nobody reserved it.'}</p>
      )}

      {live && (
        <>
          <button type="button" className="disclosure" aria-expanded={open} onClick={() => setOpen((o) => !o)}>
            Change portions, price or remove
            <ChevronDown size={16} aria-hidden="true" className="disclosure-icon" />
          </button>
          <AnimatePresence initial={false}>
            {open && (
              <motion.div
                className="manage"
                initial={reduced ? { opacity: 0 } : { height: 0, opacity: 0 }}
                animate={reduced ? { opacity: 1 } : { height: 'auto', opacity: 1 }}
                exit={reduced ? { opacity: 0 } : { height: 0, opacity: 0 }}
                transition={{ type: 'spring', bounce: 0, duration: 0.3 }}
              >
                <div className="manage-inner">
                  <Portions item={item} onDone={onDone} />
                  {!item.free && <Discount item={item} onDone={onDone} />}
                  <Remove item={item} onDone={onDone} />
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </>
      )}
    </li>
  );
}

/**
 * Mine: everything that belongs to this phone or browser. Nobody logs in, so FoodSaver knows
 * it by the device key the browser keeps (see api/client.js).
 */
export function Mine() {
  const toast = useToast();
  const now = useNow();
  const { data, error, loading, reload } = useApi('/api/mine', null, { refreshMs: 20_000 });
  const me = data?.student;
  const pickups = data?.pickups || [];
  const waiting = pickups.filter((r) => r.status === 'RESERVED');
  const earlier = pickups.filter((r) => r.status !== 'RESERVED');
  const shared = data?.shared || [];
  const s = data?.stats;
  const done = (msg) => {
    toast(msg);
    reload();
  };

  return (
    <div className="mine">
      <header className="large-title">
        <h1>Mine</h1>
        <p className="large-title-lede">
          Your pickups and the food you shared, on this phone or browser. There is no account: FoodSaver remembers this
          browser, so use the same one to collect and to hand out.
        </p>
      </header>

      {error && <Errata error={error} />}
      {loading && !data ? (
        <SkeletonRows rows={4} />
      ) : (
        data && (
          <>
            <section className="block" aria-labelledby="pick-title">
              <div className="block-head">
                <h2 id="pick-title" className="block-title">
                  Your pickups
                </h2>
                {me && <NoShowMeter count={me.noShows} limit={me.noShowLimit} />}
              </div>
              {me?.blocked && (
                <p className="notice notice-err">Reserving is paused for this browser. Ask the Campus Sustainability Office to unblock you.</p>
              )}
              {waiting.length === 0 ? (
                <Empty title="Nothing to collect" action={<a className="btn btn-primary" href="#/">Find food</a>}>
                  Reserve something on the board and its pickup code shows up here.
                </Empty>
              ) : (
                <div className="tickets">
                  {waiting.map((r) => (
                    <Ticket key={r.code} reservation={r} actions={<CancelPickup r={r} onDone={done} />} />
                  ))}
                </div>
              )}
              {earlier.length > 0 && (
                <details className="earlier">
                  <summary>Earlier pickups ({earlier.length})</summary>
                  <ul className="list">
                    {earlier.map((r) => (
                      <li key={r.code} className="list-row">
                        <span className="list-main">
                          {r.quantity} × {r.itemName}
                          <span className="list-sub">
                            {r.code} · {r.stallName} · {when(r.reservedAt, now)}
                          </span>
                        </span>
                        <span className="list-side">{r.free ? 'Free' : money(r.total)}</span>
                        <StatusTag status={r.status} />
                      </li>
                    ))}
                  </ul>
                </details>
              )}
            </section>

            <section className="block" aria-labelledby="shared-title">
              <div className="block-head">
                <h2 id="shared-title" className="block-title">
                  Food you shared
                </h2>
                <a className="btn btn-secondary btn-s" href="#/share">
                  Share food
                </a>
              </div>
              {shared.length === 0 ? (
                <Empty title="Nothing shared yet">
                  Food you put on the board shows up here, with everyone coming to collect it. Tap Collected when they show
                  you their pickup code.
                </Empty>
              ) : (
                <ul className="shared-list">
                  {shared.map((entry) => (
                    <SharedFood key={entry.item.id} entry={entry} now={now} onDone={done} />
                  ))}
                </ul>
              )}
            </section>

            {s && s.portionsSaved > 0 && (
              <section className="block" aria-labelledby="impact-title">
                <h2 id="impact-title" className="block-title">
                  What you rescued
                </h2>
                <div className="tiles">
                  <div className="tile">
                    <span className="tile-value">{s.portionsSaved}</span>
                    <span className="tile-label">{s.portionsSaved === 1 ? 'portion collected' : 'portions collected'}</span>
                  </div>
                  <div className="tile">
                    <span className="tile-value">{kg(s.kgSaved)}</span>
                    <span className="tile-label">kept out of the bin</span>
                  </div>
                  <div className="tile">
                    <span className="tile-value">{money(s.moneySaved)}</span>
                    <span className="tile-label">saved on normal prices</span>
                  </div>
                </div>
              </section>
            )}

            <p className="device-note">
              <Info size={15} aria-hidden="true" />
              <span>
                FoodSaver knows this browser by a private key it keeps. If you clear its data, this page can't show your
                pickups or the food you shared any more, so keep a note of your pickup codes.
              </span>
            </p>
          </>
        )
      )}
    </div>
  );
}
