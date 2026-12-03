import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useDragControls } from 'motion/react';
import { X } from 'lucide-react';
import { useReducedMotion } from '../lib/hooks.js';

const WIDE = '(min-width: 760px)';

function useWide() {
  const [wide, setWide] = useState(() => window.matchMedia?.(WIDE).matches ?? false);
  useEffect(() => {
    const mq = window.matchMedia?.(WIDE);
    if (!mq) return undefined;
    const on = () => setWide(mq.matches);
    mq.addEventListener('change', on);
    return () => mq.removeEventListener('change', on);
  }, []);
  return wide;
}

/** Apple's momentum projection: where a flick would come to rest (decelerationRate 0.998). */
const project = (velocity, rate = 0.998) => ((velocity / 1000) * rate) / (1 - rate);

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

/**
 * A modal sheet. On a phone it rises from the bottom and can be dragged down to close: it follows
 * the finger 1:1 from the grabber (or anything marked data-sheet-drag), and on release the flick's
 * velocity is projected forward to decide whether it closes or springs back. On a wide screen it is
 * a centred card. Escape, the close button and tapping the dimmed page all close it.
 */
export function Sheet({ open, onClose, labelledBy, children, className = '' }) {
  return (
    <AnimatePresence>
      {open && (
        <SheetPanel key="sheet" onClose={onClose} labelledBy={labelledBy} className={className}>
          {children}
        </SheetPanel>
      )}
    </AnimatePresence>
  );
}

function SheetPanel({ onClose, labelledBy, children, className }) {
  const wide = useWide();
  const reduced = useReducedMotion();
  const drag = useDragControls();
  const panel = useRef(null);
  const closeRef = useRef(onClose);
  closeRef.current = onClose;

  // focus moves into the sheet, stays there, and goes back where it was afterwards
  useEffect(() => {
    const before = document.activeElement;
    const html = document.documentElement;
    const overflow = html.style.overflow;
    html.style.overflow = 'hidden';
    panel.current?.focus({ preventScroll: true });
    function onKey(e) {
      if (e.key === 'Escape') {
        e.stopPropagation();
        closeRef.current();
      } else if (e.key === 'Tab' && panel.current) {
        const list = [...panel.current.querySelectorAll(FOCUSABLE)].filter((el) => el.offsetParent !== null);
        if (list.length === 0) return;
        const first = list[0];
        const last = list[list.length - 1];
        if (e.shiftKey && (document.activeElement === first || document.activeElement === panel.current)) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    }
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('keydown', onKey);
      html.style.overflow = overflow;
      if (before && typeof before.focus === 'function') before.focus({ preventScroll: true });
    };
  }, []);

  const motionProps = reduced
    ? { initial: { opacity: 0 }, animate: { opacity: 1 }, exit: { opacity: 0 }, transition: { duration: 0.2 } }
    : wide
      ? {
          initial: { opacity: 0, scale: 0.96, y: 12 },
          animate: { opacity: 1, scale: 1, y: 0 },
          exit: { opacity: 0, scale: 0.97, y: 8 },
          transition: { type: 'spring', bounce: 0, duration: 0.34 },
        }
      : {
          initial: { y: '100%' },
          animate: { y: 0 },
          exit: { y: '100%' },
          transition: { type: 'spring', bounce: 0, duration: 0.42 },
        };

  const dragProps =
    wide || reduced
      ? {}
      : {
          drag: 'y',
          dragControls: drag,
          dragListener: false,
          dragConstraints: { top: 0, bottom: 0 },
          dragElastic: { top: 0.04, bottom: 1 },
          dragTransition: { bounceStiffness: 500, bounceDamping: 40 },
          onDragEnd: (e, info) => {
            const height = panel.current?.offsetHeight || 600;
            const rest = info.offset.y + project(info.velocity.y);
            if (rest > height * 0.45 || info.velocity.y > 900) closeRef.current();
          },
          onPointerDown: (e) => {
            if (e.target.closest('[data-sheet-drag]') && !e.target.closest('button, a, input, textarea, select')) drag.start(e);
          },
        };

  return (
    <div className="sheet-root">
      <motion.div
        className="sheet-scrim"
        aria-hidden="true"
        onClick={onClose}
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        exit={{ opacity: 0 }}
        transition={{ duration: 0.25 }}
      />
      <motion.div
        ref={panel}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelledBy}
        tabIndex={-1}
        className={`sheet ${className}`}
        {...motionProps}
        {...dragProps}
      >
        {!wide && (
          <div className="sheet-grabber-zone" data-sheet-drag aria-hidden="true">
            <span className="sheet-grabber" />
          </div>
        )}
        <button type="button" className="sheet-close" onClick={onClose} aria-label="Close">
          <X size={18} aria-hidden="true" />
        </button>
        <div className="sheet-scroll">{children}</div>
      </motion.div>
    </div>
  );
}
