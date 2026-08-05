/* ============================================================================
   VARIANT 0 — "Now": the whole right column as it ships today, ported to the
   round-3 module shape. The baseline. Without it "leave it alone" cannot win,
   and every height in the numbers panel is measured against this card.

   The four blocks, transcribed from the shipped component
   (frontend/src/lib/components/ResultsPanel.svelte):

     1. the teal tab band — three MODE buttons in words; the active tab takes
        the fill of the row under it and visually merges with it
     2. the grey banner that IS the compute button (A-47: "the banner is the
        button"), with a ghost "reset all" beside it
     3. the control card: a pill band with the ACTIVE MODE's chart buttons in
        words (the strip wraps when the words need it — the shipped panel
        relabels this strip per mode and jumps to slot 0, exactly what the
        lab's reconcile does), and under it three labeled segment rows
        Period / Carrier / Resolution, in words
     4. the white result surface: title + ⓘ, the key figures behind ONE toggle
        that starts CLOSED (the shipped `kpiOpen = $state(false)`), the chart,
        the legend — drawn by LAB.paintResult and then augmented in place

   NO LOGO, on purpose: today's column carries none. The logo rule in
   CONTRACT.md binds the ten new variants; keeping this card bare preserves
   the contrast that rule creates. Said again in META.why.

   Honest deviations from the shipped pixels, all named in META.changed:
   the ⓘ and the key-figures toggle are lifted to the 24 px floor; the ⓘ
   glyph is the house info icon, not a Georgia italic. The chart takes the
   app's real 380 px canvas height.

   Scope: everything lives under [data-var="now"]; all CSS in 0-now.css behind
   that same prefix. This file writes nothing outside its own root.
   ============================================================================ */
