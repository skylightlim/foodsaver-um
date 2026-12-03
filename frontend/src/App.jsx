import { useEffect, useState } from 'react';
import {
  CalendarDays, Camera, ChartColumn, ChefHat, Database, FileText, LogOut, Store, Ticket as TicketIcon, Users,
  Utensils, WalletCards,
} from 'lucide-react';
import { api, getMode } from './api/client.js';
import { useRoute, go } from './lib/router.js';
import { useSession } from './state.jsx';
import { Board } from './screens/Board.jsx';
import { Share } from './screens/Share.jsx';
import { Mine } from './screens/Mine.jsx';
import { MealPlanner } from './screens/MealPlanner.jsx';
import { PlanAhead } from './screens/PlanAhead.jsx';
import { Office } from './screens/Office.jsx';
import { About } from './screens/About.jsx';
import { Overview } from './screens/admin/Overview.jsx';
import { Report } from './screens/admin/Report.jsx';
import { Stalls } from './screens/admin/Stalls.jsx';
import { Students } from './screens/admin/Students.jsx';
import { Files } from './screens/admin/Files.jsx';
import { Calendar } from './screens/admin/Calendar.jsx';

/** Everyone sees the same app: no student or stall login. */
const NAV = [
  { to: '/', label: 'Food', icon: Utensils },
  { to: '/meal', label: 'Meal plan', icon: WalletCards },
  { to: '/share', label: 'Share', icon: Camera },
  { to: '/mine', label: 'Mine', icon: TicketIcon },
  { to: '/stalls', label: 'Stalls', icon: ChefHat },
];

/** The Campus Sustainability Office, the only role that signs in. */
const OFFICE_NAV = [
  { to: '/admin', label: 'Overview', icon: ChartColumn },
  { to: '/admin/report', label: 'Report', icon: FileText },
  { to: '/admin/stalls', label: 'Stalls', icon: Store },
  { to: '/admin/students', label: 'Students', icon: Users },
  { to: '/admin/calendar', label: 'Calendar', icon: CalendarDays },
  { to: '/admin/files', label: 'Files', icon: Database },
];

const SCREENS = {
  '/': { el: Board },
  '/share': { el: Share },
  '/mine': { el: Mine },
  '/meal': { el: MealPlanner },
  '/stalls': { el: PlanAhead },
  '/about': { el: About },
  '/office': { el: Office },
  '/admin': { el: Overview, admin: true },
  '/admin/report': { el: Report, admin: true },
  '/admin/stalls': { el: Stalls, admin: true },
  '/admin/students': { el: Students, admin: true },
  '/admin/calendar': { el: Calendar, admin: true },
  '/admin/files': { el: Files, admin: true },
};

function Mark() {
  return (
    <svg className="mark" viewBox="0 0 64 64" aria-hidden="true">
      <rect width="64" height="64" rx="15" fill="var(--tint)" />
      <path d="M14 38h36" stroke="var(--on-tint)" strokeWidth="4.5" strokeLinecap="round" opacity="0.55" />
      <circle cx="20" cy="38" r="4.5" fill="var(--on-tint)" opacity="0.55" />
      <circle cx="44" cy="38" r="8" fill="var(--on-tint)" />
      <path d="M22 24c4-7 16-7 20 0" stroke="var(--on-tint)" strokeWidth="4.5" strokeLinecap="round" fill="none" />
    </svg>
  );
}

function BackendPill({ status, offline }) {
  const demo = getMode() === 'demo';
  const text = offline ? 'Backend offline' : demo ? 'Demo' : 'Java';
  const title = offline
    ? 'The Java backend stopped answering'
    : demo
      ? 'No Java backend found: running a browser copy of the rules with sample data'
      : `${status?.backend || 'Java'} · AI ${status?.aiConfigured ? 'on' : 'off (offline fallbacks)'}`;
  return (
    <a href="#/about" className={`pill${offline ? ' is-off' : demo ? ' is-demo' : ' is-live'}`} title={title} aria-label={`${text}. ${title}`}>
      <i aria-hidden="true" />
      <span>{text}</span>
    </a>
  );
}

const isCurrent = (path, to) => (to === '/' || to === '/admin' ? path === to : path === to || path.startsWith(to + '/'));

