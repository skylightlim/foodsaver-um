import { useState } from 'react';
import { api } from '../../api/client.js';
import { useAction, useApi } from '../../lib/hooks.js';
import { money } from '../../lib/format.js';
import { useToast } from '../../state.jsx';
import { Button, Errata, Field, PageHead, SkeletonRows } from '../../components/ui.jsx';

export function Stalls() {
  const toast = useToast();
  const { data, error, loading, reload } = useApi('/api/admin/vendors', null, { refreshMs: 60_000 });
  const [form, setForm] = useState({ name: '', stall: '', location: '', pin: '' });
  const action = useAction();
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: k === 'pin' ? e.target.value.replace(/\D/g, '') : e.target.value }));

  async function add(e) {
    e.preventDefault();
    const res = await action.run(() => api('POST', '/api/admin/vendors', form));
    if (res) {
      toast(`${res.user.stallName} added. Its login is ${res.user.id} with the PIN you set.`);
      setForm({ name: '', stall: '', location: '', pin: '' });
      reload();
    }
  }

  return (
    <div className="admin">
      <PageHead title="Stalls">Every stall that can list food, and how much each has rescued so far.</PageHead>
      {error && <Errata error={error} />}
      {loading && !data ? (
        <SkeletonRows rows={3} />
      ) : (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Stall</th>
                <th scope="col">Owner</th>
                <th scope="col" className="num">
                  On sale
                </th>
                <th scope="col" className="num">
                  Listings
                </th>
                <th scope="col" className="num">
                  Rescued
                </th>
                <th scope="col" className="num">
                  Wasted
                </th>
                <th scope="col" className="num">
                  Earned
                </th>
              </tr>
            </thead>
            <tbody>
              {(data?.vendors || []).map((v) => (
                <tr key={v.id}>
                  <td className="code">{v.id}</td>
                  <td>
                    <span className="cell-main">{v.stallName}</span>
                    <span className="cell-sub">{v.location}</span>
                  </td>
                  <td>{v.owner}</td>
                  <td className="num">{v.live}</td>
                  <td className="num">{v.listings}</td>
                  <td className="num">{v.stats.portionsSaved}</td>
                  <td className="num">{v.stats.portionsWasted}</td>
                  <td className="num">{money(v.stats.revenue)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <section className="block" aria-labelledby="add-stall">
        <h2 id="add-stall" className="block-title">
          Add a stall
        </h2>
        <form className="form form-wide" onSubmit={add} noValidate>
          <div className="form-grid">
            <Field label="Owner's name">{(id) => <input id={id} className="input" value={form.name} onChange={set('name')} autoComplete="off" />}</Field>
            <Field label="Stall name">{(id) => <input id={id} className="input" value={form.stall} onChange={set('stall')} autoComplete="off" />}</Field>
            <Field label="Location" hint="For example KK12 Cafeteria">
              {(id) => <input id={id} className="input" value={form.location} onChange={set('location')} autoComplete="off" />}
            </Field>
            <Field label="PIN" hint="4 digits. Give it to the owner.">
              {(id) => <input id={id} className="input input-code input-short" inputMode="numeric" maxLength={4} value={form.pin} onChange={set('pin')} autoComplete="off" />}
            </Field>
          </div>
          <Errata error={action.error} onClose={() => action.setError(null)} />
          <div className="form-actions">
            <Button type="submit" variant="primary" busy={action.busy}>
              Add stall
            </Button>
          </div>
        </form>
      </section>
    </div>
  );
}
