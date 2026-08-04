/* ============================================================================
   MECHANISM L — "Radial": you pick a DIRECTION, not a target.

   The bet: a row of buttons asks the hand to land on a small rectangle, and that
   is a Fitts's-law tax you pay on every single pick, forever. A pie menu asks
   only for an angle. A wedge is a slice, so it is effectively infinitely deep in
   the direction you are already moving — accuracy stops mattering once you know
   which way the thing lives. That is why Blender, Maya and Photoshop put their
   most-repeated commands on a ring, and why the marking-menu research keeps
   finding the same result: novices read the ring, experts stop looking at it and
   throw the gesture from memory.

   So this file does the real geometry, not a picture of it. Nothing is hit-
   tested by the browser: on every pointer move we take the vector from the hub
   centre, turn it into an angle and a distance, and that pair alone decides
   which wedge is live. Consequences that matter:

     - the buttons carrying the icons are pointer-events:none. They exist for the
       keyboard, for aria, and for the tooltip. The pointer never touches them,
       so a wedge is exactly as big as its slice of the plane and not one pixel
       smaller.
     - the outer band has NO outer edge. Past the ring's drawn rim the angle
       still resolves, so you can fling as hard as you like and still land on the
       chart you aimed at, even outside the 440-pixel column.
     - the word for the live wedge appears in the middle of the ring the instant
       the angle changes — no hover, no delay. The shared tooltip is still wired
       to every icon (it is what a keyboard user gets on focus), but during a
       throw the centre readout is the label.

   Two rings, because distance is a second free dimension once you are already
   measuring it: near the hub are the ten parameter options, far out are the nine
   charts. One press, one direction, one distance — three decisions in a gesture.

   Scope: everything is drawn inside [data-mech="l"]; all styling is in
   l-radial.css behind that same selector. The only thing this file puts on
   `document` is one pointerdown listener to close the ring on an outside click,
   and destroy() removes it.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* The nine charts in model order. Their mode groups (4 energy, 3 financial,
     2 sustainability) are already contiguous there, so a group is an unbroken
     arc and the ring can show where one mode ends without a word. */
  const CHARTS = LAB.CHARTS;

  /* The three parameters flattened into one ring of ten. Flattening is the point:
     the reader never has to know that Period, Carrier and Resolution are separate
     lists — they are just ten more directions, kept in blocks. */
  const OPTS = [];
  LAB.PARAMS.forEach(function (p) {
    p.options.forEach(function (o) { OPTS.push({ param: p, opt: o }); });
  });

  /* Radii, in the ring's own units (1 unit = 1 px on screen).
     R_DEAD  below this nothing is selected — the escape hatch for a wobbly hand
     R_MID   parameters inside it, charts outside it
     R_EDGE  where the drawing stops; the chart HIT zone continues past it */
  const R_DEAD = 46, R_MID = 106, R_EDGE = 170;
  const P_IN = 48, P_OUT = 104, P_ICON = 76;
  const C_IN = 108, C_OUT = 168, C_ICON = 138;
  const C_STEP = 360 / CHARTS.length;          /* 40 degrees */
  const P_STEP = 360 / OPTS.length;            /* 36 degrees */

  /* 0 degrees is straight up and the angle grows clockwise, because that is how
     everyone describes a direction out loud ("two o'clock"). */
  function pol(r, deg) {
    const a = (deg * Math.PI) / 180;
    return [(r * Math.sin(a)).toFixed(2), (-r * Math.cos(a)).toFixed(2)];
  }
  function sector(r0, r1, a0, a1) {
    const big = a1 - a0 > 180 ? 1 : 0;
    const p1 = pol(r1, a0), p2 = pol(r1, a1), p3 = pol(r0, a1), p4 = pol(r0, a0);
    return 'M' + p1[0] + ' ' + p1[1] +
      'A' + r1 + ' ' + r1 + ' 0 ' + big + ' 1 ' + p2[0] + ' ' + p2[1] +
      'L' + p3[0] + ' ' + p3[1] +
      'A' + r0 + ' ' + r0 + ' 0 ' + big + ' 0 ' + p4[0] + ' ' + p4[1] + 'Z';
  }
  function centreAngle(ring, i) {
    return ring === 'c' ? i * C_STEP + C_STEP / 2 : i * P_STEP + P_STEP / 2;
  }
  /* Shortest way round the circle, so "nearest direction" means what it says. */
  function arcDist(a, b) {
    const d = (((a - b) % 360) + 540) % 360 - 180;
    return Math.abs(d);
  }
  function nearest(ring, angle) {
    const n = ring === 'c' ? CHARTS.length : OPTS.length;
    let best = 0, bd = 1e9;
    for (let i = 0; i < n; i++) {
      const d = arcDist(centreAngle(ring, i), angle);
      if (d < bd) { bd = d; best = i; }
    }
    return best;
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['l'] = {
    mount: function (root, ctx) {
      /* ------------------------------------------------------------ markup -- */

      const chartGroupStart = CHARTS.map(function (c, i) {
        return i === 0 || CHARTS[i - 1].mode !== c.mode;
      });
      const optGroupStart = OPTS.map(function (o, i) {
        return i === 0 || OPTS[i - 1].param.id !== o.param.id;
      });

      /* Gaps are cosmetic only: the hit test below uses the full, ungapped
         sector, so the crack between two wedges is never a dead angle. */
      const CG = 1.4, PG = 2.0;

      const wedgeC = CHARTS.map(function (c, i) {
        const a0 = i * C_STEP, a1 = a0 + C_STEP;
        return '<path class="l__w l__w--c" data-ring="c" data-i="' + i + '" d="' +
          sector(C_IN, C_OUT, a0 + CG / 2, a1 - CG / 2) + '"/>';
      }).join('');
      const wedgeP = OPTS.map(function (o, i) {
        const a0 = i * P_STEP, a1 = a0 + P_STEP;
        return '<path class="l__w l__w--p" data-ring="p" data-i="' + i + '" d="' +
          sector(P_IN, P_OUT, a0 + PG / 2, a1 - PG / 2) + '"/>';
      }).join('');

      /* One tick per group boundary. It is the only thing that says "a new list
         starts here", and it says it without a word. */
      function tick(r0, r1, deg) {
        const a = pol(r0, deg), b = pol(r1, deg);
        return '<line class="l__tick" x1="' + a[0] + '" y1="' + a[1] + '" x2="' + b[0] + '" y2="' + b[1] + '"/>';
      }
      const ticks =
        CHARTS.map(function (c, i) { return chartGroupStart[i] ? tick(C_IN - 4, C_OUT + 4, i * C_STEP) : ''; }).join('') +
        OPTS.map(function (o, i) { return optGroupStart[i] ? tick(P_IN - 4, P_OUT + 4, i * P_STEP) : ''; }).join('');

      function itemBtn(ring, i, r, label, iconName, size) {
        const p = pol(r, centreAngle(ring, i));
        return '<button type="button" class="l__it l__it--' + ring + '" role="menuitemradio"' +
          ' data-ring="' + ring + '" data-i="' + i + '" tabindex="-1" aria-checked="false"' +
          ' aria-label="' + LAB.esc(label) + '"' +
          ' style="left:calc(50% + ' + p[0] + 'px);top:calc(50% + ' + p[1] + 'px)">' +
          LAB.icon(iconName, size) + '</button>';
      }

      const itemsHtml =
        CHARTS.map(function (c, i) { return itemBtn('c', i, C_ICON, c.label, c.icon, 22); }).join('') +
        OPTS.map(function (o, i) { return itemBtn('p', i, P_ICON, o.opt.label + ' — ' + o.param.label, o.opt.icon, 18); }).join('');

      /* The resting hint: nine faint dots where the nine charts live. Not
         controls (aria-hidden, pointer-events:none) — they are there so the ring
         is learnable before you have ever opened it. */
      const ghost = CHARTS.map(function (c, i) {
        const p = pol(62, centreAngle('c', i));
        return '<circle class="l__dot" cx="' + p[0] + '" cy="' + p[1] + '" r="2.6"/>';
      }).join('');

      root.innerHTML =
        '<div class="l__stage">' +
        '<button type="button" class="l__hub" aria-haspopup="menu" aria-expanded="false">' +
        '<span class="l__hub-ic"></span></button>' +
        '<div class="l__ghost" aria-hidden="true">' +
        '<svg viewBox="-75 -75 150 150" width="150" height="150" focusable="false">' +
        '<circle class="l__ghost-ring" r="62"/>' + ghost + '</svg></div>' +
        '<div class="l__ring" role="menu" aria-label="Chart and parameter ring" hidden>' +
        '<svg class="l__svg" viewBox="' + (-R_EDGE) + ' ' + (-R_EDGE) + ' ' + (R_EDGE * 2) + ' ' + (R_EDGE * 2) + '"' +
        ' width="' + (R_EDGE * 2) + '" height="' + (R_EDGE * 2) + '" aria-hidden="true" focusable="false">' +
        '<circle class="l__disc" r="' + (R_EDGE - 1) + '"/>' +
        '<g class="l__wedges">' + wedgeP + wedgeC + '</g>' +
        '<g class="l__ticks">' + ticks + '</g>' +
        '<circle class="l__hole" r="' + R_DEAD + '"/>' +
        '</svg>' +
        '<div class="l__items">' + itemsHtml + '</div>' +
        '<div class="l__read" aria-hidden="true"><span class="l__read-ic"></span><span class="l__read-tx"></span></div>' +
        '</div>' +
        /* The reader who has not been told cannot work this out: the white middle
           looks like a third selectable circle and is not, and a ring that closes
           on every pick makes a three-part combination look impossible. Both are
           deliberate; neither is guessable. So the mechanism carries its own
           instructions instead of relying on the card's one-line Drive strip. */
        '<button type="button" class="l__help" aria-expanded="false" aria-controls="l-howto">?</button>' +
        '<div class="l__howto" id="l-howto" role="dialog" aria-label="How this ring works" hidden>' +
        '<h4 class="l__howto-h">Three circles, two of them controls</h4>' +
        '<ul class="l__howto-l">' +
        '<li><b>The white middle</b> is the readout, not a control. It names whatever you are pointing at. Let go in here and nothing is chosen — it is the way out of a gesture you did not mean.</li>' +
        '<li><b>The near ring</b> (10 wedges) is the settings: period, energy carrier and resolution, flattened into one ring.</li>' +
        '<li><b>The far ring</b> (9 wedges) is the charts. It has no outer edge — keep going past the rim and the direction still counts.</li>' +
        '</ul>' +
        '<h4 class="l__howto-h">One opening picks one thing</h4>' +
        '<p class="l__howto-p">The ring closes the moment you pick. So a combination nothing has chosen yet — say <b>Storage</b>, <b>winter week</b>, <b>heat</b> — is three separate openings, not one journey through the rings. Watch the sentence under the ring: it is always the full state.</p>' +
        '<h4 class="l__howto-h">Three ways to open it</h4>' +
        '<ul class="l__howto-l">' +
        '<li><b>Hold and fling.</b> Press the hub, move out in the direction you want, let go. Near the middle picks a setting, far out picks a chart.</li>' +
        '<li><b>Click and click.</b> One short click leaves the ring standing; then click any wedge. The ring stays put until you pick or press Escape.</li>' +
        '<li><b>Keyboard.</b> Tab to the hub, Enter to open, left and right walk the ring you are in, up and down jump to the other ring, Enter picks.</li>' +
        '</ul>' +
        '<p class="l__howto-p l__howto-p--quiet">Hovering a wedge only shows you what it is. Nothing changes until you release on it, click it, or press Enter.</p>' +
        '</div></div>';

      const stage = root.querySelector('.l__stage');
      const hub = root.querySelector('.l__hub');
      const hubIc = root.querySelector('.l__hub-ic');
      const ring = root.querySelector('.l__ring');
      const readIc = root.querySelector('.l__read-ic');
      const readTx = root.querySelector('.l__read-tx');
      const help = root.querySelector('.l__help');
      const howto = root.querySelector('.l__howto');
      const paths = {
        c: [].slice.call(root.querySelectorAll('.l__w[data-ring="c"]')),
        p: [].slice.call(root.querySelectorAll('.l__w[data-ring="p"]')),
      };
      const items = {
        c: [].slice.call(root.querySelectorAll('.l__it[data-ring="c"]')),
        p: [].slice.call(root.querySelectorAll('.l__it[data-ring="p"]')),
      };

      CHARTS.forEach(function (c, i) { LAB.tip.attach(items.c[i], c.label); });
      OPTS.forEach(function (o, i) { LAB.tip.attach(items.p[i], o.opt.label + ' — ' + o.param.label); });
      LAB.tip.attach(help, 'How this ring works');

      /* -------------------------------------------------------------- state -- */

      let isOpen = false;       /* ring visible */
      let latched = false;      /* opened by a click and left standing */
      let dragging = false;     /* a finger/button is down and we own the pointer */
      let strayed = false;      /* the drag has left the dead zone at least once */
      let pid = null;           /* the captured pointer */
      let live = null;          /* {ring,i} under the pointer or the key cursor */
      /* The moment the ring was left standing by a click. A press produces
         pointerup AND a click; if that click could reach the ring it would pick a
         wedge the reader never aimed at. It cannot — .l__hub and .l__ring are
         siblings, so a click on the hub has no path to the ring's handler — but
         the guard stays as a defence against that DOM ever changing.
         It is a TIME window, not a flag: the flag version (a boolean cleared by
         the first ring click) was armed on every latch and then eaten the reader's
         first real click, so after opening the ring by clicking, the next click on
         any wedge silently did nothing while the centre readout named it. 60 ms is
         under any human double action and over the same-tick case this guards. */
      let latchedAt = 0;

      function labelOf(sel) {
        if (!sel) return null;
        return sel.ring === 'c'
          ? { icon: CHARTS[sel.i].icon, text: CHARTS[sel.i].label }
          : { icon: OPTS[sel.i].opt.icon, text: OPTS[sel.i].opt.label };
      }

      /* `force` exists for the moment the ring opens: live is already null, so
         the cheap "nothing changed" exit would leave the centre readout blank. */
      function setLive(sel, force) {
        const same = (!live && !sel) ||
          (!!live && !!sel && live.ring === sel.ring && live.i === sel.i);
        if (same && !force) return;
        live = sel;
        ['c', 'p'].forEach(function (r) {
          paths[r].forEach(function (el, i) {
            el.classList.toggle('is-live', !!sel && sel.ring === r && sel.i === i);
          });
          items[r].forEach(function (el, i) {
            el.classList.toggle('is-live', !!sel && sel.ring === r && sel.i === i);
          });
        });
        const l = labelOf(sel);
        if (l) {
          readIc.innerHTML = LAB.icon(l.icon, 24);
          readTx.textContent = l.text;
          ring.classList.remove('is-empty');
        } else {
          readIc.innerHTML = LAB.icon(LAB.chart(ctx.state.chart).icon, 24);
          readTx.textContent = 'nothing selected';
          ring.classList.add('is-empty');
        }
      }

      /* ---------------------------------------------------------- geometry -- */

      function hubCentre() {
        const r = hub.getBoundingClientRect();
        return { x: r.left + r.width / 2, y: r.top + r.height / 2 };
      }
      /* The whole mechanism, in six lines: a vector becomes an angle and a
         distance, and those two numbers are the selection. */
      function hitAt(clientX, clientY) {
        const c = hubCentre();
        const dx = clientX - c.x, dy = clientY - c.y;
        const r = Math.sqrt(dx * dx + dy * dy);
        if (r < R_DEAD) return null;
        let a = (Math.atan2(dx, -dy) * 180) / Math.PI;
        if (a < 0) a += 360;
        if (r < R_MID) return { ring: 'p', i: Math.min(OPTS.length - 1, Math.floor(a / P_STEP)) };
        return { ring: 'c', i: Math.min(CHARTS.length - 1, Math.floor(a / C_STEP)) };
      }

      /* ------------------------------------------------------- open / close -- */

      function openRing(fromKeyboard) {
        if (!isOpen) {
          isOpen = true;
          ring.hidden = false;
          stage.classList.add('is-open');
          hub.setAttribute('aria-expanded', 'true');
        }
        if (fromKeyboard) {
          const i = CHARTS.map(function (c) { return c.id; }).indexOf(ctx.state.chart);
          moveCursor({ ring: 'c', i: i < 0 ? 0 : i });
        } else {
          setLive(null, true);
        }
      }

      function closeRing(refocus) {
        if (!isOpen) return;
        isOpen = false;
        latched = false;
        dragging = false;
        ring.hidden = true;
        stage.classList.remove('is-open');
        hub.setAttribute('aria-expanded', 'false');
        setLive(null);
        rove(null);
        if (refocus) hub.focus();
      }

      function pick(sel) {
        if (!sel) return;
        if (sel.ring === 'c') {
          ctx.set({ chart: CHARTS[sel.i].id });
        } else {
          const o = OPTS[sel.i];
          const patch = {};
          patch[o.param.id] = o.opt.id;
          ctx.set(patch);
        }
      }

      /* --------------------------------------------------------- the throw -- */

      function onHubDown(e) {
        if (e.button != null && e.button !== 0) return;
        e.preventDefault();
        latchedAt = 0;            /* a new press cancels the previous latch window */
        /* preventDefault stops the browser focusing the hub, so do it by hand —
           Escape has to have somewhere to land. Then hide the tooltip the focus
           just triggered: during a throw the centre readout is the label, and a
           tip pinned under the hub would sit on top of the ring. */
        hub.focus({ preventScroll: true });
        if (LAB.tip) LAB.tip.hide();
        if (isOpen && latched) { closeRing(false); return; }
        openRing(false);
        dragging = true;
        latched = false;
        strayed = false;
        pid = e.pointerId;
        try { hub.setPointerCapture(e.pointerId); } catch (err) { /* older pointer impls */ }
      }

      function onHubMove(e) {
        if (!dragging || e.pointerId !== pid) return;
        const sel = hitAt(e.clientX, e.clientY);
        if (sel) strayed = true;
        setLive(sel);
      }

      function onHubUp(e) {
        if (!dragging || e.pointerId !== pid) return;
        dragging = false;
        try { hub.releasePointerCapture(pid); } catch (err) { /* already gone */ }
        pid = null;
        const sel = hitAt(e.clientX, e.clientY);
        if (sel) { pick(sel); closeRing(false); return; }
        /* Released back in the middle. If the pointer never left the middle this
           was a plain click, and a click means "leave it standing" — the same
           button does hold-and-fling and click-then-click. */
        if (strayed) { closeRing(false); return; }
        latched = true;
        latchedAt = performance.now();
        setLive(null, true);
      }

      function onHubCancel() {
        if (!dragging) return;
        dragging = false;
        pid = null;
        closeRing(false);
      }

      /* ------------------------------------------------- the standing ring -- */

      function onRingMove(e) {
        if (!isOpen || dragging) return;
        setLive(hitAt(e.clientX, e.clientY));
      }
      function onRingLeave() {
        if (!isOpen || dragging) return;
        setLive(null);
      }
      function onRingClick(e) {
        if (performance.now() - latchedAt < 60) return;
        if (!isOpen || dragging) return;
        const sel = hitAt(e.clientX, e.clientY);
        if (sel) { pick(sel); closeRing(false); }
        else closeRing(false);
      }
      function onDocDown(e) {
        if (!root.contains(e.target)) closeHowto();
        if (!isOpen || dragging) return;
        if (!root.contains(e.target)) closeRing(false);
      }

      /* ------------------------------------------------------- the how-to -- */

      function openHowto() {
        howto.hidden = false;
        help.setAttribute('aria-expanded', 'true');
        closeRing(false);      /* the panel sits where the ring draws */
      }
      function closeHowto() {
        if (howto.hidden) return;
        howto.hidden = true;
        help.setAttribute('aria-expanded', 'false');
      }
      function onHelpClick() {
        if (howto.hidden) openHowto(); else { closeHowto(); help.focus(); }
      }

      /* --------------------------------------------------------- keyboard -- */
      /* Arrows walk the ring you are in; up and down jump between the rings by
         DIRECTION, landing on whichever wedge of the other ring points nearest
         the way you were already facing. That keeps the keyboard and the hand
         telling the same story about where a thing lives. */

      function rove(sel) {
        ['c', 'p'].forEach(function (r) {
          items[r].forEach(function (el, i) {
            el.tabIndex = sel && sel.ring === r && sel.i === i ? 0 : -1;
          });
        });
      }
      function moveCursor(sel) {
        setLive(sel);
        rove(sel);
        items[sel.ring][sel.i].focus();
      }

      function onHubKey(e) {
        if (e.key === 'Enter' || e.key === ' ' || e.key === 'Spacebar' ||
          e.key === 'ArrowUp' || e.key === 'ArrowDown' || e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
          e.preventDefault();
          latched = true;
          openRing(true);
        }
      }

      /* Escape lives on the root, not on the hub and not on the ring: while the
         ring is open focus is always somewhere inside root (an outside click or
         a Tab out both close it), so one handler here catches every case and the
         two children do not have to agree about which of them owns the key. */
      function onRootKey(e) {
        if (e.key === 'Escape' && !howto.hidden) {
          e.preventDefault();
          e.stopPropagation();
          closeHowto();
          help.focus();
          return;
        }
        if (e.key !== 'Escape' || !isOpen) return;
        e.preventDefault();
        e.stopPropagation();
        closeRing(true);
      }

      function onRingKey(e) {
        const btn = e.target.closest ? e.target.closest('.l__it') : null;
        if (!btn) return;
        const ringId = btn.dataset.ring;
        const i = Number(btn.dataset.i);
        const n = ringId === 'c' ? CHARTS.length : OPTS.length;
        const k = e.key;

        if (k === 'ArrowRight' || k === 'ArrowLeft') {
          e.preventDefault();
          moveCursor({ ring: ringId, i: (i + (k === 'ArrowRight' ? 1 : n - 1)) % n });
        } else if (k === 'ArrowUp' && ringId === 'p') {
          e.preventDefault();
          moveCursor({ ring: 'c', i: nearest('c', centreAngle('p', i)) });
        } else if (k === 'ArrowDown' && ringId === 'c') {
          e.preventDefault();
          moveCursor({ ring: 'p', i: nearest('p', centreAngle('c', i)) });
        } else if (k === 'Home') {
          e.preventDefault();
          moveCursor({ ring: ringId, i: 0 });
        } else if (k === 'End') {
          e.preventDefault();
          moveCursor({ ring: ringId, i: n - 1 });
        } else if (k === 'Enter' || k === ' ' || k === 'Spacebar') {
          /* preventDefault also swallows the synthetic click a button would fire,
             so the pick happens exactly once. The ring stays open on purpose:
             re-opening it costs a keyboard user two more keys every time. */
          e.preventDefault();
          pick({ ring: ringId, i: i });
        }
      }

      /* Tabbing out of the ring, or clicking away, closes it — a menu left
         standing behind your back is how you end up picking the wrong thing. */
      function onFocusOut() {
        window.setTimeout(function () {
          if (!isOpen) return;
          if (!root.contains(document.activeElement)) closeRing(false);
        }, 0);
      }

      /* ------------------------------------------------------------ paint -- */

      function paint(state) {
        const chart = LAB.chart(state.chart);
        hubIc.innerHTML = LAB.icon(chart.icon, 30);
        hub.setAttribute('aria-label', chart.label + ' — hold and move to change');
        LAB.tip.attach(hub, chart.label + ' — hold and move');

        CHARTS.forEach(function (c, i) {
          const on = c.id === state.chart;
          paths.c[i].classList.toggle('is-sel', on);
          items.c[i].classList.toggle('is-sel', on);
          items.c[i].setAttribute('aria-checked', String(on));
        });
        OPTS.forEach(function (o, i) {
          const on = state[o.param.id] === o.opt.id;
          paths.p[i].classList.toggle('is-sel', on);
          items.p[i].classList.toggle('is-sel', on);
          items.p[i].setAttribute('aria-checked', String(on));
        });
        if (isOpen && !live) {
          readIc.innerHTML = LAB.icon(chart.icon, 24);
        }
      }

      help.addEventListener('click', onHelpClick);
      hub.addEventListener('pointerdown', onHubDown);
      hub.addEventListener('pointermove', onHubMove);
      hub.addEventListener('pointerup', onHubUp);
      hub.addEventListener('pointercancel', onHubCancel);
      hub.addEventListener('keydown', onHubKey);
      ring.addEventListener('pointermove', onRingMove);
      ring.addEventListener('pointerleave', onRingLeave);
      ring.addEventListener('click', onRingClick);
      ring.addEventListener('keydown', onRingKey);
      root.addEventListener('keydown', onRootKey);
      root.addEventListener('focusout', onFocusOut);
      document.addEventListener('pointerdown', onDocDown, true);

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          document.removeEventListener('pointerdown', onDocDown, true);
          help.removeEventListener('click', onHelpClick);
          hub.removeEventListener('pointerdown', onHubDown);
          hub.removeEventListener('pointermove', onHubMove);
          hub.removeEventListener('pointerup', onHubUp);
          hub.removeEventListener('pointercancel', onHubCancel);
          hub.removeEventListener('keydown', onHubKey);
          ring.removeEventListener('pointermove', onRingMove);
          ring.removeEventListener('pointerleave', onRingLeave);
          ring.removeEventListener('click', onRingClick);
          ring.removeEventListener('keydown', onRingKey);
          root.removeEventListener('keydown', onRootKey);
          root.removeEventListener('focusout', onFocusOut);
          if (pid !== null) { try { hub.releasePointerCapture(pid); } catch (err) { /* gone */ } }
          if (LAB.tip) LAB.tip.hide();
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['l'] = {
    letter: 'L',
    name: 'Radial',
    tagline: 'One hub. Direction picks the chart, distance picks the ring.',
    drive: 'Press and hold the hub, move in a direction, and let go on the wedge you want — the ' +
      'near ring is the settings, the far ring is the charts. A short click instead of a hold ' +
      'leaves the ring standing so you can click a wedge; Escape or a click outside closes it. ' +
      'From the keyboard: Tab to the hub, Enter to open, arrows to walk the ring (up and down ' +
      'jump between the two rings), Enter to pick, Escape to close.',
    cost: { clicks: 3, keys: 12 },
    why: [
      'It assumes the reader will use this panel more than twice. The first time, a ring is ' +
      'slower than a row: you have to open it and read it. From about the fifth time it is ' +
      'faster than anything with a target in it, because you stop reading and start throwing. ' +
      'The nine charts sit at nine fixed compass directions that never move, so "storage" ' +
      'becomes a flick to four o\'clock the same way a car\'s indicator stalk is a flick you ' +
      'no longer look at.',

      'What it buys is accuracy for free. A wedge is a slice of the plane, not a rectangle: ' +
      'past the rim it keeps going, so a hard fling lands as reliably as a careful one and a ' +
      'shaky hand costs nothing. It also collapses three separate errands into one gesture — ' +
      'angle chooses the item, distance chooses whether you meant a chart or a setting — and it ' +
      'leaves one control standing on screen instead of twenty-one.',

      'What it costs is discoverability and the mouse. Nothing about a single round button says ' +
      '"hold me", so the resting state has to teach the gesture with nine faint dots and a line ' +
      'of instruction above it, and some readers will still just click it. It is worst for the ' +
      'people who use the panel rarely, which in a simulation tool is a real share of them. On ' +
      'a touch screen a press-and-drag competes with the browser\'s own scroll gesture, and on ' +
      'the keyboard it is honestly mediocre: twelve keystrokes for the standard errand, better ' +
      'than the baseline\'s twenty-one but far off a mechanism built for typing. The ring also ' +
      'covers the result panel while it is open, so you cannot watch the chart change under it.',
    ],
    changed: [
      'One control stands open at rest instead of twenty-one: a single hub, 76 px across. ' +
      'Everything else appears only while you are holding it.',
      'Nothing is hit-tested by the browser. Every pointer move is turned into an angle and a ' +
      'distance from the hub centre, and that pair alone picks the wedge — the icon buttons are ' +
      'pointer-events:none and exist only for the keyboard, aria and the tooltip.',
      'The outer band has no outer edge: past the drawn rim the angle still resolves, so you can ' +
      'overshoot as far as you like, even outside the 440-pixel column, and still land right.',
      'The six-plus-three split is gone, and so is the idea of a row: nine charts occupy nine ' +
      'equal 40-degree wedges, with a tick where one mode\'s block ends and the next begins.',
      'The word arrives with no delay at all during a throw — the live wedge\'s name is printed ' +
      'in the middle of the ring, where the eye already is. The shared tooltip is still wired to ' +
      'every icon for the keyboard, where focus shows it instantly.',
    ],
    source: 'Pie and marking menus: Don Hopkins\' 1988 pie menus, Gordon Kurtenbach\'s marking-menu ' +
      'thesis (Toronto, 1993), and the shipped descendants — Blender\'s pie menus, Maya\'s marking ' +
      'menus, Autodesk\'s and Photoshop\'s radial controls, and the weapon wheel in most games. The ' +
      'measured claim behind all of them is Fitts\'s law: a wedge is effectively infinitely deep in ' +
      'the direction you are already moving, so selection time stops depending on how big the ' +
      'target is.',
    link: {
      title: 'Blender manual — Pie Menus',
      url: 'https://docs.blender.org/manual/en/latest/interface/controls/buttons/menus.html',
    },
  };
})();
