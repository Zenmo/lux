/* ============================================================================
   design-lab-choosing — THE FAST TOOLTIP  (window.LAB.tip)

   An icon without a word is only honest if the word is one moment away. That
   moment is what this file controls, and it is the thing this whole round is
   really betting on — so it is shared, measured and tunable, never re-invented
   inside a mechanism.

   Rules it implements, all of them deliberate:
     - ONE node, reused. No layout shift: it is position:fixed and never in flow.
     - HOVER shows it after a delay (300 ms by default; the D tool cycles it).
     - FOCUS shows it immediately, with no delay at all. A keyboard user cannot
       "hover for a moment", so a delay there would simply hide the word.
     - Once one tip has been shown, the next icon within 400 ms shows instantly
       (the "warm" window) — the way a real toolbar behaves once you are in it.
     - It clamps itself inside the viewport, flipping above when there is no
       room below.
     - Escape hides it. Any pointerdown hides it.
     - prefers-reduced-motion: no fade at all.

   Never use the native `title` attribute on an icon control in this lab: its
   delay is roughly a second and cannot be changed, which is exactly the thing
   being beaten. The one exception is the C (compare tooltips) strip, whose
   whole purpose is to let a reader feel that difference.

   API
     LAB.tip.attach(el, text)   wire an element (idempotent; re-attach re-labels)
     LAB.tip.detach(el)         unwire it
     LAB.tip.setDelay(ms)       change the hover delay
     LAB.tip.getDelay()         read it back
     LAB.tip.hide()             hide right now
   ============================================================================ */
(function () {
  'use strict';

  const WARM_MS = 400;          // how long "we are already in the toolbar" lasts
  let delay = 300;
  let node = null;
  let timer = 0;
  let warmUntil = 0;
  let current = null;
  const texts = new WeakMap();

  function ensure() {
    if (node) return node;
    node = document.createElement('div');
    node.className = 'lab-tip';
    node.setAttribute('role', 'tooltip');
    node.id = 'lab-tip';
    node.hidden = true;
    document.body.appendChild(node);
    return node;
  }

  function reduced() {
    return window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  }

  function place(el) {
    const n = ensure();
    const r = el.getBoundingClientRect();
    const t = n.getBoundingClientRect();
    const gap = 8;
    let top = r.bottom + gap;
    let flipped = false;
    if (top + t.height > window.innerHeight - 4) {
      top = r.top - gap - t.height;
      flipped = true;
    }
    if (top < 4) { top = r.bottom + gap; flipped = false; }
    let left = r.left + r.width / 2 - t.width / 2;
    const margin = 6;
    if (left < margin) left = margin;
    if (left + t.width > window.innerWidth - margin) left = window.innerWidth - margin - t.width;
    n.style.top = Math.round(top) + 'px';
    n.style.left = Math.round(left) + 'px';
    n.dataset.flipped = flipped ? 'yes' : 'no';
  }

  function show(el) {
    const text = texts.get(el);
    if (!text) return;
    const n = ensure();
    n.textContent = text;
    n.hidden = false;
    n.dataset.on = 'yes';
    n.dataset.motion = reduced() ? 'none' : 'fade';
    current = el;
    place(el);
  }

  function hide() {
    clearTimeout(timer);
    timer = 0;
    if (node && !node.hidden) {
      node.hidden = true;
      node.dataset.on = 'no';
      warmUntil = Date.now() + WARM_MS;
    }
    current = null;
  }

  function arm(el, instant) {
    clearTimeout(timer);
    const warm = Date.now() < warmUntil;
    const wait = instant || warm ? 0 : delay;
    if (wait === 0) { show(el); return; }
    timer = setTimeout(function () { show(el); }, wait);
  }

  const onEnter = function (e) { arm(e.currentTarget, false); };
  const onLeave = function () { hide(); };
  const onFocus = function (e) { arm(e.currentTarget, true); };   // no delay, ever
  const onBlur = function () { hide(); };

  function attach(el, text) {
    if (!el) return;
    const first = !texts.has(el);
    texts.set(el, text);
    if (!first) return;
    el.addEventListener('mouseenter', onEnter);
    el.addEventListener('mouseleave', onLeave);
    el.addEventListener('focus', onFocus);
    el.addEventListener('blur', onBlur);
  }

  function detach(el) {
    if (!el || !texts.has(el)) return;
    texts.delete(el);
    el.removeEventListener('mouseenter', onEnter);
    el.removeEventListener('mouseleave', onLeave);
    el.removeEventListener('focus', onFocus);
    el.removeEventListener('blur', onBlur);
    if (current === el) hide();
  }

  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') hide(); }, true);
  document.addEventListener('pointerdown', function () { hide(); }, true);
  window.addEventListener('scroll', function () { if (current) place(current); }, true);
  window.addEventListener('resize', function () { hide(); });

  window.LAB = window.LAB || {};
  window.LAB.tip = {
    attach: attach,
    detach: detach,
    hide: hide,
    setDelay: function (ms) { delay = Math.max(0, Number(ms) || 0); },
    getDelay: function () { return delay; },
    warmMs: WARM_MS,
  };
})();
