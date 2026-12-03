import { useEffect, useId, useState } from 'react';
import { Clock, MapPin, MessageSquareQuote } from 'lucide-react';
import { api } from '../api/client.js';
import { useAction } from '../lib/hooks.js';
import { clock, dayLabel, money, when } from '../lib/format.js';
import { go } from '../lib/router.js';
import { useSession } from '../state.jsx';
import { closesText, PriceTag } from './FoodCard.jsx';
import { FoodPhoto } from './FoodPhoto.jsx';
import { PriceLine, nextDropText } from './PriceLine.jsx';
import { Sheet } from './Sheet.jsx';
import { Ticket } from './Ticket.jsx';
import { Button, Errata, Stepper } from './ui.jsx';

/**
 * Everything about one listing, and the Reserve form. Nobody logs in: the first time this
 * browser reserves, Java asks for a name so the person sharing the food knows who is coming,
 * and remembers this browser from then on (its device key).
 */
export function FoodSheet({ item, now, me, onClose, onReserved }) {
  return (
    <Sheet open={!!item} onClose={onClose} labelledBy="food-sheet-title" className="food-sheet">
      {item && <FoodDetails item={item} now={now} me={me} onReserved={onReserved} />}
    </Sheet>
  );
}

function FoodDetails({ item, now, me, onReserved }) {
  const { profile, setProfile, status } = useSession();
  const nameId = useId();
  const [name, setName] = useState(me?.name || profile.name || '');
  const [editName, setEditName] = useState(!me);
  const [portions, setPortions] = useState(1);
  const [ticket, setTicket] = useState(null);
  const action = useAction();
  const maxPortions = Math.max(1, Math.min(status?.rules?.maxPortions || 5, item.quantity));

  useEffect(() => {
    if (me?.name) setName(me.name);
  }, [me?.name]);

  async function reserve(e) {
    e.preventDefault();
    const res = await action.run(() => api('POST', '/api/reserve', { itemId: item.id, portions, name: name.trim() }));
    if (res) {
      setProfile({ name: res.student.name });
      setTicket(res.reservation);
      onReserved?.(res);
    }
  }

  const blocked = me?.blocked;
  const full = me && !blocked && me.pending >= me.maxPending;
  const total = portions * item.price;

  return (
    <article className="food">
      <div className="food-media" data-sheet-drag>
        <FoodPhoto item={item} eager sizes="(min-width: 760px) 560px, 100vw" />
      </div>

      <div className="food-body">
        <header className="food-head">
          <p className="food-kind">{item.free ? (item.fromStall ? 'Free from a stall' : 'Free, from an event') : item.typeLabel}</p>
          <h2 id="food-sheet-title" className="food-title">
            {item.name}
          </h2>
          <p className="food-by">{item.sharedBy}</p>
        </header>

        <dl className="food-facts">
          <div className="fact">
            <dt>
              <MapPin size={16} aria-hidden="true" />
              <span className="sr-only">Where</span>
            </dt>
            <dd>{item.place}</dd>
          </div>
          <div className="fact">
            <dt>
              <Clock size={16} aria-hidden="true" />
              <span className="sr-only">Until</span>
            </dt>
            <dd>
              {closesText(item, now)}
              <span className="fact-sub">
                {item.type === 'COOKED' ? ` · collect by ${when(item.expiresAt, now)}` : ` · ${dayLabel(item.expiresAt, now)} 23:59`}
              </span>
            </dd>
          </div>
          {item.note && (
            <div className="fact fact-note">
              <dt>
                <MessageSquareQuote size={16} aria-hidden="true" />
                <span className="sr-only">Note</span>
              </dt>
              <dd>{item.note}</dd>
            </div>
          )}
        </dl>

        {!item.free && (
          <section className="food-price" aria-label="Price">
            <div className="food-price-row">
              <PriceTag item={item} size="l" />
              {item.discount > 0 && <span className="food-off">{item.discount}% off now</span>}
            </div>
            <PriceLine item={item} now={now} />
            <p className="food-next">{nextDropText(item, now)}</p>
          </section>
        )}

        {ticket ? (
          <section className="food-done" aria-live="polite">
            <Ticket reservation={ticket} fresh />
            <div className="food-done-actions">
              <Button variant="primary" size="l" onClick={() => go('/mine')}>
                See my pickups
              </Button>
            </div>
          </section>
        ) : item.mine ? (
          <section className="food-own">
            <p>
              <strong>You shared this.</strong> {item.quantity} of {item.quantityListed} portions are still free to reserve.
            </p>
            <Button variant="secondary" onClick={() => go('/mine')}>
              Manage it in Mine
            </Button>
          </section>
        ) : !item.available ? (
          <section className="food-own">
            <p>
              <strong>{closesText(item, now)}.</strong> This food can't be reserved any more.
            </p>
          </section>
        ) : (
          <form className="reserve" onSubmit={reserve} noValidate>
            <h3 className="reserve-title">Reserve</h3>
            {blocked && (
              <p className="notice notice-err">
                Reserving is paused for this browser: {me.noShows} no-shows (the limit is {me.noShowLimit}). Ask the Campus
                Sustainability Office to unblock you.
              </p>
            )}
            {full && (
              <p className="notice">
                You have {me.pending} pickups waiting. Collect or cancel one in Mine before reserving more.
              </p>
            )}

            <div className="group">
              {editName ? (
                <div className="group-row group-field">
                  <label htmlFor={nameId}>Your name</label>
                  <input
                    id={nameId}
                    className="input-bare"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    autoComplete="name"
                    maxLength={40}
                    placeholder="e.g. Aina"
                  />
                </div>
              ) : (
                <div className="group-row">
                  <span className="group-label">Reserving as</span>
                  <span className="group-value">{name}</span>
                  <button type="button" className="link-btn" onClick={() => setEditName(true)}>
                    Change
                  </button>
                </div>
              )}
              <div className="group-row">
                <span className="group-label" id={`${nameId}-n`}>
                  Portions
                </span>
                <Stepper id={`${nameId}-p`} value={portions} min={1} max={maxPortions} onChange={setPortions} label="portion" />
              </div>
            </div>

            <p className="reserve-sum">
              {item.free ? (
                <>
                  <strong>Free.</strong> {item.sharedBy.split(',')[0]} keeps {portions === 1 ? 'it' : 'them'} for you until{' '}
                  {item.type === 'COOKED' ? clock(item.expiresAt) : 'the best-before date'}.
                </>
              ) : (
                <>
                  <strong>{money(total)}</strong> for {portions}, you save {money(portions * (item.originalPrice - item.price))}. The
                  price locks now, even if it drops later. Pay when you collect.
                </>
              )}
            </p>

            <Errata error={action.error} onClose={() => action.setError(null)} />
            <Button type="submit" variant="primary" size="l" className="btn-block" busy={action.busy} disabled={blocked || full}>
              Reserve {portions === 1 ? '1 portion' : `${portions} portions`}
            </Button>
            <p className="reserve-hint">You get a pickup code. Show it at {item.place} before it closes.</p>
          </form>
        )}

        {!ticket && item.handlingTip && <p className="food-tip">{item.handlingTip}</p>}
      </div>
    </article>
  );
}
