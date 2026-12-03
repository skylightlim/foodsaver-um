import { useEffect, useId, useMemo, useRef, useState } from 'react';
import { Camera, ImagePlus, Package, Soup, Store, Users } from 'lucide-react';
import { api, getMode, uploadPhoto } from '../api/client.js';
import { shrinkPhoto } from '../lib/image.js';
import { useAction, useApi, useNow } from '../lib/hooks.js';
import { money, toIso } from '../lib/format.js';
import { atTime, previewItem } from '../lib/preview.js';
import { go } from '../lib/router.js';
import { useSession, useToast } from '../state.jsx';
import { FoodCard } from '../components/FoodCard.jsx';
import { Button, Errata, Segmented, Stepper } from '../components/ui.jsx';

const HOURS = [1, 2, 3, 4, 6];

/** A titled group of rows, like an iOS settings section. */
function Group({ title, footer, children }) {
  return (
    <section className="form-group">
      {title && <h2 className="form-group-title">{title}</h2>}
      <div className="group">{children}</div>
      {footer && <p className="form-group-footer">{footer}</p>}
    </section>
  );
}

/**
 * Share food: anyone can put food on the board, no login. A stall with leftovers, or a student
 * or club with food left over from an event, takes a photo, says where to collect it, and shares
 * it for a price or for free. Java (FoodBoard.share) checks every field; this page only collects them.
 */
