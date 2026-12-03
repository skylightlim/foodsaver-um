import { useState } from 'react';
import { api } from '../../api/client.js';
import { useAction, useApi } from '../../lib/hooks.js';
import { dateRange, signedPercent } from '../../lib/format.js';
import { useToast } from '../../state.jsx';
import { Button, Errata, Field, PageHead, Segmented, SkeletonRows } from '../../components/ui.jsx';

const TYPES = [
  { value: 'HOLIDAY', label: 'Public holiday', usual: -40 },
  { value: 'TERM', label: 'Semester dates', usual: -50 },
  { value: 'EVENT', label: 'Campus event', usual: 25 },
];

function StallsCell({ stalls, total }) {
  if (stalls.length === total) return <span>All {total}</span>;
  if (stalls.length === 0) return <span className="muted">None (no stall there)</span>;
  return <span>{stalls.join(', ')}</span>;
}

function RemoveCell({ entry, onRemoved }) {
  const [asking, setAsking] = useState(false);
  const action = useAction();
  if (!asking) {
    return (
      <Button variant="quiet" size="s" onClick={() => setAsking(true)} aria-label={`Remove ${entry.name}`}>
        Remove
      </Button>
    );
  }
  return (
    <span className="row-confirm">
      <Button
        variant="danger"
        size="s"
        busy={action.busy}
        onClick={async () => {
          const res = await action.run(() => api('POST', '/api/admin/calendar/remove', { entryId: entry.id }));
          if (res) onRemoved(`${res.removed} removed from the calendar.`);
        }}
      >
        Remove
      </Button>
      <Button variant="quiet" size="s" onClick={() => setAsking(false)}>
        Keep
      </Button>
      {action.error && <span className="text-err small">{action.error.exception}: {action.error.message}</span>}
    </span>
  );
}

function AddEntry({ onAdded }) {
  const empty = { type: 'EVENT', name: '', start: '', end: '', place: '', percent: '', direction: 'more' };
  const [form, setForm] = useState(empty);
  const [touchedDirection, setTouchedDirection] = useState(false);
  const action = useAction();
  const type = TYPES.find((t) => t.value === form.type);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  function pickType(value) {
    const usual = TYPES.find((t) => t.value === value).usual;
    setForm((f) => ({ ...f, type: value, direction: touchedDirection ? f.direction : usual < 0 ? 'fewer' : 'more' }));
  }

  async function add(e) {
    e.preventDefault();
    const params = { type: form.type, name: form.name, start: form.start, end: form.end, place: form.type === 'EVENT' ? form.place : '' };
    if (form.percent !== '') params.effect = (form.direction === 'fewer' ? '-' : '') + form.percent;
    const res = await action.run(() => api('POST', '/api/admin/calendar', params));
    if (res) {
      const n = res.entry.stalls.length;
      onAdded(`${res.entry.name} added (${res.entry.effectText}). It affects ${n === 1 ? '1 stall' : `${n} stalls`}.`);
      setForm(empty);
      setTouchedDirection(false);
    }
  }

  return (
    <form className="form form-wide" onSubmit={add} noValidate>
      <div className="field">
        <span className="field-label">Type</span>
        <Segmented label="Type" name="cal-type" value={form.type} onChange={pickType} options={TYPES} />
      </div>
      <div className="form-grid">
        <Field label="Name" hint="For example: Convocation, Career Fair, Sports Day">
          {(id) => <input id={id} className="input" value={form.name} onChange={set('name')} autoComplete="off" />}
        </Field>
        {form.type === 'EVENT' ? (
          <Field label="Where" hint="A building or college, e.g. FSKTM or KK12. Stalls whose location contains it are affected. Empty = whole campus.">
            {(id) => <input id={id} className="input" value={form.place} onChange={set('place')} autoComplete="off" />}
          </Field>
        ) : (
          <div className="field">
            <span className="field-label">Where</span>
            <p className="field-static">Whole campus (every stall)</p>
          </div>
        )}
        <Field label="First day">{(id) => <input id={id} type="date" className="input input-date" value={form.start} onChange={set('start')} />}</Field>
        <Field label="Last day" hint="Leave empty for a one-day entry">
          {(id) => <input id={id} type="date" className="input input-date" value={form.end} min={form.start || undefined} onChange={set('end')} />}
        </Field>
      </div>
      <div className="field">
        <label className="field-label" htmlFor="cal-percent">
          Crowd change
        </label>
        <div className="crowd-input">
          <span>About</span>
          <div className="percent">
            <input
              id="cal-percent"
              className="input input-percent"
              inputMode="numeric"
              placeholder={String(Math.abs(type.usual))}
              value={form.percent}
              onChange={(e) => setForm((f) => ({ ...f, percent: e.target.value.replace(/\D/g, '').slice(0, 3) }))}
            />
            <span aria-hidden="true">%</span>
          </div>
          <Segmented
            label="Fewer or more customers"
            name="cal-direction"
            value={form.direction}
            onChange={(v) => {
              setTouchedDirection(true);
              setForm((f) => ({ ...f, direction: v }));
            }}
            options={[
              { value: 'fewer', label: 'fewer' },
              { value: 'more', label: 'more' },
            ]}
          />
          <span>customers</span>
        </div>
        <p className="field-hint">
          Leave the % empty to use the usual estimate for a {type.label.toLowerCase()}: {signedPercent(type.usual)}.
        </p>
      </div>
      <Errata error={action.error} onClose={() => action.setError(null)} />
      <div className="form-actions">
        <Button type="submit" variant="primary" busy={action.busy}>
          Add to calendar
        </Button>
      </div>
    </form>
  );
}