(function () {
  'use strict';

  const NOTE_DEFAULT = 'The numbers below are from the last run.';
  const NOTE_DONE = 'Year calculated — the numbers below are up to date.';

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['now'] = {
    mount: function (root, ctx) {
      const LAB = ctx.LAB;
      const popId = 'now0-infopop-' + ctx.id;
      const kpisId = 'now0-kpis-' + ctx.id;

      /* Local presentation state — not on ctx.state, because neither exists in
         the model: whether the key figures stand open (shipped default: closed)
         and whether the ⓘ popover stands open (shipped default: closed). */
      let kpisOpen = false;
      let infoOpen = false;
      let lastMode = null;              // rebuild the chart band only when the mode moves
      let ctaTimer = 0;

      /* ---- markup helpers ------------------------------------------------ */

      function segHtml(items, currentId, groupLabel) {
        return '<div class="now0__seg" role="tablist" aria-label="' + LAB.esc(groupLabel) + '">' +
          items.map(function (it) {
            const on = it.id === currentId;
            return '<button type="button" role="tab" class="now0__seg-btn' + (on ? ' is-on' : '') + '"' +
              ' data-pick="' + LAB.esc(it.id) + '" aria-selected="' + on + '" tabindex="' + (on ? '0' : '-1') + '">' +
              LAB.esc(it.label) + '</button>';
          }).join('') + '</div>';
      }

      /* ---- the static column (blocks 1–3 + the result container) --------- */

      const st = ctx.state;
      root.innerHTML =
        '<div class="now0__tabbar" role="tablist" aria-label="Result group">' +
        LAB.MODES.map(function (m) {
          const on = m.id === st.mode;
          return '<button type="button" role="tab" class="now0__tab' + (on ? ' is-on' : '') + '"' +
            ' data-mode="' + m.id + '" aria-selected="' + on + '" tabindex="' + (on ? '0' : '-1') + '">' +
            LAB.esc(m.label) + '</button>';
        }).join('') +
        '</div>' +

        /* The banner IS the button (A-47), the ghost reset beside it. */
        '<div class="now0__ctarow">' +
        '<button type="button" class="now0__cta">' +
        '<span class="now0__cta-mark" aria-hidden="true">' + LAB.icon('play', 22) + '</span>' +
        '<span class="now0__cta-text">Click here to compute a year' +
        '<span class="now0__cta-note">' + NOTE_DEFAULT + '</span></span>' +
        '</button>' +
        '<button type="button" class="now0__reset">reset all</button>' +
        '</div>' +

        '<div class="now0__card">' +
        '<div class="now0__band" data-group="chart"></div>' +
        '<div class="now0__radios">' +
        LAB.PARAMS.map(function (p) {
          return '<div class="now0__radiorow" data-group="' + p.id + '">' +
            '<span class="now0__radiolabel">' + LAB.esc(p.label) + '</span>' +
            segHtml(p.options, st[p.id], p.label) +
            '</div>';
        }).join('') +
        '</div></div>' +

        '<div class="now0__result"></div>';

      const bandEl = root.querySelector('.now0__band');
      const resEl = root.querySelector('.now0__result');

      /* ---- block 4: paint + augment -------------------------------------- */
      /* paintResult owns the surface (head, KPI grid, chart with its axis
         hover, legend) and is safe to call on every change. The augment step
         puts today's chrome back each time: the ⓘ at the title, the stub
         popover, the key-figures toggle, and the data-main-chart mark the
         numbers panel measures. */

      function augment(state) {
        const chart = LAB.chart(state.chart);
        const head = resEl.querySelector('.res__head');

        const ib = document.createElement('button');
        ib.type = 'button';
        ib.className = 'now0__info-btn';
        ib.setAttribute('aria-label', 'About this chart');
        ib.setAttribute('aria-expanded', String(infoOpen));
        ib.setAttribute('aria-controls', popId);
        ib.innerHTML = LAB.icon('info', 16);
        head.appendChild(ib);
        LAB.tip.attach(ib, 'About this chart');

        /* The stub popover, in flow so it can never poke past 440 px. It also
           carries the current selection in one plain sentence — the "Showing"
           cargo, in the place today's ⓘ popover already owns. */
        const pop = document.createElement('div');
        pop.className = 'now0__infopop';
        pop.id = popId;
        pop.hidden = !infoOpen;
        pop.innerHTML = '<b>' + LAB.esc(chart.label) + '</b> — ' + LAB.esc(chart.blurb) +
          '<br>Now showing: ' + LAB.esc(LAB.label(state));
        head.insertAdjacentElement('afterend', pop);

        /* The key figures behind ONE toggle, closed by default — the shipped
           kpiOpen starts false. Words + a turning chevron + aria-expanded:
           never colour alone. */
        const kp = resEl.querySelector('.res__kpis');
        kp.id = kpisId;
        const tg = document.createElement('button');
        tg.type = 'button';
        tg.className = 'now0__kpitoggle';
        tg.setAttribute('aria-expanded', String(kpisOpen));
        tg.setAttribute('aria-controls', kpisId);
        tg.innerHTML = LAB.icon('chevron', 12) +
          '<span>' + (kpisOpen ? 'Hide the key figures' : 'Show the key figures') + '</span>';
        kp.parentNode.insertBefore(tg, kp);
        resEl.classList.toggle('is-kpis-open', kpisOpen);

        resEl.querySelector('.res__chart').setAttribute('data-main-chart', '');
      }

      function paintRes(state) {
        LAB.paintResult(resEl, state);
        augment(state);
      }

      /* ---- repaint on every notification --------------------------------- */

      function paint(state) {
        [].forEach.call(root.querySelectorAll('.now0__tab'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        /* The chart strip belongs to the active mode, as in the shipped panel;
           rebuilt only when the mode moves, so arrowing through charts never
           destroys the button that holds focus. */
        if (state.mode !== lastMode) {
          bandEl.innerHTML = segHtml(LAB.chartsOf(state.mode), state.chart, 'Chart');
          lastMode = state.mode;
        } else {
          [].forEach.call(bandEl.querySelectorAll('button[data-pick]'), function (b) {
            const on = b.dataset.pick === state.chart;
            b.classList.toggle('is-on', on);
            b.setAttribute('aria-selected', String(on));
            b.tabIndex = on ? 0 : -1;
          });
        }
        [].forEach.call(root.querySelectorAll('.now0__radiorow'), function (row) {
          const key = row.dataset.group;
          [].forEach.call(row.querySelectorAll('button[data-pick]'), function (b) {
            const on = b.dataset.pick === state[key];
            b.classList.toggle('is-on', on);
            b.setAttribute('aria-selected', String(on));
            b.tabIndex = on ? 0 : -1;
          });
        });
        paintRes(state);
      }

      /* ---- the mock compute act ------------------------------------------ */
      /* Nothing computes in the lab; the click shows a short confirmation and
         puts the words back — enough to make the run semantics visible. */

      function flashComputed() {
        const note = root.querySelector('.now0__cta-note');
        const mark = root.querySelector('.now0__cta-mark');
        const cta = root.querySelector('.now0__cta');
        clearTimeout(ctaTimer);
        note.textContent = NOTE_DONE;
        mark.innerHTML = LAB.icon('check', 22);
        cta.classList.add('is-done');
        ctaTimer = setTimeout(function () {
          note.textContent = NOTE_DEFAULT;
          mark.innerHTML = LAB.icon('play', 22);
          cta.classList.remove('is-done');
        }, 1800);
      }

      /* ---- events (all delegated, so repainted buttons keep working) ------ */

      function onClick(e) {
        const mb = e.target.closest('button[data-mode]');
        if (mb) { ctx.set({ mode: mb.dataset.mode }); return; }
        const pb = e.target.closest('button[data-pick]');
        if (pb) {
          const patch = {};
          patch[pb.closest('[data-group]').dataset.group] = pb.dataset.pick;
          ctx.set(patch);
          return;
        }
        if (e.target.closest('.now0__cta')) { flashComputed(); return; }
        if (e.target.closest('.now0__reset')) {
          ctx.set({
            mode: LAB.DEFAULT.mode, chart: LAB.DEFAULT.chart,
            period: LAB.DEFAULT.period, carrier: LAB.DEFAULT.carrier, resolution: LAB.DEFAULT.resolution,
          });
          return;
        }
        const ibtn = e.target.closest('.now0__info-btn');
        if (ibtn) {
          infoOpen = !infoOpen;
          ibtn.setAttribute('aria-expanded', String(infoOpen));
          const pop = resEl.querySelector('.now0__infopop');
          if (pop) pop.hidden = !infoOpen;
          return;
        }
        const kt = e.target.closest('.now0__kpitoggle');
        if (kt) {
          kpisOpen = !kpisOpen;
          kt.setAttribute('aria-expanded', String(kpisOpen));
          const word = kt.querySelector('span');
          if (word) word.textContent = kpisOpen ? 'Hide the key figures' : 'Show the key figures';
          resEl.classList.toggle('is-kpis-open', kpisOpen);
        }
      }

      /* Arrow keys inside one row, the way a tablist behaves: focus moves AND
         selects, so the errand needs no Enter. Wraps at the ends. */
      function onKey(e) {
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
        const btn = e.target.closest('.now0__seg-btn, .now0__tab');
        if (!btn) return;
        const row = [].slice.call(btn.parentElement.querySelectorAll('button'));
        const i = row.indexOf(btn);
        if (i < 0) return;
        const next = row[(i + (e.key === 'ArrowRight' ? 1 : row.length - 1)) % row.length];
        if (next) { next.focus(); next.click(); }
        e.preventDefault();
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);

      /* The shipped chart canvas is 380 px tall (H.main in ResultsPanel);
         the baseline takes the real height, so the ~910 px of today is what
         the numbers panel shows. Set BEFORE subscribing, so it fires no
         paint of ours. */
      ctx.set({ chartH: 380 });
      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          clearTimeout(ctaTimer);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          if (off) off();
          const ib = root.querySelector('.now0__info-btn');
          if (ib && LAB.tip) LAB.tip.detach(ib);
          root.innerHTML = '';
        },
      };
    },
  };

  /* ---- meta ---------------------------------------------------------------
     The errand, walked through this file's own wiring — from the default
     (Energy / Profiles / Year / Electricity / Hour) to Storage, winter week,
     heat.
     CLICKS (3): Storage in the chart band → Winter week in the Period row →
     Heat in the Carrier row. Everything already stands open.
     KEYS (11), cold keyboard, first Tab landing on this column: Tab to the
     mode tabs (1), Tab to the compute banner (2), Tab to reset (3), Tab to
     the chart band on Profiles (4), ArrowRight to Grid (5), ArrowRight to
     Storage (6), Tab to Period on Year (7), ArrowRight to Summer week (8),
     ArrowRight to Winter week (9), Tab to Carrier on Electricity (10),
     ArrowRight to Heat (11). Arrows select as they move, so no Enter.
     ------------------------------------------------------------------------ */
  window.LAB_META = window.LAB_META || {};
  window.LAB_META['now'] = {
    num: '0',
    name: 'Now',
    tagline: 'The column as it ships today, ported unchanged: the measuring stick the ten variants must beat.',
    drive: 'Click a word — every choice already stands open. The grey banner is the compute button, reset sits beside it, and the key figures hide behind one toggle above the chart.',
    period: 'Four preset buttons in a labeled row — the way it is today.',
    cost: { clicks: 3, keys: 11 },
    why: [
      'It is here so that "leave it alone" can win. Rounds 1 and 2 kept a live baseline for exactly this reason, and round 3 needs one more than ever: every number in the numbers panel — the 720 px ceiling, the 240 px chart line — is an argument against THIS card, so this card has to stand on the page and be measured, not remembered.',
      'It shows what today\'s column actually spends. Four stacked blocks come before the chart: the mode band, the compute banner, the chart strip and three parameter rows — about twenty controls standing open — so the plot starts far below the fold line the brief asks for, and the key figures are hidden behind a toggle not because they are secondary but because the column above them already used the room.',
      'There is deliberately no logo on this card. Today\'s column carries none — the logo lives in the app\'s header, outside the 440 px rail — and the logo rule in the contract binds the ten NEW variants. Keeping the baseline bare shows exactly the contrast that rule was written to create.',
      'It is not a pixel clone, and the differences are declared: two controls were lifted to the 24 px floor. Everything else — words on every control, the banner-as-button, the closed key figures, the per-mode chart strip, the 380 px chart canvas — is the shipped behaviour, transcribed.',
    ],
    changed: [
      'Nothing by design. The four blocks are today\'s: the teal mode tabs whose active tab merges with the grey banner under it, the banner-as-compute-button with the ghost "reset all", the choice card with the chart strip and three labeled rows, the white result surface with ⓘ, closed key figures, chart and legend.',
      'The chart strip shows the active mode\'s charts and relabels on a mode switch, jumping to that mode\'s first chart — the shipped panel\'s own behaviour (selectMode ends at slot 0). All nine charts stay reachable through the three mode tabs.',
      'The chart takes the shipped 380 px canvas height (H.main), so the column measures what today really costs.',
      'The ⓘ button and the key-figures toggle were lifted from today\'s 22 px to the 24 px floor, and the ⓘ glyph is the house info icon instead of the app\'s Georgia italic "i" — the contract allows only the three house typefaces.',
    ],
    source: 'The LUX2 results panel as it ships (frontend/src/lib/components/ResultsPanel.svelte): kpiOpen starts false, the banner is the run button since A-47 with the ghost discard beside it, the mode tabs relabel the chart strip, H.main = 380 px. Styling values transcribed from round 1\'s styles/now.css against the live tokens.',
    link: { title: 'the shipped column', url: '' },
  };
})();
