import { Clock, MapPin } from 'lucide-react';
import { dayLabel, duration, money, toMs } from '../lib/format.js';
import { FoodPhoto } from './FoodPhoto.jsx';

/** "closes in 45 min" / "best before tomorrow": how long the food stays on the board. */
export function closesText(item, now) {
  if (!item.available) {
    if (item.status === 'SOLD OUT') return 'All taken';
    if (item.status === 'REMOVED') return 'Taken off the board';
    return 'Closed';
  }
  if (item.type === 'PACKAGED') return `Best before ${dayLabel(item.expiresAt, now)}`;
  return `Closes in ${duration((toMs(item.expiresAt) - now) / 60000)}`;
}

/** The price as people read it: "Free", or the price now with the normal price struck through. */
export function PriceTag({ item, size = 'm' }) {
  if (item.free) {
    return <span className={`price price-${size} is-free`}>Free</span>;
  }
  return (
    <span className={`price price-${size}`}>
      <span className="price-now">{money(item.price)}</span>
      {item.discount > 0 && (
        <span className="price-was">
          <s aria-label={`normally ${money(item.originalPrice)}`}>{money(item.originalPrice)}</s>
        </span>
      )}
    </span>
  );
}

/**
 * One listing on the board: a photo card. The whole card is one button that opens the
 * listing's sheet (details and Reserve). Without onOpen it is a plain picture (the Share preview).
 */
export function FoodCard({ item, now, onOpen, eager }) {
  const closingSoon = item.available && item.type === 'COOKED' && toMs(item.expiresAt) - now < 60 * 60_000;
  const Tag = onOpen ? 'button' : 'div';
  return (
    <li className="card-cell">
      <Tag {...(onOpen ? { type: 'button', onClick: () => onOpen(item) } : {})} className={`card${onOpen ? '' : ' is-static'}`}>
        <span className="card-media">
          <FoodPhoto item={item} eager={eager} />
          <span className="card-badges">
            {item.free ? (
              <span className="badge badge-free">Free</span>
            ) : (
              item.discount > 0 && <span className="badge badge-off">−{item.discount}%</span>
            )}
            {item.mine && <span className="badge badge-mine">You shared this</span>}
          </span>
        </span>
        <span className="card-body">
          <span className="card-title-row">
            <span className="card-title">{item.name}</span>
            <PriceTag item={item} />
          </span>
          <span className="card-by">{item.sharedBy}</span>
          <span className="card-meta">
            <span className="card-meta-item">
              <MapPin size={14} aria-hidden="true" />
              {item.place}
            </span>
            <span className={`card-meta-item${closingSoon ? ' is-soon' : ''}`}>
              <Clock size={14} aria-hidden="true" />
              {closesText(item, now)}
            </span>
          </span>
          <span className="card-left">{item.quantity === 1 ? '1 portion left' : `${item.quantity} portions left`}</span>
        </span>
      </Tag>
    </li>
  );
}