/** The campus calendar every stall's prep plan is based on. */
export function Calendar() {
  const toast = useToast();
  const [show, setShow] = useState('coming');
  const { data, error, loading, reload } = useApi('/api/admin/calendar', null, { refreshMs: 0 });
  const all = data?.entries || [];
  const coming = all.filter((e) => !e.past);
  const past = all.filter((e) => e.past);
  const entries = show === 'coming' ? coming : show === 'past' ? past : all;
  const changed = (msg) => {
    toast(msg);
    reload();
  };

  return (
    <div className="admin">
      <PageHead title="Campus calendar">
        Public holidays, UM semester dates and campus events. Each stall sees the ones that affect it on its Plan ahead
        page, with a heads-up three days before. Crowd changes are estimates: adjust them to what the stalls really see.
      </PageHead>

      <div className="chips" role="group" aria-label="Show">
        <button type="button" className="chip" aria-pressed={show === 'coming'} onClick={() => setShow('coming')}>
          Now and coming up <span className="chip-count">{coming.length}</span>
        </button>
        <button type="button" className="chip" aria-pressed={show === 'past'} onClick={() => setShow('past')}>
          Past <span className="chip-count">{past.length}</span>
        </button>
        <button type="button" className="chip" aria-pressed={show === 'all'} onClick={() => setShow('all')}>
          All <span className="chip-count">{all.length}</span>
        </button>
      </div>

      {error && <Errata error={error} />}
      {loading && !data ? (
        <SkeletonRows rows={5} />
      ) : entries.length === 0 ? (
        <p className="muted">Nothing here.</p>
      ) : (
        <div className="table-wrap">
          <table className="table cal-table">
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">When</th>
                <th scope="col">What</th>
                <th scope="col">Where</th>
                <th scope="col" className="num">
                  Crowd
                </th>
                <th scope="col">Stalls affected</th>
                <th scope="col">
                  <span className="sr-only">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {entries.map((e) => (
                <tr key={e.id} className={e.past ? 'is-past' : undefined}>
                  <td className="code">{e.id}</td>
                  <td className="cal-when-cell">{dateRange(e.start, e.end)}</td>
                  <td>
                    <span className="cell-main cal-what">{e.name}</span>
                    <span className="cell-sub">
                      {e.typeLabel} · {e.source}
                    </span>
                  </td>
                  <td>{e.place}</td>
                  <td className="num cal-crowd">{signedPercent(e.effect)}</td>
                  <td className="cal-stalls">
                    <StallsCell stalls={e.stalls} total={data.stallCount} />
                  </td>
                  <td className="cell-action">
                    <RemoveCell entry={e} onRemoved={changed} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <section className="block" aria-labelledby="add-cal">
        <h2 id="add-cal" className="block-title">
          Add to the calendar
        </h2>
        <AddEntry onAdded={changed} />
      </section>

      <p className="muted small cal-sources">
        The sample dates come from the{' '}
        <a href="https://aasd.um.edu.my/academic-calendar" target="_blank" rel="noreferrer">
          UM academic calendar 2026/2027
        </a>{' '}
        and the{' '}
        <a href="https://www.kabinet.gov.my/hari-kelepasan-am/" target="_blank" rel="noreferrer">
          public holiday list from the Prime Minister's Department
        </a>{' '}
        (Kuala Lumpur). Holidays that follow the moon may move by a day.
      </p>
    </div>
  );
}
