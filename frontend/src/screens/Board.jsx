import { useEffect, useMemo, useState } from 'react';
import { Camera, Search, Ticket as TicketIcon, X } from 'lucide-react';
import { useApi, useNow } from '../lib/hooks.js';
import { plural } from '../lib/format.js';
import { useToast } from '../state.jsx';
import { FoodCard } from '../components/FoodCard.jsx';
import { FoodSheet } from '../components/FoodSheet.jsx';
import { Empty, Errata } from '../components/ui.jsx';

const PRICES = [
  { value: '', label: 'Any price' },
  { value: '0', label: 'Free' },
  { value: '3', label: 'Under RM3' },
  { value: '5', label: 'Under RM5' },
];

function useDebounced(value, ms) {
  const [v, setV] = useState(value);
  useEffect(() => {
    const id = setTimeout(() => setV(value), ms);
    return () => clearTimeout(id);
  }, [value, ms]);
  return v;
}

function CardSkeleton({ count = 6 }) {
  return (
    <ul className="cards" aria-hidden="true">
      {Array.from({ length: count }, (_, i) => (
        <li key={i} className="card-cell">
          <span className="card card-skeleton">
            <span className="card-media sk" />
            <span className="card-body">
              <i className="sk sk-l1" />
              <i className="sk sk-l2" />
            </span>
          </span>
        </li>
      ))}
    </ul>
  );
}

/**
 * The food board: the same for everyone, no login. Stall leftovers and free food from
 * events, cheapest first (sorted by Java), as photo cards. Tapping a card opens its sheet.
 */
export function Board({ query }) {
  const toast = useToast();
  const now = useNow();
  const [q, setQ] = useState('');
  const [max, setMax] = useState('');
  const [place, setPlace] = useState('');
  const [openId, setOpenId] = useState(query.get('food') || null);
  const search = useDebounced(q.trim(), 250);
  const params = useMemo(() => {
    const p = {};
    if (search) p.q = search;
    if (max) p.max = max;
    if (place) p.place = place;
    return p;
  }, [search, max, place]);
  const { data, error, loading, reload } = useApi('/api/items', params, { refreshMs: 30_000 });
  const { data: places } = useApi('/api/places', null, { refreshMs: 0 });
  const { data: mine, reload: reloadMine } = useApi('/api/mine', null, { refreshMs: 60_000 });

  const items = data?.items || [];
  const free = items.filter((i) => i.free);
  const onSale = items.filter((i) => !i.free);
  const filtered = Boolean(search || max || place);
  const waiting = (mine?.pickups || []).filter((r) => r.status === 'RESERVED');
  // keep the sheet's listing fresh after each reload; a listing that just left the board stays open
  const [shown, setShown] = useState(null);
  useEffect(() => {
    if (!openId) {
      setShown(null);
      return;
    }
    const fresh = items.find((i) => i.id === openId);
    if (fresh) setShown(fresh);
  }, [openId, items]);

  return (
    <div className="board">
      <header className="large-title">
        <h1>Food on campus</h1>
        <p className="large-title-lede">
          Cafeteria leftovers at a discount, and free food from events. Reserve it here, then collect it with your pickup
          code. No account needed.
        </p>
      </header>

      {waiting.length > 0 && (
        <a className="banner banner-tint" href="#/mine">
          <TicketIcon size={20} aria-hidden="true" />
          <span>
            <strong>{waiting.length === 1 ? '1 pickup waiting' : `${waiting.length} pickups waiting`}</strong>
            <span className="banner-sub">
              {waiting
                .slice(0, 2)
                .map((r) => `${r.code} · ${r.itemName}`)
                .join('   ')}
            </span>
          </span>
          <span className="banner-go" aria-hidden="true">
            ›
          </span>
        </a>
      )}

      <div className="filters" role="search">
        <div className="search">
          <Search size={17} aria-hidden="true" className="search-icon" />
          <label className="sr-only" htmlFor="board-search">
            Search food, who shared it or the place
          </label>
          <input
            id="board-search"
            type="search"
            placeholder="Nasi, pizza, KK12…"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            autoComplete="off"
            enterKeyHint="search"
          />
          {q && (
            <button type="button" className="search-clear" onClick={() => setQ('')} aria-label="Clear search">
              <X size={14} aria-hidden="true" />
            </button>
          )}
        </div>
        <div className="chip-rail">
          <div className="chips" role="group" aria-label="Price">
            {PRICES.map((c) => (
              <button key={c.label} type="button" className="chip" aria-pressed={max === c.value} onClick={() => setMax(c.value)}>
                {c.label}
              </button>
            ))}
          </div>
          <div className="chips" role="group" aria-label="Place">
            <button type="button" className="chip" aria-pressed={place === ''} onClick={() => setPlace('')}>
              Anywhere
            </button>
            {(places?.places || []).map((p) => (
              <button key={p} type="button" className="chip" aria-pressed={place === p} onClick={() => setPlace(place === p ? '' : p)}>
                {p}
              </button>
            ))}
          </div>
        </div>
      </div>

      {error && <Errata error={error} />}
      {loading && !data ? (
        <CardSkeleton />
      ) : items.length === 0 && !error ? (
        <Empty
          title={filtered ? 'Nothing matches that' : 'Nothing on the board right now'}
          action={
            <a className="btn btn-secondary" href="#/share">
              <Camera size={17} aria-hidden="true" />
              Share food
            </a>
          }
        >
          {filtered
            ? 'Try another word, price or place. Search looks at the food, who shared it and where it is.'
            : 'Stalls share their leftovers through the day, most of them after 4 pm. Got leftovers from an event? Share them.'}
        </Empty>
      ) : (
        <>
          <p className="board-count" aria-live="polite">
            {plural(items.length, 'listing')}
            {search ? ` matching “${search}”` : ''}
            {place ? ` at ${place}` : ''} · cheapest first
          </p>
          {free.length > 0 && (
            <section className="shelf" aria-labelledby="free-title">
              <h2 id="free-title" className="shelf-title">
                Free <span className="shelf-count">{free.length}</span>
              </h2>
              <ul className="cards">
                {free.map((item, i) => (
                  <FoodCard key={item.id} item={item} now={now} onOpen={(it) => setOpenId(it.id)} eager={i < 3} />
                ))}
              </ul>
            </section>
          )}
          {onSale.length > 0 && (
            <section className="shelf" aria-labelledby="sale-title">
              <h2 id="sale-title" className="shelf-title">
                From the stalls, discounted <span className="shelf-count">{onSale.length}</span>
              </h2>
              <ul className="cards">
                {onSale.map((item, i) => (
                  <FoodCard key={item.id} item={item} now={now} onOpen={(it) => setOpenId(it.id)} eager={free.length === 0 && i < 3} />
                ))}
              </ul>
            </section>
          )}
        </>
      )}

      <a className="share-cta" href="#/share">
        <span className="share-cta-icon" aria-hidden="true">
          <Camera size={22} />
        </span>
        <span>
          <strong>Got food left over?</strong>
          <span className="share-cta-sub">From an event, a club meeting or your stall. Take a photo and share it, even for free.</span>
        </span>
        <span className="banner-go" aria-hidden="true">
          ›
        </span>
      </a>

      <FoodSheet
        item={shown}
        now={now}
        me={mine?.student}
        onClose={() => setOpenId(null)}
        onReserved={(res) => {
          toast(`Reserved. Your pickup code is ${res.reservation.code}.`);
          reload();
          reloadMine();
        }}
      />
    </div>
  );
}
