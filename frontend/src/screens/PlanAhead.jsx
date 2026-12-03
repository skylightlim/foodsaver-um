import { useState } from 'react';
import { Camera, Package, Soup, Sparkles } from 'lucide-react';
import { api } from '../api/client.js';
import { useAction, useApi, useReducedMotion } from '../lib/hooks.js';
import { dateRange, plural, shortDay, signed, signedPercent } from '../lib/format.js';
import { useSession, useToast } from '../state.jsx';
import { Bullet, Button, Empty, Errata, Field, Segmented, SkeletonRows, Stepper } from '../components/ui.jsx';

/**
 * Waste prevention: how much a stall should cook on a day, before anything is left over.
 * Java (PrepPlanner) works out every number from the campus calendar and the
 * stall's own leftovers; the AI only writes the advice around them.
 * Stalls don't log in: pick the stall at the top.
 */

/** The week ahead as a strip of days, each with a small bar for the expected crowd. */
function WeekStrip({ days, value, onPick }) {
  return (
    <div className="week" role="group" aria-label="Pick a day">
      {days.map((d) => {
        const level = Math.max(4, Math.min(100, (100 + d.effect) / 2)); // usual crowd = half height
        const label = `${shortDay(d.date)}: ${d.effect === 0 ? 'usual crowd' : `${signedPercent(d.effect)} customers`}${d.names.length ? `, ${d.names.join(', ')}` : ''}`;
        return (
          <button key={d.date} type="button" className="week-day" aria-pressed={value === d.date} aria-label={label} onClick={() => onPick(d.date)}>
            <span className="week-name">{shortDay(d.date).split(' ')[0]}</span>
            <span className="week-date">{shortDay(d.date).split(' ').slice(1).join(' ')}</span>
            <span className="week-bar" aria-hidden="true">
              <i style={{ height: `${level}%` }} />
            </span>
            <span className={`week-effect${d.effect === 0 ? ' is-usual' : ''}`}>{signedPercent(d.effect)}</span>
            <span className="week-note">{d.names[0] || '\u00a0'}</span>
          </button>
        );
      })}
    </div>
  );
}

/** One holiday, semester period or event: what it is, when, and why the crowd changes. */
function EntryRow({ e }) {
  return (
    <li className="cal-row">
      <span className={`cal-kind cal-${e.type.toLowerCase()}`}>{e.typeLabel}</span>
      <div className="cal-main">
        <p className="cal-name">{e.name}</p>
        <p className="cal-reason">{e.reason}</p>
        <p className="cal-source">Source: {e.source}</p>
      </div>
      <div className="cal-side">
        <span className="cal-when">{dateRange(e.start, e.end)}</span>
        <span className="cal-effect">{signedPercent(e.effect)}</span>
      </div>
    </li>
  );
}

