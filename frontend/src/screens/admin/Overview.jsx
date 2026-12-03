import { useState } from 'react';
import { useApi, useNow } from '../../lib/hooks.js';
import { kg, money, when } from '../../lib/format.js';
import { Errata, PageHead, Segmented, SkeletonRows, StatusTag } from '../../components/ui.jsx';

const PERIODS = [
  { value: '1', label: 'Today' },
  { value: '7', label: '7 days' },
  { value: '30', label: '30 days' },
  { value: '365', label: 'Year' },
];

/**
 * Rescued vs wasted portions for one stall, as a thin stacked bar.
 * Wasted is hatched as well as red, so the two parts never rely on colour alone,
 * and the exact numbers sit in their own table columns.
 */
function RescueBar({ saved, wasted, max, label }) {
  const total = saved + wasted;
  const w = max > 0 ? (total / max) * 100 : 0;
  const tip = `${label}: ${saved} rescued, ${wasted} wasted`;
  if (total === 0) return <span className="rbar-none">No food yet</span>;
  return (
    <span className="rbar" title={tip} aria-label={tip} role="img">
      <span className="rbar-track" style={{ width: `${Math.max(w, 4)}%` }}>
        {saved > 0 && <span className="rbar-saved" style={{ flexGrow: saved }} />}
        {wasted > 0 && <span className="rbar-wasted" style={{ flexGrow: wasted }} />}
      </span>
    </span>
  );
}

export function Overview() {
  const now = useNow();
  const [days, setDays] = useState('7');
  const { data, error, loading } = useApi('/api/admin/impact', { days }, { refreshMs: 60_000 });
  const items = useApi('/api/admin/items', null, { refreshMs: 60_000 });
  const s = data?.stats;
  const vendors = data?.vendors || [];
  const max = Math.max(1, ...vendors.map((v) => v.stats.portionsSaved + v.stats.portionsWasted));
  const live = (items.data?.items || []).filter((i) => i.available);

  return (
    <div className="admin">
      <PageHead title="Food waste overview">Rescued and wasted food across every stall, counted by Java from the saved records.</PageHead>

      <div className="period">
        <Segmented label="Period" name="period" value={days} onChange={setDays} options={PERIODS} />
      </div>

      {error && <Errata error={error} />}
      {loading && !s ? (
        <SkeletonRows rows={4} />
      ) : (
        s && (
          <>
            <div className="headline">
              <p className="headline-line">
                <strong>{s.rescueRate.toFixed(0)}%</strong> of surplus portions were rescued{' '}
                {PERIODS.find((p) => p.value === days)?.label === 'Today' ? 'today' : `in the last ${days} days`}.
              </p>
              <p className="headline-text">
                {s.portionsSaved} portions collected and {s.portionsWasted} wasted ({s.noShowPortions} of them no-shows).{' '}
                {s.portionsPending > 0 && `${s.portionsPending} more are waiting for pickup.`}
              </p>
            </div>

            <div className="split">
              <section aria-labelledby="totals-title">
                <h2 id="totals-title" className="block-title">
                  Totals
                </h2>
                <dl className="statement">
                  {[
                    ['Listings posted', `${s.listings} (${s.portionsListed} portions)`],
                    ['Food saved', kg(s.kgSaved)],
                    ['CO₂ avoided', kg(s.co2Avoided)],
                    ['Students saved', money(s.moneySaved)],
                    ['Stalls earned', money(s.revenue)],
                  ].map(([k, v]) => (
                    <div key={k} className="statement-row">
                      <dt>{k}</dt>
                      <dd>{v}</dd>
                    </div>
                  ))}
                </dl>
              </section>

              <section aria-labelledby="stalls-title">
                <div className="block-head">
                  <h2 id="stalls-title" className="block-title">
                    By stall
                  </h2>
                  <div className="legend">
                    <span className="legend-item">
                      <i className="sw sw-saved" aria-hidden="true" /> Rescued
                    </span>
                    <span className="legend-item">
                      <i className="sw sw-wasted" aria-hidden="true" /> Wasted
                    </span>
                  </div>
                </div>
                <div className="table-wrap">
                  <table className="table">
                    <thead>
                      <tr>
                        <th scope="col">Stall</th>
                        <th scope="col" className="col-bar">
                          <span className="sr-only">Rescued and wasted</span>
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
                      {vendors.map((v) => (
                        <tr key={v.id}>
                          <td>
                            <span className="cell-main">{v.stallName}</span>
                            <span className="cell-sub">{v.location}</span>
                          </td>
                          <td className="col-bar">
                            <RescueBar saved={v.stats.portionsSaved} wasted={v.stats.portionsWasted} max={max} label={v.stallName} />
                          </td>
                          <td className="num">{v.stats.portionsSaved}</td>
                          <td className="num">{v.stats.portionsWasted}</td>
                          <td className="num">{money(v.stats.revenue)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>
            </div>
          </>
        )
      )}

      <section className="block" aria-labelledby="live-title">
        <h2 id="live-title" className="block-title">
          On sale now ({live.length})
        </h2>
        {items.error && <Errata error={items.error} />}
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Food</th>
                <th scope="col">Stall</th>
                <th scope="col" className="num">
                  Left
                </th>
                <th scope="col" className="num">
                  Price
                </th>
                <th scope="col">Closes</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {live.map((i) => (
                <tr key={i.id}>
                  <td className="code">{i.id}</td>
                  <td>
                    <span className={`type-dot ${i.type === 'COOKED' ? 'line-cooked' : 'line-packaged'}`} aria-hidden="true" />
                    {i.name}
                  </td>
                  <td>{i.stallName}</td>
                  <td className="num">{i.quantity}</td>
                  <td className="num">
                    {money(i.price)} <span className="muted">−{i.discount}%</span>
                  </td>
                  <td>{when(i.expiresAt, now)}</td>
                  <td>
                    <StatusTag status={i.status} kind="item" />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