function TopBar({ items, path, offline, office }) {
  const { user, status, logout } = useSession();
  return (
    <header className="topbar">
      <div className="wrap topbar-inner">
        <a href={office ? '#/admin' : '#/'} className="brand" aria-label="FoodSaver UM home">
          <Mark />
          <span className="brand-name">FoodSaver</span>
          {office && <span className="brand-tag">Campus office</span>}
        </a>
        <nav className="topnav" aria-label="Main">
          {items.map((i) => (
            <a key={i.to} href={`#${i.to}`} className="topnav-link" aria-current={isCurrent(path, i.to) ? 'page' : undefined}>
              {i.label}
            </a>
          ))}
        </nav>
        <div className="topbar-right">
          <BackendPill status={status} offline={offline} />
          {user && (
            <>
              {office ? (
                <a className="topbar-link" href="#/">
                  Food board
                </a>
              ) : (
                <a className="topbar-link" href="#/admin">
                  Office
                </a>
              )}
              <button
                type="button"
                className="icon-btn"
                onClick={async () => {
                  await logout();
                  go('/');
                }}
                aria-label="Sign out of the campus office"
                title="Sign out"
              >
                <LogOut size={18} aria-hidden="true" />
              </button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}

function TabBar({ items, path }) {
  return (
    <nav className="tabbar" aria-label="Main">
      {items.map(({ to, label, icon: Icon }) => (
        <a key={to} href={`#${to}`} className="tab" aria-current={isCurrent(path, to) ? 'page' : undefined}>
          <Icon size={23} strokeWidth={isCurrent(path, to) ? 2.2 : 1.8} aria-hidden="true" />
          <span>{label}</span>
        </a>
      ))}
    </nav>
  );
}

function DemoStrip() {
  const [hidden, setHidden] = useState(() => {
    try {
      return sessionStorage.getItem('foodsaver.demoStrip') === 'hidden';
    } catch {
      return false;
    }
  });
  if (getMode() !== 'demo' || hidden) return null;
  return (
    <div className="strip strip-demo">
      <div className="wrap strip-inner">
        <p>
          <strong>Demo.</strong> No Java backend answered, so this page runs a browser copy of the rules with sample data.{' '}
          <a href="#/about">How it works</a>
        </p>
        <button
          type="button"
          className="link-btn"
          onClick={() => {
            setHidden(true);
            try {
              sessionStorage.setItem('foodsaver.demoStrip', 'hidden');
            } catch {
              /* ignore */
            }
          }}
        >
          Hide
        </button>
      </div>
    </div>
  );
}

export default function App() {
  const { ready, user, refreshStatus } = useSession();
  const { path, query } = useRoute();
  const [offline, setOffline] = useState(false);
  const admin = user?.role === 'ADMIN';

  // Java mode: notice when the backend stops (and when it comes back)
  useEffect(() => {
    if (!ready || getMode() !== 'java') return undefined;
    const id = setInterval(async () => {
      try {
        await api('GET', '/api/status');
        if (offline) refreshStatus();
        setOffline(false);
      } catch {
        setOffline(true);
      }
    }, offline ? 4000 : 20000);
    return () => clearInterval(id);
  }, [ready, offline, refreshStatus]);

  // unknown pages go to the board; office pages need the office signed in
  const screen = SCREENS[path];
  useEffect(() => {
    if (!ready) return;
    if (!screen) go('/');
    else if (screen.admin && !admin) go(`/office?next=${encodeURIComponent(path)}`);
    else if (path === '/office' && admin) go('/admin');
  }, [ready, screen, admin, path]);

  if (!ready) {
    return (
      <div className="boot" role="status">
        <Mark />
        <p>Connecting…</p>
      </div>
    );
  }

  const inOffice = admin && (path.startsWith('/admin') || path === '/office');
  const items = inOffice ? OFFICE_NAV : NAV;
  const Screen = screen && (!screen.admin || admin) ? screen.el : null;
  return (
    <div className={`app${inOffice ? ' in-office' : ''}`}>
      <a href="#main" className="skip-link" onClick={(e) => { e.preventDefault(); document.getElementById('main')?.focus(); }}>
        Skip to content
      </a>
      <TopBar items={items} path={path} offline={offline} office={inOffice} />
      {offline && (
        <div className="strip strip-off" role="alert">
          <div className="wrap strip-inner">
            <p>
              <strong>The Java backend is not answering.</strong> Your data is safe in data/. Start it again with{' '}
              <code>java -cp out foodsaver.Main</code> and this page reconnects by itself.
            </p>
          </div>
        </div>
      )}
      <DemoStrip />
      <main id="main" tabIndex={-1} className="wrap main">
        {Screen && <Screen query={query} />}
      </main>
      <footer className="wrap footer">
        <p>FoodSaver UM · WIX1002 Fundamentals of Programming · SDG 12.3 and SDG 2</p>
        <p className="footer-links">
          <a href="#/about">How it works</a>
          {admin ? <a href="#/admin">Campus office</a> : <a href="#/office">Campus office sign-in</a>}
        </p>
      </footer>
      <TabBar items={items} path={path} />
    </div>
  );
}
