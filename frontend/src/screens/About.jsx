import { useMemo } from 'react';
import { getBase, getMode, resetDemo } from '../api/client.js';
import { useNow } from '../lib/hooks.js';
import { money } from '../lib/format.js';
import { atTime, previewItem } from '../lib/preview.js';
import { PHOTO_CREDITS } from '../lib/credits.js';
import { useSession, useToast } from '../state.jsx';
import { PriceLine, nextDropText } from '../components/PriceLine.jsx';
import { Bullet, Button } from '../components/ui.jsx';

const MIN = 60_000;

/** Two example listings, one per food type, in the shape Java sends. */
function sampleItems(now) {
  const day = new Date(now);
  day.setHours(0, 0, 0, 0);
  return [
    atTime(previewItem({ type: 'COOKED', name: 'Nasi Campur (rice + 3 lauk)', price: 8, listedAt: now - 60 * MIN, hours: 4 }), now),
    atTime(previewItem({ type: 'PACKAGED', name: 'Wholemeal Bread Loaf', price: 5.5, listedAt: now - 2 * 24 * 60 * MIN, bestBefore: day.getTime() + 4 * 24 * 60 * MIN }), now),
  ];
}

const FLOW = [
  ['Browser', 'React page', 'You press Reserve. The page sends POST /api/reserve with itemId=F001&portions=2&name=Aina, plus this browser\'s device key.'],
  ['WebServer.java', 'JDK HttpServer', 'Receives the request on port 8080 and passes every /api/ path to ApiHandler. Photos people shared come from /photos/.'],
  ['ApiHandler.java', 'Routes', 'Reads the form with Params and the device key from the X-Device header, then calls the right Java method.'],
  ['Student.reserve()', 'The rules', 'The first time, FoodSaverApp makes a Student for this browser. Then it checks the no-show block, pending limit, portions and stock, and throws a custom exception if a rule is broken.'],
  ['DataStore + FileManager', 'Arrays and .txt', 'Changes the arrays and saves data/items.txt and data/reservations.txt straight away.'],
  ['JsonWriter.java', 'The answer', 'Builds the JSON reply by hand. A caught exception becomes { error, exception } with an HTTP error code.'],
];

const EXCEPTIONS = [
  ['InvalidInputException', '400', 'Bad portions, a price between RM0 and RM0.50, a file that is not a photo, a blocked student, a past best-before date'],
  ['InsufficientStockException', '409', 'Asking for more portions than are left'],
  ['NotFoundException', '404', 'An unknown food ID, pickup code or stall'],
  ['AccessDeniedException', '401 / 403', 'Changing food another phone shared, confirming its pickups, or an office page without signing in'],
  ['AIServiceException', '200', 'No config.txt, no connection or an AI reply in the wrong format. Caught inside Java, which switches to the offline fallback and says why'],
];

