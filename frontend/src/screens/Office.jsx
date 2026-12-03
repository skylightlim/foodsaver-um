import { useState } from 'react';
import { Building2 } from 'lucide-react';
import { useAction } from '../lib/hooks.js';
import { go } from '../lib/router.js';
import { useSession, useToast } from '../state.jsx';
import { Button, Errata, Field } from '../components/ui.jsx';

/**
 * Sign-in for the Campus Sustainability Office, the only role that logs in.
 * Students and stalls use the app without an account.
 */
export function Office({ query }) {
  const { login, notice, setNotice } = useSession();
  const toast = useToast();
  const [id, setId] = useState('');
  const [pin, setPin] = useState('');
  const action = useAction();
  const next = query.get('next');

  async function submit(e) {
    e.preventDefault();
    const user = await action.run(() => login(id.trim(), pin.trim()));
    if (user) {
      toast(`Signed in as ${user.name}.`);
      go(next && next.startsWith('/admin') ? next : '/admin');
    }
  }

  return (
    <div className="office">
      <section className="office-panel" aria-labelledby="office-title">
        <span className="office-icon" aria-hidden="true">
          <Building2 size={26} />
        </span>
        <h1 id="office-title">Campus office</h1>
        <p className="office-lede">
          For the Campus Sustainability Office: reports, stalls, the campus calendar and the data files. Students and stalls
          don't need an account, they just use the app.
        </p>
        {notice && typeof notice === 'object' ? (
          <Errata error={notice} onClose={() => setNotice(null)} />
        ) : (
          notice && <p className="notice">{notice}</p>
        )}
        <form onSubmit={submit} className="form" noValidate>
          <Field label="Office ID">
            {(fid) => (
              <input id={fid} className="input input-code" value={id} onChange={(e) => setId(e.target.value.toUpperCase())} autoComplete="username" autoCapitalize="characters" spellCheck="false" placeholder="A001" />
            )}
          </Field>
          <Field label="PIN">
            {(fid) => (
              <input id={fid} className="input input-code" type="password" inputMode="numeric" maxLength={4} value={pin} onChange={(e) => setPin(e.target.value.replace(/\D/g, ''))} autoComplete="current-password" placeholder="4 digits" />
            )}
          </Field>
          <Errata error={action.error} />
          <Button type="submit" variant="primary" size="l" busy={action.busy} className="btn-block">
            Sign in
          </Button>
        </form>
        <p className="office-sample">
          Sample office account: <button type="button" className="link-btn" onClick={() => { setId('A001'); setPin('9999'); }}>A001, PIN 9999</button>
        </p>
      </section>
    </div>
  );
}
