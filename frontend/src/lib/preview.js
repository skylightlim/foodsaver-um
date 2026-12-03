import { toIso, toMs } from './format.js';

// PREVIEW ONLY. Builds an example listing in the same shape Java sends, so the
// About page and the "Add food" form can draw a price line before anything is saved.
// The real schedule for a saved listing always comes from Java
// (CookedMeal / PackagedFood.getStepPercents and getStepStarts).

const MIN = 60_000;
const DAY = 24 * 60 * MIN;

export function previewItem({ type, name = '', price, listedAt, hours = 3, bestBefore }) {
  const percents = type === 'COOKED' ? [20, 35, 50, 60] : [10, 20, 35, 50];
  let end;
  let starts;
  if (type === 'COOKED') {
    end = listedAt + Math.round(hours * 60) * MIN;
    starts = [listedAt, end - 239 * MIN, end - 119 * MIN, end - 59 * MIN];
  } else {
    const day = new Date(bestBefore);
    day.setHours(0, 0, 0, 0);
    const d = day.getTime();
    end = d + (23 * 60 + 59) * MIN;
    starts = [listedAt, d - 6 * DAY, d - 2 * DAY, d];
  }
  return {
    id: 'PREVIEW',
    type,
    name,
    originalPrice: price,
    customDiscount: -1,
    listedAt: toIso(listedAt),
    expiresAt: toIso(end),
    available: true,
    steps: percents.map((p, i) => ({ percent: p, startsAt: toIso(starts[i]), price: Math.round(price * (100 - p)) / 100 })),
  };
}

/** Fills in the "now" fields (current step, price, next step) for a preview item. */
export function atTime(item, now) {
  let cur = 0;
  item.steps.forEach((s, i) => {
    if (i > 0 && now >= toMs(s.startsAt)) cur = i;
  });
  let next = -1;
  for (let i = cur + 1; i < item.steps.length; i++) {
    if (toMs(item.steps[i].startsAt) < toMs(item.expiresAt) && toMs(item.steps[i].startsAt) > now) {
      next = i;
      break;
    }
  }
  return {
    ...item,
    ruleDiscount: item.steps[cur].percent,
    discount: item.steps[cur].percent,
    price: item.steps[cur].price,
    nextStep: next,
  };
}