export function About() {
  const { status } = useSession();
  const toast = useToast();
  const now = useNow();
  const [cooked, packaged] = useMemo(() => sampleItems(now), [now]);
  const demo = getMode() === 'demo';

  return (
    <div className="about">
      <header className="large-title">
        <h1>How FoodSaver works</h1>
        <p className="large-title-lede">
          Cafeteria stalls at Universiti Malaya throw away good food every evening, and student events often end with food
          nobody eats. FoodSaver puts it all on one board: stalls sell leftovers cheaply before closing, and anyone can share
          food for free. It supports UN SDG 12.3 (halve food waste) and SDG 2 (zero hunger).
        </p>
      </header>

      <section className="about-section" aria-labelledby="nologin-title">
        <h2 id="nologin-title">No accounts</h2>
        <p className="about-text">
          Students and stalls don't log in. Everyone sees the same board. The first time you open FoodSaver, your browser
          makes up a long random key and keeps it; Java saves that key with the food you share and the pickups you reserve,
          so only your browser can change your food or confirm its pickups. The first time you reserve, you type your
          name, so the person sharing knows who is coming. Only the Campus Sustainability Office signs in, with a PIN.
        </p>
      </section>

      <section className="about-section" aria-labelledby="lines-title">
        <h2 id="lines-title">Two price lines</h2>
        <p className="about-text">
          Food a stall sells runs along a line to its closing time. Each stop is a deeper discount, and the green marker
          shows where it is now. The price you reserve at is locked, even if it drops after. Free food has no line: it is
          free from start to finish.
        </p>
        <div className="about-lines">
          {[cooked, packaged].map((item) => (
            <article key={item.id} className="about-line">
              <header>
                <Bullet type={item.type} />
                <div>
                  <h3>{item.type === 'COOKED' ? 'Cooked meals' : 'Packaged food'}</h3>
                  <p className="muted">
                    {item.type === 'COOKED'
                      ? 'Steps by hours left: 4 h or more, 2 to 4 h, 1 to 2 h, the last hour.'
                      : 'Steps by days left: a week or more, 3 to 6 days, 1 to 2 days, the last day.'}
                  </p>
                </div>
              </header>
              <PriceLine item={item} now={now} />
              <p className="food-next">
                {item.name} at {money(item.originalPrice)} is {money(item.price)} now. {nextDropText(item, now)}.
              </p>
            </article>
          ))}
        </div>
        <p className="about-text">
          Whoever shared it can also set a deeper deal at any time (up to 80% off, and only deeper than the current price),
          or ask the AI for a suggestion. A price never goes back up.
        </p>
      </section>

      <section className="about-section" aria-labelledby="flow-title">
        <h2 id="flow-title">How this page talks to Java</h2>
        <p className="about-text">
          The page you are looking at does no calculating. Every price, rule, save and report is done by the Java
          program. The page and Java talk over HTTP on your own computer, one request per action.
        </p>
        <ol className="flow">
          {FLOW.map(([title, tag, text], i) => (
            <li key={title} className="flow-stop">
              <span className="flow-n" aria-hidden="true">
                {i + 1}
              </span>
              <div>
                <h3>
                  {title} <span className="flow-tag">{tag}</span>
                </h3>
                <p>{text}</p>
              </div>
            </li>
          ))}
        </ol>

        <h3 className="about-sub">Custom exceptions, as you see them here</h3>
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th scope="col">Exception (thrown in Java)</th>
                <th scope="col" className="num">
                  HTTP
                </th>
                <th scope="col">When</th>
              </tr>
            </thead>
            <tbody>
              {EXCEPTIONS.map(([name, code, when]) => (
                <tr key={name}>
                  <td>
                    <code>{name}</code>
                  </td>
                  <td className="num">{code}</td>
                  <td>{when}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="about-text">
          Each one is caught in ApiHandler.java and shown on the page as a slip with the exception's name, like this:
        </p>
        <div className="errata" role="note">
          <div className="errata-body">
            <span className="errata-type">InsufficientStockException</span>
            <p>Only 2 portion(s) of Nasi Ayam Kunyit left, but you asked for 4.</p>
          </div>
        </div>
      </section>

      <section className="about-section" aria-labelledby="photos-title">
        <h2 id="photos-title">Sample photos</h2>
        <p className="about-text">
          The sample stalls, people and events are made up. Their photos are stand-ins from Wikimedia Commons, used under
          these licences. Photos people take in the app are saved by Java in data/photos/.
        </p>
        <ul className="credits">
          {PHOTO_CREDITS.map((c) => (
            <li key={c.file}>
              <img src={c.file} alt="" loading="lazy" />
              <span>
                <a href={c.url} target="_blank" rel="noreferrer">
                  {c.title}
                </a>
                <span className="credits-by">
                  {c.author} · {c.license}
                </span>
              </span>
            </li>
          ))}
        </ul>
      </section>

      <section className="about-section" aria-labelledby="backend-title">
        <h2 id="backend-title">This copy</h2>
        {demo ? (
          <>
            <p className="about-text">
              <strong>Demo mode.</strong> No Java backend answered at {getBase()}, so this page is running a JavaScript
              copy of the same rules with sample data, saved in this browser only. The AI features show their offline
              fallback. To use the real program, run <code>java -cp out foodsaver.Main</code> and open
              http://localhost:8080, or add <code>?api=http://localhost:8080</code> to this page's address.
            </p>
            <Button
              variant="secondary"
              onClick={() => {
                resetDemo();
                toast('Demo data reset to the sample set.');
                window.location.hash = '/';
                window.location.reload();
              }}
            >
              Reset the demo data
            </Button>
          </>
        ) : (
          <dl className="statement">
            <div className="statement-row">
              <dt>Backend</dt>
              <dd>{status?.backend}</dd>
            </div>
            <div className="statement-row">
              <dt>Address</dt>
              <dd>{getBase()}</dd>
            </div>
            <div className="statement-row">
              <dt>Data at start-up</dt>
              <dd>{status?.loadMessage}</dd>
            </div>
            <div className="statement-row">
              <dt>AI features</dt>
              <dd>{status?.aiConfigured ? 'On (config.txt found)' : `Offline fallbacks: ${status?.aiProblem}`}</dd>
            </div>
          </dl>
        )}
      </section>
    </div>
  );
}
