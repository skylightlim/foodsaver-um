import { useMemo, useState } from 'react';
import { RefreshCw, RotateCcw } from 'lucide-react';
import { api, getMode } from '../../api/client.js';
import { useAction, useApi } from '../../lib/hooks.js';
import { useSession, useToast } from '../../state.jsx';
import { when } from '../../lib/format.js';
import { Button, Errata, PageHead, SkeletonRows } from '../../components/ui.jsx';

function size(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  return `${(bytes / 1024).toFixed(1)} KB`;
}

/** A .txt file shown with line numbers, the way it sits on disk. */
function FileView({ file }) {
  if (!file.exists) return <p className="muted">This file does not exist yet.</p>;
  const lines = file.content.replace(/\n$/, '').split('\n');
  return (
    <div className="file">
      <p className="file-meta">
        <code>{file.path}</code> · {size(file.bytes)} · {file.lines} lines
        {file.modified && <> · saved {when(file.modified, Date.now())}</>}
      </p>
      <pre className="file-view" tabIndex={0} aria-label={`Contents of ${file.name}`}>
        {lines.map((line, i) => (
          <span key={i} className={`file-line${line.startsWith('#') ? ' is-comment' : ''}`}>
            <span className="file-n" aria-hidden="true">
              {i + 1}
            </span>
            {line || ' '}
          </span>
        ))}
      </pre>
    </div>
  );
}

/** Deletes the data files and writes fresh sample data (Admin.resetToSampleData). */
function ResetData({ onDone }) {
  const [asking, setAsking] = useState(false);
  const action = useAction();
  const { refreshStatus } = useSession();
  const java = getMode() !== 'demo';
  return (
    <section className="block reset" aria-labelledby="reset-title">
      <h2 id="reset-title" className="block-title">
        Reset to sample data
      </h2>
      <p className="reset-text">
        Sample food closes a few hours after it is created, so on another day nothing is on sale. This deletes every file in{' '}
        <code>data/</code> and writes fresh sample data with food on sale now.{' '}
        {java ? (
          <>
            Reports and the AI log are kept. Starting Java with <code>--reset</code> does the same.
          </>
        ) : (
          'Reports and the AI log are kept.'
        )}
      </p>
      {!asking ? (
        <Button variant="secondary" onClick={() => setAsking(true)}>
          <RotateCcw size={16} aria-hidden="true" />
          Reset to sample data
        </Button>
      ) : (
        <div className="confirm reset-confirm">
          <p>Everything added since (stalls, students, listings, reservations, calendar entries, dishes) is lost.</p>
          <div className="confirm-actions">
            <Button
              variant="danger"
              busy={action.busy}
              onClick={async () => {
                const res = await action.run(() => api('POST', '/api/admin/reset'));
                if (res) {
                  setAsking(false);
                  refreshStatus?.();
                  onDone(res.message);
                }
              }}
            >
              Delete and reset
            </Button>
            <Button variant="quiet" onClick={() => setAsking(false)}>
              Keep my data
            </Button>
          </div>
        </div>
      )}
      <Errata error={action.error} onClose={() => action.setError(null)} />
    </section>
  );
}

/** Shows the .txt files Java reads and writes: the evidence for file I/O and reload on restart. */
export function Files() {
  const toast = useToast();
  const { data, error, loading, reload } = useApi('/api/admin/files', null, { refreshMs: 0 });
  const [pick, setPick] = useState('data/items.txt');

  const files = useMemo(() => {
    if (!data) return [];
    return [...data.dataFiles, data.aiLog, ...data.reports];
  }, [data]);
  const current = files.find((f) => f.path === pick || f.path.endsWith('/' + pick)) || files[0];

  return (
    <div className="admin files">
      <PageHead
        title="Saved files"
        actions={
          <Button variant="secondary" onClick={reload}>
            <RefreshCw size={16} aria-hidden="true" />
            Read again
          </Button>
        }
      >
        Everything is kept in plain .txt files next to the program. Java reads them when it starts and writes them after
        every change.
      </PageHead>

      {error && <Errata error={error} />}
      {loading && !data ? (
        <SkeletonRows rows={4} />
      ) : (
        data && (
          <>
            <dl className="statement statement-tight">
              <div className="statement-row">
                <dt>At start-up</dt>
                <dd>{data.loadMessage}</dd>
              </div>
              <div className="statement-row">
                <dt>Started</dt>
                <dd>{when(data.startedAt, Date.now())}</dd>
              </div>
              <div className="statement-row">
                <dt>Folder</dt>
                <dd>
                  <code>{data.workingDir}</code>
                </dd>
              </div>
              <div className="statement-row">
                <dt>config.txt (AI key)</dt>
                <dd>{data.configExists ? 'Found' : 'Not found: AI features use offline fallbacks'}</dd>
              </div>
            </dl>

            <div className="files-layout">
              <nav className="file-list" aria-label="Files">
                <p className="file-group">data/</p>
                {data.dataFiles.map((f) => (
                  <button key={f.path} type="button" className="file-pick" aria-current={current?.path === f.path} onClick={() => setPick(f.path)}>
                    <span>{f.name}</span>
                    <span className="muted">{f.exists ? `${f.lines} lines` : 'missing'}</span>
                  </button>
                ))}
                <p className="file-group">AI</p>
                <button type="button" className="file-pick" aria-current={current?.path === data.aiLog.path} onClick={() => setPick(data.aiLog.path)}>
                  <span>{data.aiLog.name}</span>
                  <span className="muted">{data.aiLog.exists ? `${data.aiLog.lines} lines` : 'empty'}</span>
                </button>
                <p className="file-group">reports/</p>
                {data.reports.length === 0 && <p className="muted small file-none">No reports yet. Make one on the Report page.</p>}
                {data.reports.map((f) => (
                  <button key={f.path} type="button" className="file-pick" aria-current={current?.path === f.path} onClick={() => setPick(f.path)}>
                    <span>{f.name.replace(/^waste_report_/, '')}</span>
                    <span className="muted">{size(f.bytes)}</span>
                  </button>
                ))}
              </nav>
              <div className="file-main">{current && <FileView file={current} />}</div>
            </div>
            <ResetData
              onDone={(msg) => {
                toast(msg);
                reload();
              }}
            />
          </>
        )
      )}
    </div>
  );
}
