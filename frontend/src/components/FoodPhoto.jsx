import { useState } from 'react';
import { Package, Soup } from 'lucide-react';
import { photoUrl } from '../api/client.js';

/**
 * A listing's photo. Food shared without a photo (or whose photo fails to load)
 * gets a soft placeholder with the food-type icon instead of a broken image.
 */
export function FoodPhoto({ item, className = '', sizes = '(min-width: 1040px) 360px, (min-width: 640px) 45vw, 100vw', eager = false }) {
  const [broken, setBroken] = useState(false);
  const src = photoUrl(item.photo);
  if (!src || broken) {
    const Icon = item.type === 'PACKAGED' ? Package : Soup;
    return (
      <span className={`photo photo-none ${item.type === 'PACKAGED' ? 'line-packaged' : 'line-cooked'} ${className}`} aria-hidden="true">
        <Icon size={34} strokeWidth={1.6} />
      </span>
    );
  }
  return (
    <img
      className={`photo ${className}`}
      src={src}
      alt=""
      sizes={sizes}
      loading={eager ? 'eager' : 'lazy'}
      decoding="async"
      draggable="false"
      onError={() => setBroken(true)}
    />
  );
}