export function Share({ query }) {
  const { profile, setProfile } = useSession();
  const toast = useToast();
  const now = useNow(60_000);
  const ids = useId();
  const fileInput = useRef(null);
  const { data: places } = useApi('/api/places', null, { refreshMs: 0 });

  const [as, setAs] = useState(query.get('stall') || profile.stall ? 'STALL' : 'PERSON');
  const [stall, setStall] = useState(query.get('stall') || profile.stall || '');
  const [sharedBy, setSharedBy] = useState(profile.sharedBy || '');
  const [college, setCollege] = useState(profile.college || '');
  const [spot, setSpot] = useState(profile.spot || '');
  const [name, setName] = useState('');
  const [type, setType] = useState('COOKED');
  const [pricing, setPricing] = useState(as === 'STALL' ? 'SELL' : 'FREE');
  const [price, setPrice] = useState('');
  const [quantity, setQuantity] = useState(5);
  const [hours, setHours] = useState(2);
  const [bestBefore, setBestBefore] = useState(() => toIso(Date.now() + 2 * 86_400_000).slice(0, 10));
  const [note, setNote] = useState('');
  const [photo, setPhoto] = useState(null); // { blob, url }
  const [photoError, setPhotoError] = useState(null);
  const [step, setStep] = useState(''); // '', 'photo', 'share'
  const action = useAction();
  const maxNote = places?.maxNote || 140;

  useEffect(() => () => photo && URL.revokeObjectURL(photo.url), [photo]);

  const stalls = places?.stalls || [];
  const chosenStall = stalls.find((s) => s.id === stall);
  const place = as === 'STALL' ? chosenStall?.location || '' : [college === 'OTHER' ? '' : college, spot.trim()].filter(Boolean).join(' ');
  const who = as === 'STALL' ? chosenStall?.stallName || '' : sharedBy.trim();
  const free = pricing === 'FREE';

  async function choosePhoto(e) {
    const file = e.target.files?.[0];
    e.target.value = ''; // choosing the same file again still fires
    if (!file) return;
    setPhotoError(null);
    try {
      const blob = await shrinkPhoto(file, getMode() === 'demo' ? { maxSide: 900, quality: 0.75 } : undefined);
      setPhoto({ blob, url: URL.createObjectURL(blob) });
    } catch (err) {
      setPhotoError({ exception: 'Photo', message: err.message });
    }
  }

  // what the card will look like on the board (price steps are a preview; Java makes the real ones)
  const preview = useMemo(() => {
    const p = free ? 0 : parseFloat(price);
    if (!free && !(p >= 0.5 && p <= 100)) return null;
    let it;
    if (type === 'COOKED') {
      it = previewItem({ type, name, price: p || 0, listedAt: now, hours });
    } else {
      const [y, m, d] = bestBefore.split('-').map(Number);
      if (!y || !m || !d) return null;
      it = previewItem({ type, name, price: p || 0, listedAt: now, bestBefore: new Date(y, m - 1, d).getTime() });
    }
    it = atTime(it, now);
    return {
      ...it,
      name: name.trim() || 'Your food',
      free,
      price: free ? 0 : it.price,
      discount: free ? 0 : it.discount,
      sharedBy: who || (as === 'STALL' ? 'Your stall' : 'Your name or club'),
      place: place || 'Where to collect',
      photo: photo?.url || null,
      quantity,
      quantityListed: quantity,
      mine: false,
      status: 'AVAILABLE',
    };
  }, [free, price, type, name, now, hours, bestBefore, who, place, photo, quantity, as]);

  async function submit(e) {
    e.preventDefault();
    const res = await action.run(async () => {
      let photoPath = '';
      if (photo) {
        setStep('photo');
        photoPath = await uploadPhoto(photo.blob);
      }
      setStep('share');
      const params = { type, name, quantity, photo: photoPath, note };
      if (free) params.free = '1';
      else params.price = price;
      if (type === 'COOKED') params.hours = hours;
      else params.bestBefore = bestBefore;
      if (as === 'STALL') params.stall = stall;
      else Object.assign(params, { sharedBy, place });
      return api('POST', '/api/share', params);
    });
    setStep('');
    if (res) {
      setProfile(as === 'STALL' ? { stall } : { stall: '', sharedBy: sharedBy.trim(), college, spot: spot.trim() });
      toast(`${res.item.name} is on the board${res.item.free ? ', free' : ` at ${money(res.item.price)}`}.`);
      go('/mine');
    }
  }

  return (
    <div className="share">
      <header className="large-title">
        <h1>Share food</h1>
        <p className="large-title-lede">
          Food left over from an event, a meeting or your stall? Put it on the board for everyone, free or at a small price.
          People reserve it and come to you with a pickup code.
        </p>
      </header>

      <form className="share-layout" onSubmit={submit} noValidate>
        <div className="share-form">
          <section className="form-group">
            <input ref={fileInput} type="file" accept="image/*" className="sr-only" id={`${ids}-file`} onChange={choosePhoto} tabIndex={-1} />
            {photo ? (
              <div className="photo-pick has-photo">
                <img src={photo.url} alt="Your photo of the food" />
                <div className="photo-pick-actions">
                  <Button variant="secondary" size="s" onClick={() => fileInput.current?.click()}>
                    Change photo
                  </Button>
                  <Button variant="quiet" size="s" onClick={() => setPhoto(null)}>
                    Remove
                  </Button>
                </div>
              </div>
            ) : (
              <button type="button" className="photo-pick" onClick={() => fileInput.current?.click()}>
                <span className="photo-pick-icon" aria-hidden="true">
                  <Camera size={26} />
                </span>
                <span className="photo-pick-text">
                  <strong>Add a photo</strong>
                  <span>Take one now or pick one from your gallery. People reserve food they can see.</span>
                </span>
                <ImagePlus size={20} aria-hidden="true" className="photo-pick-plus" />
              </button>
            )}
            <Errata error={photoError} onClose={() => setPhotoError(null)} />
          </section>

          <Group title="What is it?">
            <div className="group-row group-field">
              <label htmlFor={`${ids}-name`}>Food</label>
              <input
                id={`${ids}-name`}
                className="input-bare"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g. Nasi lemak, pizza slices"
                maxLength={places?.maxName || 60}
                autoComplete="off"
              />
            </div>
            <div className="group-row">
              <span className="group-label">Kind</span>
              <Segmented
                label="Kind of food"
                name="share-type"
                value={type}
                onChange={setType}
                options={[
                  { value: 'COOKED', label: 'Cooked', icon: <Soup size={15} aria-hidden="true" /> },
                  { value: 'PACKAGED', label: 'Packaged', icon: <Package size={15} aria-hidden="true" /> },
                ]}
              />
            </div>
            <div className="group-row">
              <span className="group-label" id={`${ids}-qty`}>
                Portions
              </span>
              <Stepper id={`${ids}-q`} value={quantity} min={1} max={500} onChange={setQuantity} label="portions" />
            </div>
          </Group>

          <Group
            title="Price"
            footer={
              free
                ? 'Free food goes to the top of the board. People still reserve it, so you know who is coming.'
                : 'The normal price per portion. FoodSaver drops it step by step as closing time gets closer, so it sells.'
            }
          >
            <div className="group-row">
              <Segmented
                label="Price"
                name="share-price"
                value={pricing}
                onChange={setPricing}
                options={[
                  { value: 'FREE', label: 'Free' },
                  { value: 'SELL', label: 'Sell it' },
                ]}
              />
            </div>
            {!free && (
              <div className="group-row group-field">
                <label htmlFor={`${ids}-price`}>Normal price</label>
                <span className="money-input">
                  <span aria-hidden="true">RM</span>
                  <input
                    id={`${ids}-price`}
                    className="input-bare"
                    inputMode="decimal"
                    value={price}
                    onChange={(e) => setPrice(e.target.value.replace(/[^\d.]/g, ''))}
                    placeholder="8.00"
                  />
                </span>
              </div>
            )}
          </Group>

          <Group title="Pickup">
            {type === 'COOKED' ? (
              <div className="group-row group-stack">
                <span className="group-label">Closes in</span>
                <div className="chips" role="group" aria-label="Pickup closes in">
                  {HOURS.map((h) => (
                    <button key={h} type="button" className="chip" aria-pressed={hours === h} onClick={() => setHours(h)}>
                      {h} h
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              <div className="group-row group-field">
                <label htmlFor={`${ids}-bb`}>Best before</label>
                <input id={`${ids}-bb`} type="date" className="input-bare" min={toIso(now).slice(0, 10)} value={bestBefore} onChange={(e) => setBestBefore(e.target.value)} />
              </div>
            )}
          </Group>

          <Group title="Who is sharing?">
            <div className="group-row">
              <Segmented
                label="Who is sharing"
                name="share-as"
                value={as}
                onChange={(v) => {
                  setAs(v);
                  setPricing(v === 'STALL' ? 'SELL' : 'FREE');
                }}
                options={[
                  { value: 'PERSON', label: 'Student or club', icon: <Users size={15} aria-hidden="true" /> },
                  { value: 'STALL', label: 'Cafeteria stall', icon: <Store size={15} aria-hidden="true" /> },
                ]}
              />
            </div>
            {as === 'STALL' ? (
              <div className="group-row group-stack">
                <span className="group-label" id={`${ids}-stall`}>
                  Stall
                </span>
                <div className="pick-list" role="radiogroup" aria-labelledby={`${ids}-stall`}>
                  {stalls.map((s) => (
                    <label key={s.id} className={`pick${stall === s.id ? ' is-picked' : ''}`}>
                      <input type="radio" name="share-stall" value={s.id} checked={stall === s.id} onChange={() => setStall(s.id)} />
                      <span className="pick-name">{s.stallName}</span>
                      <span className="pick-sub">{s.location}</span>
                    </label>
                  ))}
                </div>
              </div>
            ) : (
              <>
                <div className="group-row group-field">
                  <label htmlFor={`${ids}-by`}>Name or club</label>
                  <input
                    id={`${ids}-by`}
                    className="input-bare"
                    value={sharedBy}
                    onChange={(e) => setSharedBy(e.target.value)}
                    placeholder="e.g. Hafiz, KK11 Welcome Night"
                    maxLength={60}
                    autoComplete="off"
                  />
                </div>
                <div className="group-row group-stack">
                  <span className="group-label">Where to collect</span>
                  <div className="chips" role="group" aria-label="College">
                    {(places?.places || []).map((p) => (
                      <button key={p} type="button" className="chip" aria-pressed={college === p} onClick={() => setCollege(p)}>
                        {p}
                      </button>
                    ))}
                    <button type="button" className="chip" aria-pressed={college === 'OTHER'} onClick={() => setCollege('OTHER')}>
                      Somewhere else
                    </button>
                  </div>
                </div>
                <div className="group-row group-field">
                  <label htmlFor={`${ids}-spot`}>{college === 'OTHER' ? 'Place' : 'Spot'}</label>
                  <input
                    id={`${ids}-spot`}
                    className="input-bare"
                    value={spot}
                    onChange={(e) => setSpot(e.target.value)}
                    placeholder={college === 'OTHER' ? 'e.g. FSKTM Lobby' : 'e.g. Main Hall, Lobby (optional)'}
                    maxLength={40}
                    autoComplete="off"
                  />
                </div>
              </>
            )}
          </Group>

          <Group title="Note" footer={`${note.length} of ${maxNote} characters. Optional.`}>
            <div className="group-row group-field">
              <label htmlFor={`${ids}-note`} className="sr-only">
                Note for the people collecting
              </label>
              <textarea
                id={`${ids}-note`}
                className="input-bare input-area"
                rows={2}
                value={note}
                onChange={(e) => setNote(e.target.value)}
                maxLength={maxNote}
                placeholder="e.g. Please bring your own container."
              />
            </div>
          </Group>
        </div>

        <aside className="share-side" aria-label="Preview and share">
          <p className="share-side-title">On the board it looks like this</p>
          {preview ? (
            <ul className="cards cards-one" aria-hidden="true">
              <FoodCard item={preview} now={now} />
            </ul>
          ) : (
            <p className="share-side-empty">Give it a price from RM0.50 to RM100 to see the preview.</p>
          )}
          <Errata error={action.error} onClose={() => action.setError(null)} />
          <Button type="submit" variant="primary" size="l" className="btn-block" busy={action.busy}>
            {step === 'photo' ? 'Sending photo…' : step === 'share' ? 'Sharing…' : 'Share food'}
          </Button>
          <p className="share-side-hint">Only this phone or browser can change it later, in Mine.</p>
        </aside>
      </form>
    </div>
  );
}
