/* ============================================================================
   MECHANISM P — "Dial": a wheel you scrub, not a row you read.

   Every other mechanism in this lab is discrete: you aim at a thing, you press
   it, the result appears. This one is continuous. The nine chart icons ride on a
   horizontal drum; the icon standing in the centre bracket IS the selection, and
   the result panel underneath is rewritten the moment the centre crosses a
   detent — while your finger is still down. So you do not read nine words and
   pick one, you sweep past nine pictures and stop where the chart looks right.

   Three ways in, all driving the same wheel:
     - DRAG    press and pull sideways; it has weight, it overshoots the ends
               and springs back, and a flick throws it with friction
     - WHEEL   a mouse notch or a trackpad two-finger swipe scrubs it
     - KEYS    the drum is one focus stop with role="slider"; arrows step a
               detent, Home/End run to the ends, Escape stops a fling dead

   Four drums: the big one carries the nine charts, three small ones carry
   period, carrier and resolution. The mode is not a control here at all — it is
   read off the chart (LAB.reconcile does that) and shown as a passive badge, so
   the drum can run straight through the mode boundaries without a detour.

   WHY A DRUM AND NOT A ROW OF BUTTONS
   A row of buttons costs one control per option: nine charts, nine tab stops,
   nine hit targets, and — in the shipped panel — a second indented row because
   the old tool could not fit more than six. A drum costs one control per AXIS,
   whatever the number of options, so the second row disappears and the
   "controls standing open" count drops from twenty-two to four. What you pay
   for that is real and is named in `why` below.

   Scope: everything is drawn inside root; all CSS is in p-dial.css behind
   [data-mech="p"]. No listener on document or window, so nothing can leak into
   another card — pointer capture keeps the drag on the drum itself.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* --- the cylinder ------------------------------------------------------- */
  /* Items sit on the surface of a drum seen edge-on: angle th = (i - pos)*ANG,
     x = R sin th. R is DERIVED from the pitch rather than chosen, so that near
     the centre one detent is exactly `pitch` pixels of travel — the finger and
     the drum agree at the place the eye is looking, and only the far edge
     foreshortens.

     The cylinder is projected by hand into a 2D transform (an x-squash by
     cos th for the surface turning away, and a scale for it receding) rather
     than written as translate3d + rotateY under a `perspective`. It looks the
     same and it is hit-testable: in this browser, elementFromPoint inside a
     preserve-3d context returns the TRACK rather than the icon standing on it,
     measured here on the first build, which quietly cost every icon but the
     centred one its hover tooltip. */
  const ANG = 0.26;            // radians between two detents
  const MAX_TH = 1.05;         // past this an item is round the shoulder: hidden
  const PERSP = 560;           // the eye distance the recede is computed from
  const POP = 0.30;            // extra size the centred icon takes over its neighbours
  const FADE = 0.26;           // opacity lost per detent away from the centre
  const MIN_OP = 0.20;

  /* --- the physics -------------------------------------------------------- */
  /* Velocity is carried in DETENTS per millisecond, never pixels, so the wide
     chart drum and the narrow parameter drums feel identical under the hand
     even though they are drawn at different pitches. */
  const FRICTION = 0.9955;     // velocity retained per millisecond of coasting
  const STOP_V = 0.0008;       // slower than this and the coast is over
  const FLING_V = 0.0016;      // faster than this on release and it throws
  const EASE = 0.26;           // snap stiffness, per 60 Hz frame
  const RUBBER = 0.36;         // detents of overshoot allowed past the last item
  const TAP_PX = 5;            // a press that moves less than this is a tap
  const WHEEL_SETTLE = 110;    // ms of quiet before a scrubbed drum snaps

  function clamp(v, lo, hi) { return v < lo ? lo : v > hi ? hi : v; }

  /* ------------------------------------------------------------------------ */
  /* One drum. cfg = {key, name, items, pitch, iconSize, big}.
     onCommit(key, id) is called the instant the centre detent changes — during
     the drag, during the coast, during the keyboard glide. That live commit is
     the whole point of the mechanism, so it is deliberately NOT debounced. */
  function makeDrum(cfg, onCommit) {
    const items = cfg.items;
    const n = items.length;
    const pitch = cfg.pitch;
    const R = pitch / ANG;
    const tipped = [];

    const el = document.createElement('div');
    el.className = 'p__drum' + (cfg.big ? ' p__drum--big' : ' p__drum--sm');
    el.dataset.axis = cfg.key;
    el.tabIndex = 0;
    el.setAttribute('role', 'slider');
    el.setAttribute('aria-label', cfg.name);
    el.setAttribute('aria-orientation', 'horizontal');
    el.setAttribute('aria-valuemin', '1');
    el.setAttribute('aria-valuemax', String(n));
    el.innerHTML =
      '<div class="p__win">' +
      '<div class="p__detent" aria-hidden="true"></div>' +
      '<div class="p__track" aria-hidden="true"></div>' +
      '</div>' +
      '<div class="p__notches" aria-hidden="true"></div>';

    const win = el.querySelector('.p__win');
    const detent = el.querySelector('.p__detent');
    const track = el.querySelector('.p__track');
    const notches = el.querySelector('.p__notches');

    /* The icons are aria-hidden: to a screen reader this is one slider with a
       value, not nine spans. They keep their own tooltip anyway, because a
       mouse reader wants the word for the icon UNDER the pointer, not for the
       one that happens to be selected. */
    const nodes = items.map(function (it, i) {
      const s = document.createElement('span');
      s.className = 'p__item';
      s.dataset.ix = String(i);
      s.innerHTML = LAB.icon(it.icon, cfg.iconSize);
      LAB.tip.attach(s, it.label);
      tipped.push(s);
      track.appendChild(s);
      return s;
    });

    let pos = 0;                 // continuous index; the drum's only truth
    let vel = 0;                 // detents per ms
    let mode = 'idle';           // idle | drag | fling | settle
    let target = null;           // a glide destination, or null for "nearest"
    let committed = -1;
    let raf = 0;
    let last = 0;
    let wheelTimer = 0;

    let dragId = null;
    let startX = 0, startPos = 0, moved = 0, lastX = 0, lastT = 0;

    function nearest() { return clamp(Math.round(pos), 0, n - 1); }

    /* Which detent is under a screen x, by inverting x = R sin th. Doing it with
       arithmetic rather than by asking what element was clicked means the gaps
       between the icons work too — a jog wheel answers to the whole surface,
       not to nine little targets — and it does not depend on the browser
       hit-testing a squashed, half-transparent span correctly. */
    function ixAt(clientX) {
      const wr = win.getBoundingClientRect();
      const dx = clientX - (wr.left + wr.width / 2);
      const th = Math.asin(clamp(dx / R, -1, 1));
      return clamp(Math.round(pos + th / ANG), 0, n - 1);
    }
    function indexOf(id) {
      for (let i = 0; i < n; i++) if (items[i].id === id) return i;
      return -1;
    }

    /* Past the last detent the drum still moves, but only a third as far. That
       is the whole "you have reached the end" message — no disabled state, no
       greyed arrow, just resistance and a spring back. */
    function band(p) {
      if (p < 0) p = p * 0.35;
      else if (p > n - 1) p = (n - 1) + (p - (n - 1)) * 0.35;
      return clamp(p, -RUBBER, n - 1 + RUBBER);
    }

    function draw() {
      const near = nearest();
      for (let i = 0; i < n; i++) {
        const node = nodes[i];
        const d = i - pos;
        const th = d * ANG;
        if (Math.abs(th) > MAX_TH) {
          node.style.visibility = 'hidden';
          node.style.opacity = '0';
          continue;
        }
        const x = R * Math.sin(th);
        const fx = Math.cos(th);                                  // turning away from the eye
        const ds = 1 / (1 + (R * (1 - fx)) / PERSP);              // and receding from it
        const pop = 1 + POP * Math.max(0, 1 - Math.abs(d));
        node.style.visibility = 'visible';
        node.style.opacity = Math.max(MIN_OP, 1 - FADE * Math.abs(d)).toFixed(3);
        node.style.transform =
          'translate(-50%, -50%) translateX(' + x.toFixed(2) + 'px)' +
          ' scale(' + (pop * ds).toFixed(4) + ') scaleX(' + fx.toFixed(4) + ')';
        node.classList.toggle('is-on', i === near);
      }
      /* The knurl underneath scrolls with the drum. It is the only thing on the
         card that shows movement BETWEEN two detents, which is what makes a
         half-turn feel like a half-turn instead of nothing happening. */
      notches.style.backgroundPosition = (-pos * pitch).toFixed(1) + 'px 0';
    }

    function tick() {
      detent.classList.remove('is-tick');
      void detent.offsetWidth;          // forces the animation to restart
      detent.classList.add('is-tick');
    }

    function commit() {
      const ix = nearest();
      if (ix === committed) return;
      committed = ix;
      el.setAttribute('aria-valuenow', String(ix + 1));
      el.setAttribute('aria-valuetext', items[ix].label);
      LAB.tip.attach(el, cfg.name + ': ' + items[ix].label);   // attach re-labels
      tick();
      onCommit(cfg.key, items[ix].id);
    }

    function stopRaf() {
      if (raf) { cancelAnimationFrame(raf); raf = 0; }
      last = 0;
    }
    function schedule() {
      if (raf) return;
      last = 0;
      raf = requestAnimationFrame(step);
    }

    function step(now) {
      raf = 0;
      if (!last) last = now;
      const dt = Math.min(48, now - last);
      last = now;

      if (mode === 'fling') {
        pos += vel * dt;
        vel *= Math.pow(FRICTION, dt);
        if (pos <= 0 || pos >= n - 1) { pos = clamp(pos, 0, n - 1); vel = 0; }
        if (Math.abs(vel) < STOP_V) mode = 'settle';
      } else if (mode === 'settle') {
        const t = target === null ? nearest() : target;
        const k = 1 - Math.pow(1 - EASE, dt / 16.67);
        pos += (t - pos) * k;
        if (Math.abs(t - pos) < 0.002) { pos = t; target = null; mode = 'idle'; }
      }

      draw();
      commit();
      if (mode === 'fling' || mode === 'settle') raf = requestAnimationFrame(step);
    }

    function glideTo(ix) {
      clearTimeout(wheelTimer);
      target = clamp(ix, 0, n - 1);
      vel = 0;
      mode = 'settle';
      schedule();
    }

    /* --- pointer ---------------------------------------------------------- */
    /* setPointerCapture keeps move and up on THIS element, so the mechanism
       never puts a listener on document — which is what makes destroy() cheap
       and stops a half-finished drag from following you to another card. */
    function onDown(e) {
      if (e.button !== undefined && e.button !== 0) return;
      stopRaf();
      clearTimeout(wheelTimer);          // a hand on the drum outranks a pending snap
      try { el.setPointerCapture(e.pointerId); } catch (err) { /* pen/touch quirks */ }
      el.focus({ preventScroll: true });
      dragId = e.pointerId;
      startX = e.clientX; lastX = e.clientX; lastT = e.timeStamp || performance.now();
      startPos = pos; moved = 0; vel = 0; target = null; mode = 'drag';
      el.classList.add('is-held');
      e.preventDefault();
    }

    function onMove(e) {
      if (dragId === null || e.pointerId !== dragId) return;
      const dx = e.clientX - startX;
      if (Math.abs(dx) > moved) moved = Math.abs(dx);
      pos = band(startPos - dx / pitch);
      const t = e.timeStamp || performance.now();
      const dt = t - lastT;
      if (dt > 0) {
        /* smoothed, or one jittery last sample decides the whole throw */
        vel = vel * 0.6 + (-((e.clientX - lastX) / pitch) / dt) * 0.4;
        lastX = e.clientX;
        lastT = t;
      }
      draw();
      commit();
      e.preventDefault();
    }

    function onUp(e) {
      if (dragId === null || (e.pointerId !== undefined && e.pointerId !== dragId)) return;
      try { el.releasePointerCapture(dragId); } catch (err) { /* already gone */ }
      dragId = null;
      el.classList.remove('is-held');
      if (moved < TAP_PX) {
        glideTo(ixAt(startX));                 // a tap beside the centre: glide there
      } else {
        mode = Math.abs(vel) > FLING_V ? 'fling' : 'settle';
        schedule();
      }
    }

    function onCancel() {
      if (dragId === null) return;
      dragId = null;
      el.classList.remove('is-held');
      mode = 'settle';
      schedule();
    }

    /* --- wheel ------------------------------------------------------------ */
    function onWheel(e) {
      if (dragId !== null) return;              // a hand on the drum wins over a stray wheel
      const raw = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
      if (!raw) return;
      e.preventDefault();                       // the page must not scroll under the hand
      const px = e.deltaMode === 1 ? raw * 16 : e.deltaMode === 2 ? raw * 240 : raw;
      stopRaf();
      target = null;
      vel = 0;
      mode = 'idle';
      pos = clamp(pos + px / (pitch * 1.4), 0, n - 1);
      draw();
      commit();
      clearTimeout(wheelTimer);
      wheelTimer = setTimeout(function () {
        if (mode !== 'idle') return;     // a drag or a key took over in the meantime
        mode = 'settle';
        schedule();
      }, WHEEL_SETTLE);
    }

    /* --- keyboard --------------------------------------------------------- */
    /* Steps count from where the drum is GOING, not from where it currently
       stands: a glide takes about a third of a second, and counting from the
       live position makes a second arrow inside that window land on the detent
       the first one already claimed — measured here, two presses moved one
       notch. Held arrow keys have to accumulate. */
    function base() { return target === null ? nearest() : target; }

    function onKey(e) {
      let d = 0;
      if (e.key === 'ArrowRight' || e.key === 'ArrowDown') d = 1;
      else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') d = -1;
      else if (e.key === 'Home') { glideTo(0); e.preventDefault(); return; }
      else if (e.key === 'End') { glideTo(n - 1); e.preventDefault(); return; }
      else if (e.key === 'PageDown') { glideTo(base() + 3); e.preventDefault(); return; }
      else if (e.key === 'PageUp') { glideTo(base() - 3); e.preventDefault(); return; }
      else if (e.key === 'Escape') { vel = 0; target = null; mode = 'settle'; schedule(); return; }
      else if (e.key === 'Enter' || e.key === ' ') { onCommit(cfg.key, items[nearest()].id); e.preventDefault(); return; }
      else return;
      glideTo(base() + d);
      e.preventDefault();
    }

    el.addEventListener('pointerdown', onDown);
    el.addEventListener('pointermove', onMove);
    el.addEventListener('pointerup', onUp);
    el.addEventListener('pointercancel', onCancel);
    el.addEventListener('wheel', onWheel, { passive: false });
    el.addEventListener('keydown', onKey);

    return {
      el: el,
      key: cfg.key,

      start: function (id) {
        const ix = Math.max(0, indexOf(id));
        pos = ix;
        committed = ix;
        el.setAttribute('aria-valuenow', String(ix + 1));
        el.setAttribute('aria-valuetext', items[ix].label);
        LAB.tip.attach(el, cfg.name + ': ' + items[ix].label);
        tipped.push(el);
        draw();
      },

      /* Somebody else moved the state. If the drum is already standing on that
         value (the usual case, because the drum is what moved it) this is a
         no-op — that is what stops a live commit from fighting the hand. */
      follow: function (id) {
        const ix = indexOf(id);
        if (ix < 0 || nearest() === ix || target === ix || mode === 'drag') return;
        glideTo(ix);
      },

      destroy: function () {
        stopRaf();
        clearTimeout(wheelTimer);
        el.removeEventListener('pointerdown', onDown);
        el.removeEventListener('pointermove', onMove);
        el.removeEventListener('pointerup', onUp);
        el.removeEventListener('pointercancel', onCancel);
        el.removeEventListener('wheel', onWheel);
        el.removeEventListener('keydown', onKey);
        tipped.forEach(function (t) { LAB.tip.detach(t); });
      },
    };
  }

  /* ------------------------------------------------------------------------ */

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['p'] = {
    mount: function (root, ctx) {
      const st = ctx.state;

      root.innerHTML =
        '<div class="p__wrap">' +
        '<div class="p__head"><div class="p__hub" aria-hidden="true"></div></div>' +
        '<div class="p__row"></div>' +
        '</div>';

      const head = root.querySelector('.p__head');
      const row = root.querySelector('.p__row');
      const hub = root.querySelector('.p__hub');

      function onCommit(key, id) {
        const patch = {};
        patch[key] = id;
        ctx.set(patch);
      }

      /* The nine charts in LAB.CHARTS order, which is grouped by mode — so the
         drum runs energy, energy, energy, energy, money, money, money, green,
         green, and the mode badge changes as you pass a boundary. One wheel,
         nine detents: the shipped panel's second indented row has nothing left
         to hold. */
      const drums = [
        makeDrum({ key: 'chart', name: 'Chart', items: LAB.CHARTS, pitch: 56, iconSize: 24, big: true }, onCommit),
      ];
      head.appendChild(drums[0].el);

      LAB.PARAMS.forEach(function (p) {
        const d = makeDrum({ key: p.id, name: p.label, items: p.options, pitch: 34, iconSize: 18, big: false }, onCommit);
        drums.push(d);
        row.appendChild(d.el);
      });

      let hubMode = null;
      function paint(state) {
        drums.forEach(function (d) { d.follow(state[d.key]); });
        if (state.mode !== hubMode) {
          hubMode = state.mode;
          const m = LAB.mode(state.mode);
          hub.innerHTML = LAB.icon(m.icon, 18);
          LAB.tip.attach(hub, m.label);        // the badge reports, it does not pick
        }
      }

      drums.forEach(function (d) { d.start(st[d.key]); });
      paint(st);
      const off = ctx.on(paint);

      return {
        destroy: function () {
          if (off) off();
          drums.forEach(function (d) { d.destroy(); });
          LAB.tip.detach(hub);
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['p'] = {
    letter: 'P',
    name: 'Dial',
    tagline: 'Four wheels you spin; the chart redraws while your finger is still moving.',
    drive: 'Press the big wheel and pull it sideways — the chart changes as it turns, and it snaps to the icon in the middle when you let go; the three small wheels underneath set period, carrier and step, and the arrow keys turn whichever wheel you tabbed to.',
    cost: { clicks: 3, keys: 8 },
    why: [
      'It assumes you do not know what you are looking for. Every other way of picking asks you to name the chart first and then shows it; this one shows you the charts one after another while you sweep, so you can stop at the one that looks interesting instead of the one whose name you recognised. That is the same reason a photographer turns the mode dial with the camera at their eye rather than opening a menu.',
      'What it buys is space and quiet. Nine charts and ten parameter options are twenty-two open controls on the screen today, over two rows, because the old tool could not fit more than six in a line. A wheel costs one control per axis no matter how many options ride on it, so this card stands at four controls and one row, and adding a tenth chart changes nothing about the layout.',
      'What it costs is precision and discoverability, and both are real. Landing on a named chart takes a small aim rather than a press: a fling can overshoot and you correct it, which is slower than hitting a button you can already see. Only three or four icons are legible at once, so the five you cannot see do not exist until you turn — a reader who does not realise the wheel turns will believe this screen has four charts. And because the result redraws on every detent you cross, a fast sweep repaints the panel five or six times on the way to where you were going; that is the feature, but on a slow machine it is also the cost.',
      'It is the only one of the eleven where the answer changes DURING the gesture rather than at the end of it. If that turns out to feel good, the finding is transferable — a hover-preview on any of the others would buy some of the same thing without the aiming problem.',
    ],
    changed: [
      'The second indented row of three charts is gone. All nine sit on one wheel, in mode order, and a tenth would need no layout change at all.',
      'Twenty-two controls standing open become four: one wheel per axis (chart, period, carrier, resolution), each a single Tab stop with role="slider".',
      'The mode is no longer something you press. It is read off the chart and shown as a passive badge, so the wheel runs straight through Energy into Financial into Sustainability without a detour.',
      'The result panel updates mid-gesture instead of on release — the only mechanism here that does — so browsing is done by looking at charts rather than by reading names.',
      'Selection is continuous under the hand and discrete only when you let go: it overshoots past the last icon, springs back, and a flick coasts with friction.',
    ],
    source: 'The mode dial on a camera body, the iOS picker wheel, and the jog/shuttle wheel on a video editing deck — three controls that all trade "see every option" for "sweep past them with one hand".',
    link: { title: 'Apple Human Interface Guidelines — Pickers', url: 'https://developer.apple.com/design/human-interface-guidelines/pickers' },
  };
})();
