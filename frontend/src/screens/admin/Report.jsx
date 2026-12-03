import { useState } from 'react';
import { FileText, Sparkles } from 'lucide-react';
import { api } from '../../api/client.js';
import { useAction } from '../../lib/hooks.js';
import { useToast } from '../../state.jsx';
import { Button, Errata, Field, PageHead } from '../../components/ui.jsx';

/** AI feature 3: the waste report, written by the AI and saved by Java to reports/. */
export function Report() {
  const toast = useToast();
  const [days, setDays] = useState('7');
  const [report, setReport] = useState(null);
  const action = useAction();

  async function generate(e) {
    e.preventDefault();
    const res = await action.run(() => api('POST', '/api/admin/report', { days }));
    if (res) {
      setReport(res);
      toast(res.savedPath ? `Report saved to ${res.savedPath}.` : 'Report made, but it could not be saved.', res.savedPath ? 'ok' : 'err');
    }
  }

  return (
    <div className="report">
      <PageHead title="Waste report">
        Java counts the figures, the AI writes the summary, and the whole report is saved as a .txt file in reports/.
      </PageHead>

      <form className="report-form" onSubmit={generate} noValidate>
        <Field label="Days to cover" hint="1 to 365">
          {(id) => <input id={id} className="input input-short" inputMode="numeric" value={days} onChange={(e) => setDays(e.target.value.replace(/[^\d-]/g, ''))} />}
        </Field>
        <div className="chips" role="group" aria-label="Quick periods">
          {['1', '7', '30'].map((d) => (
            <button key={d} type="button" className="chip" aria-pressed={days === d} onClick={() => setDays(d)}>
              {d === '1' ? 'Today' : `${d} days`}
            </button>
          ))}
        </div>
        <Button type="submit" variant="primary" size="l" busy={action.busy}>
          <Sparkles size={18} aria-hidden="true" />
          Write the report
        </Button>
      </form>
      <Errata error={action.error} onClose={() => action.setError(null)} />

      {report && (
        <section className="block" aria-labelledby="report-title" aria-live="polite">
          <div className="plan-head">
            <h2 id="report-title" className="block-title">
              Last {report.days} day{report.days === 1 ? '' : 's'}
            </h2>
            <span className={`source${report.fromAI ? ' is-ai' : ''}`}>{report.fromAI ? 'Written by AI' : 'Template (AI offline)'}</span>
          </div>
          {!report.fromAI && report.fallbackReason && <p className="muted small">The AI was not used: {report.fallbackReason}</p>}
          <div className="ai-text report-narrative">{report.narrative}</div>
          <p className="saved-path">
            <FileText size={16} aria-hidden="true" />
            {report.savedPath ? (
              <>
                Saved as <code>{report.savedPath}</code>. Open it on the <a href="#/admin/files">Files</a> page.
              </>
            ) : (
              'Not saved: Java could not write to reports/.'
            )}
          </p>
          <details className="raw">
            <summary>Show the full .txt file</summary>
            <pre className="file-view">{report.fullText}</pre>
          </details>
        </section>
      )}
    </div>
  );
}
