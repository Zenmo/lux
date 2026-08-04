/* ============================================================================
   MECHANISM Q — "Scan": browsing and choosing come apart.

   The bet: the reader who is stuck cannot NAME the chart they want. They would
   know it on sight. Every other mechanism in this round — and the shipped row —
   answers that reader with a list of names and asks them to commit to one.
   Scan answers it with the charts themselves.

   So nothing is hidden. All nine chart icons stand in one flat row of nine, and
   the ten parameter values stand in a second row under it; there is no door, no
   overlay, no drawer, and no second click anywhere in the mechanism. What the
   row adds is that POINTING at an icon is no longer inert:

     - move the pointer onto an icon and, after a 90 ms dwell, the result panel
       underneath redraws with that choice applied. Nothing is committed. Sweep
       the row and you have read all nine charts in one gesture.
     - take the pointer off the block and it snaps back to what is really
       selected. Every trial run undoes itself.
     - walk the row with the arrow keys and the same thing happens per keystroke.
     - CLICK, or press Enter, and only then does the preview become the
       selection.

   The act is therefore "scan, then commit", where the baseline has only
   "commit". Selected and previewed are two different marks and neither is a
   hue: the committed icon carries a ring and a solid bar under it, the
   previewed one lifts off the surface and carries a dashed bar, and a quiet
   line under the rows says which one is only being looked at.

   Mode is not a control here. Picking a chart already fixes its mode
   (LAB.reconcile does it), so the three mode tabs would only be a second way to
   say the same thing; the mode shows up in the result panel's own heading.

   Everything it draws lives under [data-mech="q"] and every rule in q-scan.css
   is behind that same selector. It adds no listener to `document` or `window`
   at all — every handler below is on `root`, which the lab throws away — so
   there is nothing this mechanism can leak into the other ten.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* ---------------------------------------------------------------- the dwell */
  /* "Preview on pointer movement" is a thrash machine unless it is guarded, and
     a preview here is not cheap: every one of them rebuilds the whole result
     panel — nine key figures, up to three 168-point series, a fresh SVG. Two
     guards, and they are different in kind:

       1. EVENT-LEVEL. Only `pointerover` is listened to, and only when it lands
          on a different button than the one already showing. Pointer movement
          INSIDE a button — across its <svg>, across its padding — produces no
          work at all, so the cost is per button crossed, never per pixel.
       2. TIME-LEVEL. A crossed button only arms a timer; the preview is applied
          90 ms later, and every newly crossed button restarts it. Sweeping the
          nine fast therefore repaints ONCE, at the icon you stop on, instead of
          nine times; sweeping slowly repaints each, which is the gesture the
          mechanism is for.

     90 ms is chosen against the tooltip, not against the frame rate: the shared
     tooltip waits 300 ms before it shows the word. At 90 ms the CHART arrives
     first and the word second, which is the whole bet of this mechanism — you
     are meant to read the picture, not the label.

     Keystrokes skip the timer entirely. An arrow press is already one discrete,
     deliberate event, so debouncing it would only add lag. */
  const DWELL_MS = 90;

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['q'] = {
    mount: function (root, ctx) {
      /* ------------------------------------------------------------ the markup */

      root.innerHTML =
        '<div class="q__band q__band--chart" role="radiogroup" aria-label="Chart" data-key="chart"></div>' +
        '<div class="q__band q__band--params">' +
        LAB.PARAMS.map(function (p, i) {
          return (i ? '<span class="q__sep" aria-hidden="true"></span>' : '') +
            '<div class="q__grp" role="radiogroup" aria-label="' + LAB.esc(p.label) +
            '" data-key="' + LAB.esc(p.id) + '"></div>';
        }).join('') +
        '</div>' +
        '<p class="q__status" data-on="no" role="status"></p>';

      const chartBand = root.querySelector('.q__band--chart');
      const status = root.querySelector('.q__status');

      /* --------------------------------------------------------- the 19 buttons */

      const groups = [];

      function makeBtn(group, id, labelText, iconName, small) {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'q__btn' + (small ? ' q__btn--sm' : '');
        b.dataset.key = group.key;
        b.dataset.id = id;
        b.setAttribute('role', 'radio');
        b.setAttribute('aria-checked', 'false');
        b.setAttribute('aria-label', labelText);       // the real word, for the keyboard
        b.tabIndex = -1;                               // roving: one Tab stop per group
        b.innerHTML = LAB.icon(iconName, small ? 18 : 20);
        LAB.tip.attach(b, labelText);                  // never the native `title`
        group.el.appendChild(b);
        group.buttons.push(b);
        return b;
      }

      /* All nine, flat, in the model's own order — no six-plus-three split and
         no mode grouping, because the point being tested is whether nine icons
         fit on one line where nine words do not. */
      const chartGroup = { key: 'chart', el: chartBand, buttons: [], focusId: null };
      groups.push(chartGroup);
      LAB.CHARTS.forEach(function (c) { makeBtn(chartGroup, c.id, c.label, c.icon, false); });

      LAB.PARAMS.forEach(function (p) {
        const g = {
          key: p.id,
          el: root.querySelector('.q__grp[data-key="' + p.id + '"]'),
          buttons: [],
          focusId: null,
        };
        groups.push(g);
        p.options.forEach(function (o) {
          /* "Day" is both a period and a resolution, so the word on the tooltip
             carries its group with it — the icons are different, the words are
             not. */
          makeBtn(g, o.id, p.label + ': ' + o.label, o.icon, true);
        });
      });

      function groupOf(key) {
        for (let i = 0; i < groups.length; i++) if (groups[i].key === key) return groups[i];
        return null;
      }
      function labelOf(key, id) {
        return key === 'chart' ? LAB.chart(id).label : LAB.option(key, id).label;
      }

      /* -------------------------------------------------------- selected vs peek */
      /* `committed` is the truth, and it is the ONLY thing the ring is painted
         from. ctx.state is not: during a preview ctx.state deliberately holds
         something the reader has not chosen, and painting the ring from it would
         make the two marks say the same thing. */

      let committed = ctx.state;
      let peek = null;              // {key, id} being previewed, or null
      let dwell = 0;                // the arming timer
      let armed = null;             // {key, id} the timer is waiting on
      let lastInput = 'pointer';    // only decides the wording of the status line

      groups.forEach(function (g) { g.focusId = committed[g.key]; });

      function applyPeek(key, id) {
        if (peek && peek.key === key && peek.id === id) return;
        peek = { key: key, id: id };
        const patch = Object.assign({}, committed);
        patch[key] = id;
        ctx.set(patch);                       // repaints the panel; changes nothing real
      }

      function clearPeek() {
        clearTimeout(dwell); dwell = 0; armed = null;
        if (!peek) return;
        peek = null;
        ctx.set(Object.assign({}, committed));   // snap back to what is selected
      }

      function commit(key, id) {
        clearTimeout(dwell); dwell = 0; armed = null;
        peek = null;
        const patch = Object.assign({}, committed);
        patch[key] = id;
        committed = LAB.reconcile(committed, patch);
        ctx.set(patch);
      }

      /* ---------------------------------------------------------------- painting */
      /* Runs after every ctx.set, ours included. It only ever moves classes,
         aria and tabIndex — it never rebuilds a button, so a preview cannot drop
         the focus that is driving it. */

      function paint() {
        groups.forEach(function (g) {
          g.buttons.forEach(function (b) {
            const on = committed[g.key] === b.dataset.id;
            const pk = !!peek && peek.key === g.key && peek.id === b.dataset.id;
            b.classList.toggle('is-on', on);
            b.classList.toggle('is-peek', pk);
            b.setAttribute('aria-checked', String(on));
            b.tabIndex = b.dataset.id === g.focusId ? 0 : -1;
          });
        });
        if (peek) {
          status.dataset.on = 'yes';
          status.textContent = 'Previewing ' + labelOf(peek.key, peek.id) + ' — ' +
            (lastInput === 'key' ? 'press Enter to keep' : 'click to keep');
        } else {
          status.dataset.on = 'no';
          status.textContent = '';
        }
      }

      /* ----------------------------------------------------------------- pointer */

      function onOver(e) {
        const b = e.target.closest ? e.target.closest('.q__btn') : null;
        if (!b) return;
        const key = b.dataset.key, id = b.dataset.id;
        lastInput = 'pointer';

        /* Pointing at what is already selected is not a preview — it is a way
           back to it, and it must cancel whatever else was being shown. */
        if (committed[key] === id) { clearPeek(); return; }
        if (peek && peek.key === key && peek.id === id) return;   // already showing
        if (armed && armed.key === key && armed.id === id) return; // still arming
        clearTimeout(dwell);
        armed = { key: key, id: id };
        dwell = setTimeout(function () {
          dwell = 0; armed = null;
          applyPeek(key, id);
        }, DWELL_MS);
      }

      /* Only leaving the whole block restores. Crossing the 4 px gap between two
         icons must not flicker the panel back and forth, so the gaps keep the
         last preview alive. */
      function onLeave() { clearPeek(); }

      /* ------------------------------------------------------------------- click */
      /* Enter and Space on a focused button arrive here too, as a click with
         detail === 0 — so there is exactly one commit path, for both hands. */

      function onClick(e) {
        const b = e.target.closest('.q__btn');
        if (!b) return;
        lastInput = e.detail === 0 ? 'key' : 'pointer';
        const g = groupOf(b.dataset.key);
        if (g) g.focusId = b.dataset.id;
        commit(b.dataset.key, b.dataset.id);
      }

      /* ---------------------------------------------------------------- keyboard */

      function onKey(e) {
        if (e.metaKey || e.ctrlKey || e.altKey) return;
        if (e.key === 'Escape') {
          if (!peek) return;
          lastInput = 'key';
          const key = peek.key;
          clearPeek();
          /* Escape puts the focus back too, not only the panel: leaving the
             cursor parked on a value that is no longer previewed and never was
             selected is how a keyboard user loses their place. */
          const from = e.target.closest ? e.target.closest('.q__btn') : null;
          const g = from && from.dataset.key === key ? groupOf(key) : null;
          if (g) {
            g.focusId = committed[key];
            for (let n = 0; n < g.buttons.length; n++) {
              if (g.buttons[n].dataset.id === committed[key]) { g.buttons[n].focus(); break; }
            }
            paint();
          }
          LAB.tip.hide();
          e.preventDefault();
          return;
        }
        const b = e.target.closest ? e.target.closest('.q__btn') : null;
        if (!b) return;
        const g = groupOf(b.dataset.key);
        if (!g) return;

        /* Enter and Space are handled here rather than left to the browser's own
           button activation, and preventDefault() then stops the click that
           would otherwise follow — so there is exactly one commit per press, and
           the keyboard path does not depend on a default that a synthetic key
           event does not always produce. */
        if (e.key === 'Enter' || e.key === ' ' || e.key === 'Spacebar') {
          lastInput = 'key';
          g.focusId = b.dataset.id;
          commit(b.dataset.key, b.dataset.id);
          e.preventDefault();
          return;
        }

        const i = g.buttons.indexOf(b);
        let j;
        if (e.key === 'ArrowRight' || e.key === 'ArrowDown') j = i + 1;
        else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') j = i - 1;
        else if (e.key === 'Home') j = 0;
        else if (e.key === 'End') j = g.buttons.length - 1;
        else return;
        j = (j + g.buttons.length) % g.buttons.length;

        lastInput = 'key';
        const next = g.buttons[j];
        g.focusId = next.dataset.id;
        next.focus();
        /* The arrow moves and previews; it does not choose. That is the one
           place this mechanism differs from the shipped tablist, where every
           arrow press is a real change. */
        if (committed[g.key] === next.dataset.id) clearPeek();
        else applyPeek(g.key, next.dataset.id);
        paint();
        e.preventDefault();
      }

      function onFocusIn(e) {
        const b = e.target.closest ? e.target.closest('.q__btn') : null;
        if (!b) return;
        const g = groupOf(b.dataset.key);
        if (!g || g.focusId === b.dataset.id) return;
        g.focusId = b.dataset.id;
        paint();
      }

      /* Tabbing out of the block is leaving it, exactly like taking the pointer
         away: the preview goes back. */
      function onFocusOut(e) {
        if (e.relatedTarget && root.contains(e.relatedTarget)) return;
        clearPeek();
      }

      root.addEventListener('pointerover', onOver);
      root.addEventListener('pointerleave', onLeave);
      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      root.addEventListener('focusin', onFocusIn);
      root.addEventListener('focusout', onFocusOut);

      const off = ctx.on(paint);
      paint();

      return {
        destroy: function () {
          clearTimeout(dwell); dwell = 0; armed = null;
          /* The lab re-renders on a theme switch, on A and on N, and it does it
             by destroying every mechanism and mounting it again from the state
             it finds. Torn down mid-preview, that state would be the preview —
             so hitting T while pointing at an icon would silently choose it.
             Put the selection back first; nothing that was only looked at
             survives this mechanism's own death. */
          if (peek) { peek = null; ctx.set(Object.assign({}, committed)); }
          root.removeEventListener('pointerover', onOver);
          root.removeEventListener('pointerleave', onLeave);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          root.removeEventListener('focusin', onFocusIn);
          root.removeEventListener('focusout', onFocusOut);
          groups.forEach(function (g) {
            g.buttons.forEach(function (b) { LAB.tip.detach(b); });
            g.buttons.length = 0;
          });
          peek = null; armed = null;
          if (off) off();
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['q'] = {
    letter: 'Q',
    name: 'Scan',
    tagline: 'All nine charts stand open; pointing at one shows it, clicking keeps it.',
    drive: 'Move the pointer across the icons — the panel below redraws with each one as you pass it, and snaps back when you leave. Click the one you want to keep it. On the keyboard, Tab into a row, walk it with the arrow keys (the panel follows), press Enter to keep and Escape to put it back.',
    /* Counted in the browser, not estimated. Clicks: Storage, winter, heat — three,
       because everything is already on screen and nothing has to be opened first.
       Keys, from a cold keyboard: 8 Tabs to reach the chart row (picker, five
       tools, the why button, then the row), then ArrowRight ×2 + Enter, Tab +
       ArrowRight ×2 + Enter, Tab + ArrowRight + Enter. The three Enters are the
       price of scanning: the arrows only look. */
    cost: { clicks: 3, keys: 18 },
    why: [
      'It bets that the reader who is stuck cannot name the chart they want but would recognise it instantly. The shipped row answers that reader with nine nouns; this one answers with nine charts. Sweeping the row takes about two seconds and shows every one of them drawn with the current period and carrier — not a thumbnail, not an illustration, the real panel. Nothing has to be undone afterwards, because nothing was chosen.',
      'That is also why nothing is hidden here. Every other icon mechanism in this round buys space by putting eight of the nine charts behind a door; this one keeps all nine on screen and pays for it in density. Nine icons plus ten parameter values is nineteen controls at rest — more than the twelve the numbers panel asks for, and only three fewer than the shipped block\'s twenty-two. The saving is height, not count: 103 px measured against the baseline\'s 258, one row of nine instead of a row of six plus an indented row of three.',
      'The honest downside is that the preview is invisible until you move, and does nothing at all on a touch screen. A reader who clicks straight from the icon they think they want never learns that pointing would have shown it first, so for them this is exactly the baseline with icons — no better, and with a tooltip in the way of the word. On a phone or a tablet that is not a risk, it is the guaranteed outcome: there is no hover, so there is no scan, only the row.',
      'The second cost is real work. Every preview rebuilds the whole result panel, and here the panel is a hand-drawn stand-in that costs a millisecond. Wired to the shipped model, a chart that takes 300 ms to arrive would turn a sweep into a queue of stale repaints, and the 90 ms dwell would have to grow — at which point the "two seconds for all nine" claim stops being true. This mechanism is only as fast as the thing it previews.',
    ],
    changed: [
      'All nine chart choices are visible at rest, in one flat row of nine icons. The six-plus-three split is gone, and so are the three mode tabs — picking a chart already fixes its mode, so a second control for it would only be a second way to say the same thing.',
      'Pointing does something. Passing an icon redraws the result panel with that choice applied and moving away puts it back, so trying a chart is free. On the baseline every trial is a real change you then undo by hand.',
      'Selected and previewed are marked differently and neither mark is a hue: the committed icon has a ring and a solid bar beneath it, the previewed one lifts off the surface and has a dashed bar, and a quiet line under the rows says what is only being looked at.',
      'The arrow keys walk a row and preview as they go without choosing; Enter keeps, Escape puts back. The shipped rows commit on every arrow press, so a keyboard user there cannot look before deciding.',
      'Twenty-two word controls in 258 px become nineteen icon controls in 103 px (both measured off the live page) — the same choices, 40 % of the height, and no second row of leftovers.',
    ],
    source: 'Hover-scrub preview: macOS Finder cover flow and Quick Look, YouTube\'s hover preview on a thumbnail, and Photoshop\'s blend-mode list, which applies the mode you are pointing at to the document and only keeps it if you click. The scan-then-commit split is the same one a menu makes between highlighting an item and choosing it.',
    link: {
      title: 'MediaWiki — Page Previews, the hover preview on every Wikipedia link',
      url: 'https://www.mediawiki.org/wiki/Page_Previews',
    },
  };
})();
