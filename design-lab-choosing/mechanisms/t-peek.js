/* ============================================================================
   MECHANISM T — "Peek": the tab IS the menu.

   The bet: a chart menu that is permanently on screen is paying rent every
   second for a decision that is taken once a session. So the menu is not on
   screen at all. Six tiles stand at rest — three modes, three parameters — and
   the list under a tile only exists while your finger is down on it.

   Three ways in, because a hidden menu that only opens one way is a trap:
     - PRESS AND HOLD a tile (260 ms), slide down the list, release on one.
       One press-release for the whole errand; nothing is committed until you
       let go, and letting go somewhere else puts everything back.
     - HOVER a tile for 350 ms and the same list opens and STAYS open, so a
       mouse user who does not know about holding still finds it.
     - FOCUS a tile and press Down. Inside the list, Up/Down walk the options
       and Left/Right jump to the neighbouring tile's list — a menubar, so the
       keyboard never has to come back out to the row between two menus.

   A short tap is the cheap case and never opens anything: on a mode tile it
   switches mode, on a parameter tile it advances to the next value. Tapping the
   mode you are already on opens its list — the one place where "tap the tab you
   are on" has no other meaning.

   Peeking PREVIEWS. Moving over an option applies it to the panel underneath
   straight away, and the state at the moment the list opened is kept; release
   or Enter commits it, Escape or drifting away restores it. That is the whole
   reason the pattern is worth the hiding: you can look before you choose.

   Everything it draws lives under [data-mech="t"] and every rule in t-peek.css
   is behind that same selector. It writes nothing outside these two files.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* 260 ms is under the 300 ms tooltip delay on purpose: the list has started
     opening before the word for the tile you are pressing can cover it. */
  const HOLD_MS = 260;
  /* 350 ms hover, i.e. just after the tooltip — so the word arrives first and
     the list second, never the other way round. */
  const HOVER_MS = 350;
  /* Long enough to cross the gap between the tile and the list with a shaky
     hand, short enough that the list does not linger after you have left. */
  const GRACE_MS = 320;

  let seq = 0;

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['t'] = {
    mount: function (root, ctx) {
      const uid = 't-peek-' + (++seq);

      root.innerHTML =
        '<div class="t__hub" role="toolbar" aria-label="Modes and parameters"></div>' +
        '<div class="t__peek" hidden>' +
        '<span class="t__caret" aria-hidden="true"></span>' +
        '<p class="t__cap" id="' + uid + '-cap"></p>' +
        '<div class="t__list" role="menu" aria-labelledby="' + uid + '-cap"></div>' +
        '</div>';

      const hub = root.querySelector('.t__hub');
      const peek = root.querySelector('.t__peek');
      const caret = root.querySelector('.t__caret');
      const cap = root.querySelector('.t__cap');
      const list = root.querySelector('.t__list');

      /* ------------------------------------------------------------ the six */

      const tiles = [];

      function makeTile(kind, key) {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 't__tile t__tile--' + kind;
        b.dataset.kind = kind;
        b.dataset.key = key;
        b.tabIndex = -1;
        b.setAttribute('aria-haspopup', 'true');
        b.setAttribute('aria-expanded', 'false');
        b.innerHTML = '<span class="t__ic"></span><span class="t__grip" aria-hidden="true"></span>';
        hub.appendChild(b);
        tiles.push(b);
        return b;
      }

      LAB.MODES.forEach(function (m) { makeTile('mode', m.id); });
      /* One hairline: left of it you choose WHERE you are, right of it HOW it is
         cut. Without it the six read as one undifferentiated row of glyphs. */
      const sep = document.createElement('span');
      sep.className = 't__sep';
      sep.setAttribute('aria-hidden', 'true');
      hub.appendChild(sep);
      LAB.PARAMS.forEach(function (p) { makeTile('param', p.id); });

      let focusIx = 0;
      tiles.forEach(function (b, i) {
        if (b.dataset.kind === 'mode' && b.dataset.key === ctx.state.mode) focusIx = i;
      });

      /* ------------------------------------------------------- what a tile owns */

      function itemsFor(tile) {
        if (tile.dataset.kind === 'mode') {
          return LAB.chartsOf(tile.dataset.key).map(function (c) {
            return { id: c.id, label: c.label, icon: c.icon, key: 'chart' };
          });
        }
        const p = LAB.param(tile.dataset.key);
        return p.options.map(function (o) {
          return { id: o.id, label: o.label, icon: o.icon, key: p.id };
        });
      }
      function captionFor(tile) {
        return tile.dataset.kind === 'mode'
          ? LAB.mode(tile.dataset.key).label + ' charts'
          : LAB.param(tile.dataset.key).label;
      }
      function currentIdOf(tile, state) {
        return tile.dataset.kind === 'mode' ? state.chart : state[tile.dataset.key];
      }

      /* -------------------------------------------------------------- the peek */

      let openTile = null;      // the tile whose list is showing
      let openItems = null;
      let snap = null;          // state as it was when the list opened
      let sticky = false;       // true once the list survives without a finger down
      let hoverTimer = 0, holdTimer = 0, graceTimer = 0;
      let pressTile = null, pressId = null, holdFired = false, pressWasOpen = false;

      function optionEls() { return [].slice.call(list.children); }

      function openPeek(tile, asSticky) {
        if (openTile === tile) { sticky = sticky || asSticky; return; }
        if (openTile) closePeek(true);
        openTile = tile;
        openItems = itemsFor(tile);
        sticky = !!asSticky;
        snap = ctx.state;

        cap.textContent = captionFor(tile);
        list.innerHTML = '';
        const cur = currentIdOf(tile, snap);
        openItems.forEach(function (it) {
          const b = document.createElement('button');
          b.type = 'button';
          b.className = 't__opt';
          b.dataset.opt = it.id;
          b.tabIndex = -1;
          b.setAttribute('role', 'menuitemradio');
          b.setAttribute('aria-checked', String(it.id === cur));
          b.setAttribute('aria-label', it.label);
          b.innerHTML = LAB.icon(it.icon, 20);
          LAB.tip.attach(b, it.label);          // the word, one moment away
          list.appendChild(b);
        });

        peek.hidden = false;
        tile.setAttribute('aria-expanded', 'true');
        tile.classList.add('is-open');
        /* The tile's own tooltip would sit exactly where the list now is. */
        LAB.tip.hide();
        position(tile);
      }

      /* Anchored under its tile, then pushed back inside the 440 px column —
         a menu that hangs off the edge of the rail is a bug, not an overlay. */
      function position(tile) {
        const w = peek.offsetWidth;
        const centre = tile.offsetLeft + tile.offsetWidth / 2;
        let left = centre - w / 2;
        const max = Math.max(0, root.clientWidth - w);
        if (left < 0) left = 0;
        if (left > max) left = max;
        peek.style.left = Math.round(left) + 'px';
        peek.style.top = Math.round(tile.offsetTop + tile.offsetHeight + 6) + 'px';
        let cx = centre - left;
        if (cx < 12) cx = 12;
        if (cx > w - 12) cx = w - 12;
        caret.style.left = Math.round(cx - 4.5) + 'px';
      }

      function closePeek(commit) {
        if (!openTile) return;
        if (!commit && snap) ctx.set(snap);      // peeking is not choosing
        peek.hidden = true;
        openTile.setAttribute('aria-expanded', 'false');
        openTile.classList.remove('is-open');
        openTile = null;
        openItems = null;
        snap = null;
        sticky = false;
        clearTimeout(graceTimer); graceTimer = 0;
      }

      function preview(ix) {
        const it = openItems && openItems[ix];
        if (!it) return;
        const patch = {};
        patch[it.key] = it.id;
        ctx.set(patch);
      }
      function indexOfOpt(el) { return optionEls().indexOf(el); }
      function currentOptIx() {
        const cur = currentIdOf(openTile, ctx.state);
        const els = optionEls();
        for (let i = 0; i < els.length; i++) if (els[i].dataset.opt === cur) return i;
        return 0;
      }

      /* --------------------------------------------------------- the tap action */

      function tap(tile) {
        if (tile.dataset.kind === 'mode') {
          /* Tapping the mode you are already on has no other job, so it is the
             one no-hold way into the list. */
          if (ctx.state.mode === tile.dataset.key) { openPeek(tile, true); return; }
          ctx.set({ mode: tile.dataset.key });
          return;
        }
        const p = LAB.param(tile.dataset.key);
        const ids = p.options.map(function (o) { return o.id; });
        const next = ids[(ids.indexOf(ctx.state[p.id]) + 1) % ids.length];
        const patch = {};
        patch[p.id] = next;
        ctx.set(patch);
      }

      /* ------------------------------------------------------------- pointer -- */

      function onPointerDown(e) {
        if (e.target.closest('.t__opt')) return;    // a click on the list is a click
        const tile = e.target.closest('.t__tile');
        if (!tile) return;
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        clearTimeout(hoverTimer); hoverTimer = 0;
        clearTimeout(graceTimer); graceTimer = 0;

        pressTile = tile;
        pressId = e.pointerId;
        holdFired = false;
        pressWasOpen = openTile === tile;
        tile.classList.add('is-pressing');
        try { tile.setPointerCapture(e.pointerId); } catch (err) { /* pen unplugged, mouse released early */ }

        holdTimer = setTimeout(function () {
          holdFired = true;
          openPeek(tile, false);
        }, HOLD_MS);
      }

      /* While the finger is down the pointer is captured by the tile, so the
         list cannot tell us what it is under — ask the document instead. */
      function onPointerMove(e) {
        if (!pressTile || e.pointerId !== pressId) return;
        if (!openTile || peek.hidden) return;
        const el = document.elementFromPoint(e.clientX, e.clientY);
        const opt = el && el.closest ? el.closest('.t__opt') : null;
        if (!opt || !list.contains(opt)) return;
        const ix = indexOfOpt(opt);
        if (ix >= 0 && opt.getAttribute('aria-checked') !== 'true') preview(ix);
      }

      function onPointerUp(e) {
        if (!pressTile || e.pointerId !== pressId) return;
        const tile = pressTile;
        clearTimeout(holdTimer); holdTimer = 0;
        try { tile.releasePointerCapture(e.pointerId); } catch (err) { /* already gone */ }
        tile.classList.remove('is-pressing');
        pressTile = null; pressId = null;

        const el = document.elementFromPoint(e.clientX, e.clientY);
        const opt = el && el.closest ? el.closest('.t__opt') : null;

        if (openTile && opt && list.contains(opt)) {
          preview(indexOfOpt(opt));
          closePeek(true);                        // released ON one: that is the pick
          return;
        }
        if (holdFired) { sticky = true; return; } // held, let go elsewhere: menu stays
        if (pressWasOpen) { closePeek(true); return; }
        if (openTile) { closePeek(true); return; }
        tap(tile);
      }

      function onPointerOver(e) {
        if (pressTile) return;
        if (e.pointerType === 'touch') return;    // touch has hold; hover would double-fire
        const opt = e.target.closest ? e.target.closest('.t__opt') : null;
        if (opt && list.contains(opt)) {
          if (opt.getAttribute('aria-checked') !== 'true') preview(indexOfOpt(opt));
          return;
        }
        const tile = e.target.closest ? e.target.closest('.t__tile') : null;
        if (!tile) return;
        clearTimeout(graceTimer); graceTimer = 0;
        if (openTile === tile) return;
        if (openTile) { closePeek(true); openPeek(tile, true); return; }  // menubar: slide across
        clearTimeout(hoverTimer);
        hoverTimer = setTimeout(function () { openPeek(tile, true); }, HOVER_MS);
      }

      function onPointerOut(e) {
        const tile = e.target.closest ? e.target.closest('.t__tile') : null;
        if (tile) { clearTimeout(hoverTimer); hoverTimer = 0; }
      }

      /* Leaving the whole mechanism, not the tile: the gap between tile and list
         must be crossable, so only the outer boundary dismisses. */
      function onRootLeave() {
        if (pressTile || !openTile) return;
        clearTimeout(graceTimer);
        graceTimer = setTimeout(function () { closePeek(false); }, GRACE_MS);
      }
      function onRootEnter() { clearTimeout(graceTimer); graceTimer = 0; }

      function onDocDown(e) {
        if (root.contains(e.target)) return;
        closePeek(false);
      }

      /* ---------------------------------------------------------------- click -- */
      /* detail === 0 is a keyboard-generated click (Enter/Space); every mouse
         click on a tile has already been settled in onPointerUp. */

      function onClick(e) {
        const opt = e.target.closest('.t__opt');
        if (opt && list.contains(opt)) {
          preview(indexOfOpt(opt));
          const back = openTile;
          closePeek(true);
          if (e.detail === 0 && back) back.focus();
          return;
        }
        if (e.detail !== 0) return;
        const tile = e.target.closest('.t__tile');
        if (!tile) return;
        if (openTile === tile) { closePeek(true); return; }
        tap(tile);
      }

      /* -------------------------------------------------------------- keyboard -- */

      function focusTile(ix) {
        focusIx = (ix + tiles.length) % tiles.length;
        tiles.forEach(function (b, i) { b.tabIndex = i === focusIx ? 0 : -1; });
        tiles[focusIx].focus();
      }
      function focusOpt(ix) {
        const els = optionEls();
        if (!els.length) return;
        const i = (ix + els.length) % els.length;
        els[i].focus();
        preview(i);
      }
      /* Left/Right from inside a list walks to the neighbouring tile's list, the
         way a menubar does — that is what keeps the keyboard cost down. */
      function hop(delta) {
        const from = openTile;
        const ix = tiles.indexOf(from);
        closePeek(true);
        const nextTile = tiles[(ix + delta + tiles.length) % tiles.length];
        focusTile(tiles.indexOf(nextTile));
        openPeek(nextTile, true);
        const els = optionEls();
        if (els.length) els[currentOptIx()].focus();
      }

      function onKey(e) {
        if (e.metaKey || e.ctrlKey) return;
        const opt = e.target.closest('.t__opt');
        if (opt && list.contains(opt)) {
          const i = indexOfOpt(opt);
          if (e.key === 'ArrowDown') { focusOpt(i + 1); e.preventDefault(); return; }
          if (e.key === 'ArrowUp') { focusOpt(i - 1); e.preventDefault(); return; }
          if (e.key === 'Home') { focusOpt(0); e.preventDefault(); return; }
          if (e.key === 'End') { focusOpt(optionEls().length - 1); e.preventDefault(); return; }
          if (e.key === 'ArrowRight') { hop(1); e.preventDefault(); return; }
          if (e.key === 'ArrowLeft') { hop(-1); e.preventDefault(); return; }
          if (e.key === 'Escape') {
            const back = openTile;
            closePeek(false);                     // put everything back
            if (back) back.focus();
            e.preventDefault();
            return;
          }
          if (e.key === 'Tab') { closePeek(true); return; }
          return;
        }

        const tile = e.target.closest('.t__tile');
        if (!tile) return;
        const ix = tiles.indexOf(tile);
        if (e.key === 'ArrowRight') { focusTile(ix + 1); e.preventDefault(); return; }
        if (e.key === 'ArrowLeft') { focusTile(ix - 1); e.preventDefault(); return; }
        if (e.key === 'Home') { focusTile(0); e.preventDefault(); return; }
        if (e.key === 'End') { focusTile(tiles.length - 1); e.preventDefault(); return; }
        if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
          openPeek(tile, true);
          const els = optionEls();
          if (els.length) els[currentOptIx()].focus();
          e.preventDefault();
          return;
        }
        if (e.key === 'Escape' && openTile) { closePeek(false); e.preventDefault(); }
      }

      function onFocusIn(e) {
        const tile = e.target.closest ? e.target.closest('.t__tile') : null;
        if (!tile) return;
        const ix = tiles.indexOf(tile);
        if (ix >= 0) {
          focusIx = ix;
          tiles.forEach(function (b, i) { b.tabIndex = i === focusIx ? 0 : -1; });
        }
      }

      /* ---------------------------------------------------------------- paint -- */
      /* Only ever touches attributes and the two glyph holders, never rebuilds
         the open list: rebuilding it during a preview would drop the focus that
         is driving the preview. */

      function setGlyph(holder, name, size) {
        if (holder.dataset.icon === name) return;
        holder.dataset.icon = name;
        holder.innerHTML = name ? LAB.icon(name, size) : '';
      }

      function paint(state) {
        const chart = LAB.chart(state.chart);
        tiles.forEach(function (b, i) {
          if (b.dataset.kind === 'mode') {
            const m = LAB.mode(b.dataset.key);
            const on = state.mode === m.id;
            b.classList.toggle('is-on', on);
            setGlyph(b.querySelector('.t__ic'), m.icon, 20);
            const grip = b.querySelector('.t__grip');
            grip.classList.toggle('t__grip--chart', on);
            setGlyph(grip, on ? chart.icon : '', 14);
            b.setAttribute('aria-label', on
              ? m.label + ' charts, currently ' + chart.label
              : m.label + ' charts');
            LAB.tip.attach(b, on ? m.label + ' · ' + chart.label : m.label);
          } else {
            const p = LAB.param(b.dataset.key);
            const o = LAB.option(p.id, state[p.id]);
            setGlyph(b.querySelector('.t__ic'), o.icon, 20);
            b.setAttribute('aria-label', p.label + ', currently ' + o.label);
            LAB.tip.attach(b, p.label + ': ' + o.label);
          }
          b.tabIndex = i === focusIx ? 0 : -1;
        });
        if (openTile) {
          const cur = currentIdOf(openTile, state);
          optionEls().forEach(function (el) {
            el.setAttribute('aria-checked', String(el.dataset.opt === cur));
          });
        }
      }

      root.addEventListener('pointerdown', onPointerDown);
      root.addEventListener('pointermove', onPointerMove);
      root.addEventListener('pointerup', onPointerUp);
      root.addEventListener('pointercancel', onPointerUp);
      root.addEventListener('pointerover', onPointerOver);
      root.addEventListener('pointerout', onPointerOut);
      root.addEventListener('pointerleave', onRootLeave);
      root.addEventListener('pointerenter', onRootEnter);
      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      root.addEventListener('focusin', onFocusIn);
      document.addEventListener('pointerdown', onDocDown, true);

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          clearTimeout(hoverTimer);
          clearTimeout(holdTimer);
          clearTimeout(graceTimer);
          if (pressTile && pressId !== null) {
            try { pressTile.releasePointerCapture(pressId); } catch (err) { /* already gone */ }
          }
          root.removeEventListener('pointerdown', onPointerDown);
          root.removeEventListener('pointermove', onPointerMove);
          root.removeEventListener('pointerup', onPointerUp);
          root.removeEventListener('pointercancel', onPointerUp);
          root.removeEventListener('pointerover', onPointerOver);
          root.removeEventListener('pointerout', onPointerOut);
          root.removeEventListener('pointerleave', onRootLeave);
          root.removeEventListener('pointerenter', onRootEnter);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          root.removeEventListener('focusin', onFocusIn);
          document.removeEventListener('pointerdown', onDocDown, true);
          openTile = null; openItems = null; snap = null; pressTile = null;
          if (off) off();
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['t'] = {
    letter: 'T',
    name: 'Peek',
    tagline: 'Six tiles at rest; the list under a tile exists only while you hold it.',
    drive: 'Press and hold a tile, slide down the list that opens, and let go on the one you want — or just tap a tile: a mode tile switches mode, a parameter tile steps to its next value. Hovering a tile for a moment opens the same list and leaves it open. On the keyboard, press Down to open it, Up/Down to walk it, Left/Right to jump to the next tile\'s list, Enter to keep and Escape to put it back.',
    cost: { clicks: 3, keys: 19 },
    why: [
      'It assumes you already know roughly which of the three groups you want, and that you change chart far less often than you look at one. Under that assumption a permanently visible row of nine chart buttons is paying rent every second of every session for a decision taken once. So the row is gone: six tiles stand at rest instead of twenty-two, and the list of charts only exists while your finger is on the tile it belongs to.',
      'What it buys, besides the space, is looking before choosing. Nothing is committed while the list is open — sliding over an option redraws the panel underneath with that option applied, and only releasing keeps it. Let go somewhere else, drift away, or press Escape, and everything goes back to how it was. That is a thing the shipped row cannot do at all: there, every trial run is a real change you then have to undo by hand.',
      'The cost is discoverability, and it is a real cost, not a quibble. A control whose menu is invisible has to teach you that the menu is there; the three dots under each tile and the drive line above are the whole of that teaching, and neither is proof. Someone who never holds and never hovers long enough gets a mode switcher and a value stepper, and never learns that six of the nine charts exist. The shipped row is ugly and loud, but nobody has ever failed to find a chart on it.',
      'The second cost is that the chooser stops telling you the whole truth about itself. It shows the current mode and the current three parameter values, but the four charts inside a mode are only ever visible while the list is open — the small glyph under the open mode tile is a reminder that you are on Storage, not a list you can scan. If the panel underneath were ever missing or slow, this chooser would leave you guessing.',
    ],
    changed: [
      'Twenty-two controls at rest become six: three mode tiles and three parameter tiles, on one row about 310 px wide, roughly 58 px tall instead of 262 px.',
      'The nine chart buttons and the split six-plus-three row are gone entirely. Charts live in the list under their mode tile, four/three/two of them, so no row limit is ever reached and there is nothing left to overflow onto a second line.',
      'A press has two meanings that the shipped row does not distinguish: a tap does the cheap thing (switch mode, step a value) and a hold opens the list. The three parameter rows of radio buttons become three tiles you either tap through or hold open.',
      'Choosing became reversible. Moving over an option applies it live to the result panel, and only releasing on it commits; Escape or leaving restores the state from the moment the list opened.',
      'The keyboard gained a menubar: with a list open, Left and Right move to the neighbouring tile\'s list instead of leaving the menu, which is where most of the keystroke saving over the baseline comes from.',
    ],
    source: 'iOS Peek and Pop / Haptic Touch, where a press previews and only a release commits; Android\'s long-press app shortcuts, where the shortcut menu is invisible until held; and the Windows split button, where a tap does the default action and holding (or the arrow) opens the list. The live preview while the list is open is the peek half of Peek and Pop.',
    link: {
      title: 'Apple Human Interface Guidelines — Context menus',
      url: 'https://developer.apple.com/design/human-interface-guidelines/context-menus',
    },
  };
})();
