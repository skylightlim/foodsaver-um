import { useState } from 'react';
import { api } from '../../api/client.js';
import { useAction, useApi } from '../../lib/hooks.js';
import { useToast } from '../../state.jsx';
import { Button, Errata, NoShowMeter, PageHead, SkeletonRows } from '../../components/ui.jsx';

function UnblockButton({ student, onDone }) {
  const action = useAction();
  return (
    <>
      <Button
        variant={student.blocked ? 'primary' : 'quiet'}
        size="s"
        busy={action.busy}
        onClick={async () => {
          const res = await action.run(() => api('POST', '/api/admin/unblock', { studentId: student.id }));
          if (res) onDone(`${res.user.name}'s no-shows are cleared.`);
        }}
      >
        {student.blocked ? 'Unblock' : 'Clear no-shows'}
      </Button>
      {action.error && <Errata error={action.error} onClose={() => action.setError(null)} />}
    </>
  );
}

export function Students() {
  const toast = useToast();
  const { data, error, loading, reload } = useApi('/api/admin/students', null, { refreshMs: 60_000 });
  const [id, setId] = useState('');
  const byId = useAction();
  const students = data?.students || [];
  const blocked = students.filter((s) => s.blocked).length;

  const done = (msg) => {
    toast(msg);
    reload();
  };

  return (
    <div className="admin">
      <PageHead title="Students">
        A student is blocked from reserving after 3 no-shows. Unblocking sets their count back to 0.
      </PageHead>

      <form
        className="inline-form"
        onSubmit={async (e) => {
          e.preventDefault();
          const res = await byId.run(() => api('POST', '/api/admin/unblock', { studentId: id.trim() }));
          if (res) {
            setId('');
            done(`${res.user.name} (${res.user.id}) is unblocked.`);
          }
        }}
        noValidate
      >
        <label className="field-label" htmlFor="unblock-id">
          Unblock by student ID
        </label>
        <div className="code-check-row">
          <input id="unblock-id" className="input input-code input-short" value={id} onChange={(e) => setId(e.target.value.toUpperCase())} placeholder="S003" autoComplete="off" />
          <Button type="submit" variant="secondary" busy={byId.busy}>
            Unblock
          </Button>
        </div>
        <Errata error={byId.error} onClose={() => byId.setError(null)} />
      </form>

      {error && <Errata error={error} />}
      {loading && !data ? (
        <SkeletonRows rows={3} />
      ) : (
        <section className="block" aria-labelledby="students-title">
          <h2 id="students-title" className="block-title">
            {students.length} students · {blocked} blocked
          </h2>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Name</th>
                  <th scope="col">No-shows</th>
                  <th scope="col" className="num">
                    Waiting
                  </th>
                  <th scope="col">
                    <span className="sr-only">Action</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {students.map((s) => (
                  <tr key={s.id} className={s.blocked ? 'is-flagged' : ''}>
                    <td className="code">{s.id}</td>
                    <td>
                      {s.name}
                      {s.blocked && <span className="tag tag-err">Blocked</span>}
                    </td>
                    <td>
                      <NoShowMeter count={s.noShows} limit={s.noShowLimit} />
                    </td>
                    <td className="num">{s.pending}</td>
                    <td className="cell-action">{s.noShows > 0 && <UnblockButton student={s} onDone={done} />}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  );
}