function DishTable({ plan }) {
  if (plan.dishes.length === 0) {
    return (
      <Empty title="No usual dishes yet">Add the dishes you cook most days below, and the plan shows how many portions of each to make.</Empty>
    );
  }
  return (
    <div className="table-wrap">
      <table className="table prep-table">
        <thead>
          <tr>
            <th scope="col">Dish</th>
            <th scope="col" className="num">
              Usually cook
            </th>
            <th scope="col" className="num">
              Usually left over
            </th>
            <th scope="col" className="num">
              Cook this day
            </th>
            <th scope="col" className="num prep-change-col">
              Change
            </th>
          </tr>
        </thead>
        <tbody>
          {plan.dishes.map((d) => (
            <tr key={d.id}>
              <td>
                <span className="cell-main prep-dish">
                  <Bullet type={d.type} size="s" />
                  {d.name}
                </span>
              </td>
              <td className="num">{d.usual}</td>
              <td className="num">
                {d.wasteDays === 0 ? (
                  <span className="muted">no history yet</span>
                ) : (
                  <>
                    {d.typicalWaste}
                    <span className="cell-sub">from {plural(d.wasteDays, 'day')}</span>
                  </>
                )}
              </td>
              <td className="num prep-cook">{d.suggested}</td>
              <td className={`num prep-change prep-change-col${d.change < 0 ? ' is-less' : d.change > 0 ? ' is-more' : ''}`}>{signed(d.change)}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <th scope="row">All dishes</th>
            <td className="num">{plan.usualTotal}</td>
            <td />
            <td className="num prep-cook">{plan.suggestedTotal}</td>
            <td className="num prep-change prep-change-col">{signed(plan.suggestedTotal - plan.usualTotal)}</td>
          </tr>
        </tfoot>
      </table>
    </div>
  );
}

/** The stall's usual dishes: change the usual portions, remove one, or add a new one. */
function DishRow({ dish, stall, onSaved }) {
  const [usual, setUsual] = useState(dish.usual);
  const [asking, setAsking] = useState(false);
  const save = useAction();
  const remove = useAction();
  return (
    <li className="dish-row">
      <span className="dish-name">
        <Bullet type={dish.type} size="s" />
        {dish.name}
        <span className="dish-id">{dish.id}</span>
      </span>
      <div className="dish-edit">
        <Stepper id={`usual-${dish.id}`} value={usual} min={1} max={1000} onChange={setUsual} label={`usual portions of ${dish.name}`} />
        <Button
          variant="secondary"
          busy={save.busy}
          disabled={usual === dish.usual}
          onClick={async () => {
            const res = await save.run(() => api('POST', '/api/stalls/dishes/update', { stall, dishId: dish.id, usual }));
            if (res) onSaved(`${dish.name}: usually ${res.usual} portions.`);
          }}
        >
          Save
        </Button>
        {!asking ? (
          <Button variant="quiet" onClick={() => setAsking(true)}>
            Remove
          </Button>
        ) : (
          <span className="dish-confirm">
            <Button
              variant="danger"
              busy={remove.busy}
              onClick={async () => {
                const res = await remove.run(() => api('POST', '/api/stalls/dishes/remove', { stall, dishId: dish.id }));
                if (res) onSaved(`${dish.name} removed from your usual dishes.`);
              }}
            >
              Remove
            </Button>
            <Button variant="quiet" onClick={() => setAsking(false)}>
              Keep
            </Button>
          </span>
        )}
      </div>
      <Errata error={save.error || remove.error} onClose={() => { save.setError(null); remove.setError(null); }} />
    </li>
  );
}

function AddDish({ stall, onSaved }) {
  const [name, setName] = useState('');
  const [type, setType] = useState('COOKED');
  const [usual, setUsual] = useState(30);
  const action = useAction();
  async function add(e) {
    e.preventDefault();
    const res = await action.run(() => api('POST', '/api/stalls/dishes', { stall, name, type, usual }));
    if (res) {
      setName('');
      setUsual(30);
      onSaved(`${res.name} added to your usual dishes.`);
    }
  }
  return (
    <form className="form add-dish" onSubmit={add} noValidate>
      <div className="add-dish-fields">
        <Field label="Dish name">{(id) => <input id={id} className="input" value={name} onChange={(e) => setName(e.target.value)} autoComplete="off" />}</Field>
        <div className="field">
          <span className="field-label">Type</span>
          <Segmented
            label="Type"
            name="dish-type"
            value={type}
            onChange={setType}
            options={[
              { value: 'COOKED', label: 'Cooked', icon: <Soup size={16} aria-hidden="true" /> },
              { value: 'PACKAGED', label: 'Packaged', icon: <Package size={16} aria-hidden="true" /> },
            ]}
          />
        </div>
        <div className="field">
          <label className="field-label" htmlFor="new-usual">
            Portions on a normal day
          </label>
          <Stepper id="new-usual" value={usual} min={1} max={1000} onChange={setUsual} label="usual portions" />
        </div>
      </div>
      <Errata error={action.error} onClose={() => action.setError(null)} />
      <div className="form-actions">
        <Button type="submit" variant="secondary" busy={action.busy}>
          Add dish
        </Button>
      </div>
    </form>
  );
}

export function PlanAhead({ query }) {
  const toast = useToast();
  const { profile, setProfile } = useSession();
  const { data: list } = useApi('/api/stalls', null, { refreshMs: 0 });
  const stalls = list?.stalls || [];
  const [picked, setPicked] = useState(query.get('stall') || profile.stall || '');
  const stall = stalls.some((s) => s.id === picked) ? picked : stalls[0]?.id || '';
  const current = stalls.find((s) => s.id === stall);
  const [date, setDate] = useState('');
  const params = stall ? (date ? { stall, date } : { stall }) : null;
  const { data: plan, error, loading, reload } = useApi('/api/stalls/plan', params, { refreshMs: 0, enabled: !!stall });
  const [advice, setAdvice] = useState(null);
  const ask = useAction();
  const day = plan?.date;
  const shownAdvice = advice && advice.plan.date === day ? advice : null;
  const pick = (d) => {
    setDate(d);
    setAdvice(null);
  };
  const changed = (msg) => {
    toast(msg);
    setAdvice(null);
    reload();
  };
  const reduced = useReducedMotion();
  const later = plan?.upcoming || [];

  return (
    <div className="stall prep">
      <header className="large-title">
        <h1>Plan ahead</h1>
        <p className="large-title-lede">
          For cafeteria stalls: cook for the crowd you will really get. Java checks the campus calendar (public holidays, UM
          semester dates, events near the stall) and how much of each dish usually ends up in the bin.
        </p>
      </header>

      <div className="stall-pick">
        <label className="field-label" htmlFor="plan-stall">
          Stall
        </label>
        <div className="stall-pick-row">
          <select
            id="plan-stall"
            className="input select"
            value={stall}
            onChange={(e) => {
              setPicked(e.target.value);
              setProfile({ stall: e.target.value });
              setAdvice(null);
            }}
          >
            {stalls.map((s) => (
              <option key={s.id} value={s.id}>
                {s.stallName} · {s.location}
              </option>
            ))}
          </select>
          {current && (
            <a className="btn btn-secondary" href={`#/share?stall=${current.id}`}>
              <Camera size={16} aria-hidden="true" />
              Share leftovers
            </a>
          )}
        </div>
      </div>

      {error && !plan && <Errata error={error} />}
      {loading && !plan ? (
        <SkeletonRows rows={4} />
      ) : (
        plan && (
          <>
            <div className="prep-days">
              <WeekStrip days={plan.days} value={plan.date} onPick={pick} />
              <Field label="Another day" hint={`Up to ${shortDay(plan.maxDate)}`}>
                {(id) => (
                  <input
                    id={id}
                    type="date"
                    className="input input-date"
                    min={plan.today}
                    max={plan.maxDate}
                    value={plan.date}
                    onChange={(e) => e.target.value && pick(e.target.value)}
                  />
                )}
              </Field>
            </div>
            {error && <Errata error={error} />}

            <section className="block prep-day" aria-labelledby="prep-title" aria-live="polite">
              <div className="prep-head">
                <div>
                  <h2 id="prep-title" className="block-title">
                    {plan.dayLabel}
                  </h2>
                  <p className="prep-crowd">{plan.entries.length === 0 ? 'A normal day on campus: usual crowd.' : `Expect ${plan.effectText}.`}</p>
                </div>
                {plan.dishes.length > 0 && (
                  <p className="prep-total">
                    Cook <strong>{plan.suggestedTotal}</strong>{' '}
                    <span>portions instead of {plan.usualTotal}</span>
                  </p>
                )}
              </div>

              {plan.entries.length > 0 && (
                <ul className="cal-list" aria-label="On this day">
                  {plan.entries.map((e) => (
                    <EntryRow key={e.id} e={e} />
                  ))}
                </ul>
              )}

              <DishTable plan={plan} />
              <p className="muted small prep-how">
                Cook = (usually cook − usually left over) × the crowd that day. Left over is the average of unsold portions and
                no-shows on the days you listed that dish in the last {plan.historyDays} days. Crowd changes are estimates set
                by the campus office.
              </p>

              <div className="prep-ai">
                <Button
                  variant="primary"
                  busy={ask.busy}
                  onClick={async () => {
                    const res = await ask.run(() => api('POST', '/api/stalls/plan-ai', { stall, date: plan.date }));
                    if (res) setAdvice(res);
                  }}
                >
                  <Sparkles size={16} aria-hidden="true" />
                  Ask the AI for advice
                </Button>
                <Errata error={ask.error} onClose={() => ask.setError(null)} />
                {shownAdvice && (
                  <div className="advice prep-advice">
                    <p className="advice-head">
                      {shownAdvice.summary}
                      <span className={`source${shownAdvice.fromAI ? ' is-ai' : ''}`}>{shownAdvice.fromAI ? 'AI' : 'Offline fallback'}</span>
                    </p>
                    <p className="prep-advice-text">{shownAdvice.text}</p>
                    {!shownAdvice.fromAI && shownAdvice.fallbackReason && (
                      <p className="muted small">The AI was not used ({shownAdvice.fallbackReason}), so Java wrote this from the same numbers.</p>
                    )}
                  </div>
                )}
              </div>
            </section>

            <section className="block" aria-labelledby="dishes-title">
              <h2 id="dishes-title" className="block-title">
                Usual dishes at {current?.stallName}
              </h2>
              <p className="muted small block-lede">What the stall cooks on a normal day. Names must match the food it shares, so the planner can find its leftovers.</p>
              {plan.dishes.length > 0 && (
                <ul className="dish-list">
                  {plan.dishes.map((d) => (
                    <DishRow key={`${d.id}-${d.usual}`} dish={d} stall={stall} onSaved={changed} />
                  ))}
                </ul>
              )}
              <AddDish stall={stall} onSaved={changed} />
            </section>

            <section className="block" aria-labelledby="soon-title">
              <h2 id="soon-title" className="block-title">
                Coming up near this stall
              </h2>
              {later.length === 0 ? (
                <p className="muted">Nothing on the calendar in the next six weeks.</p>
              ) : (
                <ul className="soon-list">
                  {later.map((e) => {
                    const inRange = e.start <= plan.maxDate;
                    const target = e.start < plan.today ? plan.today : e.start;
                    return (
                      <li key={e.id} className="soon-row">
                        <span className="soon-when">{dateRange(e.start, e.end)}</span>
                        <span className="soon-name">
                          {e.name}
                          <span className="cell-sub">{e.typeLabel}</span>
                        </span>
                        <span className="soon-effect">{signedPercent(e.effect)}</span>
                        {inRange ? (
                          <Button variant="quiet" size="s" onClick={() => { pick(target); window.scrollTo({ top: 0, behavior: reduced ? 'auto' : 'smooth' }); }} aria-label={`Plan for ${e.name}`}>
                            Plan
                          </Button>
                        ) : (
                          <span className="soon-later muted small">in {e.daysAway} days</span>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>
          </>
        )
      )}
    </div>
  );
}
