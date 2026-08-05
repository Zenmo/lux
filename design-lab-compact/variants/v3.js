/* ============================================================================
   VARIANT 3 — "Bookmarks"

   The year strip at the top IS the period picker; the four old presets are
   what they secretly always were — bookmarks into one model year — so they
   render as three 24 px flags pinned at their real days (winter = day 20-27,
   the single day = 46, summer = 190-197) plus a Year button on the left.
   Click a flag = that preset. Click-drag on the strip = any free window
   (LAB.navDayAt); a bare click frames one day. The band on the strip always
   shows where you are, and one line of words under it says the same thing.

   Column, top to bottom:
     (1) 32 px header: logo left, three mode words right
     (2) 52 px year ribbon (LAB.navSvg h:44) with the flags on it
         + 20 px window-in-words line
     (3) 28 px chart head: title, i, Chart-menu (all nine, icon + word),
         step label in words (automatic: year->day, weeks->hour, day->quarter;
         override menu behind it)
     (4) the chart, top around 140 px, chartH 260; legend under it
     (5) carrier chips in words
     (6) six key-figure rows, own build from LAB.KPIS
     (7) the grey compute band as a button, teal accent

   Everything lives inside `root`; destroy() removes the two root listeners,
   the one document listener, the timer, and the DOM.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* The three flags, pinned at the centre of the window each preset covers. */
  const FLAGS = [
    { id: 'winter', letter: 'W', word: 'Winter week', day: 23.5 },
    { id: 'day', letter: 'D', word: 'Day (12 February)', day: 46.5 },
    { id: 'summer', letter: 'S', word: 'Summer week', day: 193.5 },
  ];
  const STEP_WORD = { quarter: 'Quarter hour', hour: 'Hour', day: 'Day' };
  const CARRIER_PHRASE = { elec: 'for electricity', heat: 'for heat', all: 'for all carriers' };

  /* Grafana's rule: the bucket follows the window. A year in days, a week in
     hours, a day in quarters. */
  function stepFor(span) { return span > 45 ? 'day' : span > 2.5 ? 'hour' : 'quarter'; }
  function spanOf(state) { const w = LAB.winOf(state); return w.d1 - w.d0; }

  /* Day-of-year -> % across the ribbon. Mirrors navSvg's own geometry
     (viewBox 400, plot 6..394, preserveAspectRatio none, stretched to fit). */
  function flagLeft(day) {
    return (((6 + (day / 365) * 388) / 400) * 100).toFixed(2) + '%';
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v3'] = {
    mount: function (root, ctx) {
      const esc = LAB.esc;
      let autoStep = true;       /* step follows the window until overridden */
      let calcTimer = 0;
      let drag = null;
      let openPop = null;        /* { name, btn, el } */

      /* ------------------------------------------------------------ build */

      const modeTabs = LAB.MODES.map(function (m) {
        return '<button type="button" role="tab" class="v3-tab" data-mode="' + m.id + '"' +
          ' data-rove="mode" aria-selected="false" tabindex="-1">' + esc(m.label) + '</button>';
      }).join('');

      const flags = FLAGS.map(function (f) {
        return '<button type="button" class="v3-flag" data-period="' + f.id + '" data-rove="period"' +
          ' aria-pressed="false" aria-label="' + esc(f.word) + '" tabindex="-1"' +
          ' style="left:' + flagLeft(f.day) + '">' + f.letter + '</button>';
      }).join('');

      const chartMenu = LAB.MODES.map(function (m) {
        return '<div class="v3-pop__group" role="presentation">' + esc(m.label) + '</div>' +
          LAB.chartsOf(m.id).map(function (c) {
            return '<button type="button" role="menuitemradio" data-chart="' + c.id + '"' +
              ' aria-checked="false" tabindex="-1">' +
              '<span class="v3-pop__ic" aria-hidden="true">' + LAB.icon(c.icon, 16) + '</span>' +
              '<span class="v3-pop__word">' + esc(c.label) + '</span>' +
              '<span class="v3-pop__check" aria-hidden="true">' + LAB.icon('check', 14) + '</span></button>';
          }).join('');
      }).join('');

      const stepItems = [{ id: 'auto', word: 'Auto — step follows the window' }]
        .concat(LAB.param('resolution').options.map(function (o) { return { id: o.id, word: o.label }; }));
      const stepMenu = stepItems.map(function (o) {
        return '<button type="button" role="menuitemradio" data-step="' + o.id + '"' +
          ' aria-checked="false" tabindex="-1">' +
          '<span class="v3-pop__word">' + esc(o.word) + '</span>' +
          '<span class="v3-pop__check" aria-hidden="true">' + LAB.icon('check', 14) + '</span></button>';
      }).join('');

      const chips = LAB.param('carrier').options.map(function (o) {
        return '<button type="button" class="v3-chip" role="radio" data-carrier="' + o.id + '"' +
          ' data-rove="carrier" aria-checked="false" tabindex="-1">' +
          '<span class="v3-chip__check" aria-hidden="true">' + LAB.icon('check', 12) + '</span>' +
          esc(o.label) + '</button>';
      }).join('');

      root.innerHTML =
        '<header class="v3-top">' +
        '<span class="v3-logo"><img src="assets/lux-logo.svg" alt="LUX"></span>' +
        '<div class="v3-tabs" role="tablist" aria-label="Mode">' + modeTabs + '</div>' +
        '</header>' +
        '<div class="v3-ribbon">' +
        '<button type="button" class="v3-year" data-period="year" data-rove="period"' +
        ' aria-pressed="false" tabindex="0">Year</button>' +
        '<div class="v3-lintwrap">' +
        '<div class="v3-lint" aria-hidden="true"></div>' +
        '<div class="v3-slide" role="slider" tabindex="0"' +
        ' aria-label="Time window — drag to frame any part of the year, arrows slide it a day"' +
        ' aria-valuemin="0" aria-valuemax="365" aria-valuenow="0"></div>' +
        flags +
        '</div></div>' +
        '<p class="v3-showing" data-showing></p>' +
        '<div class="v3-charthead">' +
        '<h2 class="v3-title" data-title></h2>' +
        '<button type="button" class="v3-info" data-open="info" aria-expanded="false"' +
        ' aria-label="About this chart">' + LAB.icon('info', 15) + '</button>' +
        '<span class="v3-gap"></span>' +
        '<button type="button" class="v3-mbtn" data-open="charts" aria-haspopup="menu"' +
        ' aria-expanded="false">Chart ' + LAB.icon('chevron', 12) + '</button>' +
        '<button type="button" class="v3-mbtn" data-open="step" aria-haspopup="menu" aria-expanded="false">' +
        '<span class="v3-vh">Step: </span><span data-steplabel></span> ' + LAB.icon('chevron', 12) + '</button>' +
        '</div>' +
        '<div class="v3-pop" data-pop="charts" role="menu" aria-label="All nine charts" hidden>' + chartMenu + '</div>' +
        '<div class="v3-pop" data-pop="step" role="menu" aria-label="Step override" hidden>' + stepMenu + '</div>' +
        '<div class="v3-pop v3-pop--info" data-pop="info" role="note" hidden>' +
        '<p class="v3-pop__note" data-info-blurb></p>' +
        '<p class="v3-pop__note" data-info-sentence></p>' +
        '<p class="v3-pop__note v3-pop__note--faint">The curve is a deterministic stand-in, not a computed result. ' +
        'Drag the year strip to frame any window; the flags are the old presets, pinned at their real days.</p>' +
        '</div>' +
        '<div class="v3-chart" data-main-chart></div>' +
        '<div class="v3-carriers" role="radiogroup" aria-label="Carrier">' + chips + '</div>' +
        '<div class="v3-kpis" data-kpis></div>' +
        '<button type="button" class="v3-calc">' +
        '<span class="v3-calc__ic" aria-hidden="true">' + LAB.icon('play', 18) + '</span>' +
        '<span class="v3-calc__word" aria-live="polite">Calculate year — showing last calculated result</span>' +
        '</button>';

      const lint = root.querySelector('.v3-lint');
      const slide = root.querySelector('.v3-slide');
      const chartEl = root.querySelector('.v3-chart');
      const showingEl = root.querySelector('[data-showing]');
      const titleEl = root.querySelector('[data-title]');
      const stepLabelEl = root.querySelector('[data-steplabel]');
      const kpisEl = root.querySelector('[data-kpis]');
      const infoBlurb = root.querySelector('[data-info-blurb]');
      const infoSentence = root.querySelector('[data-info-sentence]');

      /* The flags carry only a letter, so the word is one moment away. */
      FLAGS.forEach(function (f) {
        const el = root.querySelector('.v3-flag[data-period="' + f.id + '"]');
        if (el && LAB.tip) LAB.tip.attach(el, f.word);
      });
      if (LAB.tip) LAB.tip.attach(root.querySelector('.v3-info'), 'About this chart');

      /* --------------------------------------------------------- popovers */

      function popEl(name) { return root.querySelector('[data-pop="' + name + '"]'); }
      function closePop(refocus) {
        if (!openPop) return;
        openPop.el.hidden = true;
        openPop.btn.setAttribute('aria-expanded', 'false');
        if (refocus) openPop.btn.focus();
        openPop = null;
      }
      function togglePop(name, btn) {
        if (openPop && openPop.name === name) { closePop(true); return; }
        closePop(false);
        const el = popEl(name);
        if (!el) return;
        /* btn.offsetParent is the column root (position: relative). */
        el.style.top = (btn.offsetTop + btn.offsetHeight + 4) + 'px';
        if (name === 'info') { el.style.left = '10px'; el.style.right = 'auto'; }
        else { el.style.right = '10px'; el.style.left = 'auto'; }
        el.hidden = false;
        btn.setAttribute('aria-expanded', 'true');
        openPop = { name: name, btn: btn, el: el };
        if (el.getAttribute('role') === 'menu') {
          const item = el.querySelector('[aria-checked="true"]') || el.querySelector('button');
          if (item) item.focus();
        }
      }
      /* Outside click closes. The anchor buttons and the pop itself are
         exempt, so a click on the same anchor toggles instead of
         close-then-reopen (pointerdown runs before click). */
      function onDocDown(e) {
        if (!openPop) return;
        const t = e.target;
        if (t && t.closest && root.contains(t) && (t.closest('.v3-pop') || t.closest('[data-open]'))) return;
        closePop(false);
      }
      document.addEventListener('pointerdown', onDocDown, true);

      /* ---------------------------------------------------- state changes */

      function setWin(a, b) {
        const patch = { win: { d0: a, d1: b } };
        if (autoStep) patch.resolution = stepFor(Math.max(0.75, b - a));
        ctx.set(patch);
      }
      function pickPreset(p) {
        const w = LAB.PRESET_WINDOWS[p] || LAB.PRESET_WINDOWS.year;
        const patch = { period: p };
        if (autoStep) patch.resolution = stepFor(w.d1 - w.d0);
        ctx.set(patch);
      }
      function pickStep(s) {
        if (s === 'auto') { autoStep = true; ctx.set({ resolution: stepFor(spanOf(ctx.state)) }); }
        else { autoStep = false; ctx.set({ resolution: s }); }
      }
      /* The run semantics are a mock: a click briefly confirms, nothing more. */
      function runCalc(btn) {
        clearTimeout(calcTimer);
        btn.classList.add('is-done');
        btn.querySelector('.v3-calc__ic').innerHTML = LAB.icon('check', 18);
        btn.querySelector('.v3-calc__word').textContent = 'Calculated — results are current';
        calcTimer = setTimeout(function () {
          btn.classList.remove('is-done');
          btn.querySelector('.v3-calc__ic').innerHTML = LAB.icon('play', 18);
          btn.querySelector('.v3-calc__word').textContent = 'Calculate year — showing last calculated result';
        }, 1600);
      }

      /* ----------------------------------------------------------- events */

      function onClick(e) {
        const t = e.target;
        if (!t || !t.closest) return;
        const mode = t.closest('button[data-mode]');
        if (mode) { ctx.set({ mode: mode.dataset.mode }); return; }
        const per = t.closest('button[data-period]');
        if (per) { pickPreset(per.dataset.period); return; }
        const car = t.closest('button[data-carrier]');
        if (car) { ctx.set({ carrier: car.dataset.carrier }); return; }
        const ch = t.closest('button[data-chart]');
        if (ch) { ctx.set({ chart: ch.dataset.chart }); closePop(true); return; }
        const st = t.closest('button[data-step]');
        if (st) { pickStep(st.dataset.step); closePop(true); return; }
        const op = t.closest('button[data-open]');
        if (op) { togglePop(op.dataset.open, op); return; }
        const calc = t.closest('.v3-calc');
        if (calc) runCalc(calc);
      }

      function menuKey(e, pop) {
        if (e.key === 'Tab') { e.preventDefault(); closePop(true); return; }
        const items = [].slice.call(pop.querySelectorAll('button'));
        if (!items.length) return;
        const i = items.indexOf(document.activeElement);
        let n = null;
        if (e.key === 'ArrowDown') n = items[(i + 1) % items.length];
        else if (e.key === 'ArrowUp') n = items[(i - 1 + items.length) % items.length];
        else if (e.key === 'Home') n = items[0];
        else if (e.key === 'End') n = items[items.length - 1];
        if (!n) return;
        e.preventDefault();
        n.focus();
      }

      /* One keydown for the column: Escape closes a popover, arrows rove
         inside the menus, and arrows in any [data-rove] group move focus AND
         select — the tablist behaviour the baseline already had. */
      function onKey(e) {
        if (e.key === 'Escape') { if (openPop) { e.preventDefault(); closePop(true); } return; }
        const pop = e.target.closest ? e.target.closest('.v3-pop') : null;
        if (pop) { menuKey(e, pop); return; }
        const t = e.target.closest ? e.target.closest('[data-rove]') : null;
        if (!t) return;
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight' && e.key !== 'Home' && e.key !== 'End') return;
        const g = [].slice.call(root.querySelectorAll('[data-rove="' + t.dataset.rove + '"]'));
        const i = g.indexOf(t);
        let n;
        if (e.key === 'Home') n = g[0];
        else if (e.key === 'End') n = g[g.length - 1];
        else n = g[(i + (e.key === 'ArrowRight' ? 1 : g.length - 1)) % g.length];
        if (!n || n === t) return;
        e.preventDefault();
        n.focus();
        n.click();
      }

      /* ------------------------------------------------ the ribbon brush */
      /* The svg is redrawn on every paint, so it is re-queried per event. */

      function svgEl() { return lint.querySelector('.nav__svg'); }
      function onDown(e) {
        if (e.button !== undefined && e.button !== 0) return;
        const svg = svgEl();
        if (!svg) return;
        drag = { x0: e.clientX, day0: LAB.navDayAt(svg, e.clientX), moved: false };
        try { slide.setPointerCapture(e.pointerId); } catch (err) { /* fine without capture */ }
        e.preventDefault();
      }
      function onMove(e) {
        if (!drag) return;
        const svg = svgEl();
        if (!svg) return;
        if (!drag.moved && Math.abs(e.clientX - drag.x0) < 4) return;
        drag.moved = true;
        const d = LAB.navDayAt(svg, e.clientX);
        setWin(Math.min(drag.day0, d), Math.max(drag.day0, d));
      }
      function onUp(e) {
        if (!drag) return;
        const svg = svgEl();
        /* A bare click frames the day under the pointer. A click that lands on
           day 46 becomes the Day preset through reconcile, exactly as the flag. */
        if (svg && !drag.moved && e.type === 'pointerup') {
          const day = Math.max(0, Math.min(364, Math.floor(LAB.navDayAt(svg, e.clientX))));
          setWin(day, day + 1);
        }
        drag = null;
      }
      slide.addEventListener('pointerdown', onDown);
      slide.addEventListener('pointermove', onMove);
      slide.addEventListener('pointerup', onUp);
      slide.addEventListener('pointercancel', onUp);

      /* The keyboard path over the same brush: the window slides whole.
         Arrows = 1 day, PgUp/PgDn = 7, Home/End = the year's edges. The four
         presets are ordinary buttons besides, so nothing depends on this. */
      function onSlideKey(e) {
        const w = LAB.winOf(ctx.state);
        const span = w.d1 - w.d0;
        let delta = null;
        if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') delta = -1;
        else if (e.key === 'ArrowRight' || e.key === 'ArrowUp') delta = 1;
        else if (e.key === 'PageDown') delta = -7;
        else if (e.key === 'PageUp') delta = 7;
        else if (e.key === 'Home') delta = -w.d0;
        else if (e.key === 'End') delta = 365 - w.d1;
        if (delta === null) return;
        e.preventDefault();
        if (!delta) return;
        const d0 = Math.max(0, Math.min(365 - span, w.d0 + delta));
        setWin(d0, d0 + span);
      }
      slide.addEventListener('keydown', onSlideKey);

      /* ------------------------------------------------------------ paint */

      function paint(state) {
        const w = LAB.winOf(state);
        const chart = LAB.chart(state.chart);

        lint.innerHTML = LAB.navSvg(state, { h: 44 });
        slide.setAttribute('aria-valuenow', String(Math.round(w.d0)));
        slide.setAttribute('aria-valuetext',
          LAB.windowLabel(w) + ' — ' + Math.round(w.d1 - w.d0) + ' of 365 days');

        /* Roving tabindex per group; on a free window the Year button holds
           the period group's tab stop. */
        const activePreset = state.win ? null : state.period;
        [].forEach.call(root.querySelectorAll('button[data-period]'), function (b) {
          const on = b.dataset.period === activePreset;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          b.tabIndex = on || (!activePreset && b.dataset.period === 'year') ? 0 : -1;
        });
        [].forEach.call(root.querySelectorAll('button[data-mode]'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        [].forEach.call(root.querySelectorAll('button[data-carrier]'), function (b) {
          const on = b.dataset.carrier === state.carrier;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        [].forEach.call(root.querySelectorAll('button[data-chart]'), function (b) {
          b.setAttribute('aria-checked', String(b.dataset.chart === state.chart));
        });
        const stepOn = autoStep ? 'auto' : state.resolution;
        [].forEach.call(root.querySelectorAll('button[data-step]'), function (b) {
          b.setAttribute('aria-checked', String(b.dataset.step === stepOn));
        });

        showingEl.textContent = 'Showing ' + chart.label + ' ' + LAB.windowLabel(w) + ', ' +
          (CARRIER_PHRASE[state.carrier] || '') + '.';
        titleEl.textContent = chart.label;
        stepLabelEl.textContent = STEP_WORD[state.resolution] + (autoStep ? ' · auto' : '');
        infoBlurb.textContent = chart.label + ' — ' + chart.blurb;
        infoSentence.textContent = LAB.label(state);

        const f = LAB.factorOf(state);
        kpisEl.innerHTML = (LAB.KPIS[state.mode] || []).map(function (k) {
          const v = k.scale ? k.base * f : k.base;
          const dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v3-kpi">' +
            '<span class="v3-kpi__label">' + esc(k.label) + '</span>' +
            '<span class="v3-kpi__val">' + LAB.num(v, dec) +
            '<span class="v3-kpi__unit">' + esc(k.unit) + '</span></span>' +
            '<span class="v3-kpi__delta">' + esc(k.delta) + '</span></div>';
        }).join('');

        /* The whole result surface, hover wiring included; an open reading
           survives the repaint through paintResult's own snapshot. */
        LAB.paintResult(chartEl, state);
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      const off = ctx.on(paint);
      /* One initial set, one notify, one paint: the tall chart, and the step
         synced to whatever window the card wakes up with (auto rule). */
      ctx.set({ chartH: 260, resolution: stepFor(spanOf(ctx.state)) });

      return {
        destroy: function () {
          clearTimeout(calcTimer);
          document.removeEventListener('pointerdown', onDocDown, true);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          if (off) off();
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v3'] = {
    num: '3', name: 'Bookmarks',
    tagline: 'The year strip at the top is the period picker itself; the old presets are flags pinned on it.',
    drive: 'Drag across the year strip to frame any window, or click a day to look at just that day; ' +
      'the W, S and D flags and the Year button are the four old presets, pinned where they always lived. ' +
      'All nine charts sit under the Chart menu (icon and word), the time step under its own menu, ' +
      'carriers as word chips below the chart. The grey band at the bottom is the compute button.',
    period: 'The window is the control: the strip shows the whole model year with the current window as a band, ' +
      'click-drag frames any stretch, a bare click frames one day, and the three flags plus Year are one-click ' +
      'bookmarks back to the presets (a dragged window that lands on a preset becomes that preset). The step ' +
      'follows the window — a year per day, weeks per hour, a day per quarter — with a manual override in the ' +
      'step menu, and the current window is always spelled out in words under the strip. With the keyboard, ' +
      'arrows slide the window a day at a time (PgUp/PgDn a week, Home/End to the year edges); the flags are ' +
      'plain buttons, so the presets never depend on the brush.',
    cost: { clicks: 4, keys: 20 },
    why: [
      'Four preset buttons and a hidden zoom are the same object wearing two costumes: a window on one model ' +
      'year. This variant makes that one object the control. The strip is both the display of where you are ' +
      'and the handle for going somewhere else, and the presets shrink to what they honestly are — three ' +
      'bookmarks pinned to the days they always pointed at (winter is simply day 20 to 27).',
      'Compactness follows from the merge rather than from squeezing: the header, the strip and one line of ' +
      'words cost about 105 px together, so the chart tops out around 140 px from the column top — a third of ' +
      'today\'s 420. The six KPI tiles become six one-line rows below the chart, because a number you compare ' +
      'against five neighbours wants a column, not a grid of cards.',
      'Resolution stops being a question the reader must answer before seeing anything: the bucket follows the ' +
      'window (Grafana\'s rule — year per day, a week per hour, a day per quarter), the active step is always ' +
      'printed in words next to the chart title, and a manual override sits one menu away. Choices moved; none ' +
      'disappeared.',
      'The cut corner is the one piece of decoration, and it is load-bearing: the flags read as bookmarks ' +
      'because their top-right corner is clipped, and the column carries the same 10 px cut as its signature — ' +
      'two elements, one motif, everything else square. The keystroke count is honest about the trade: menus ' +
      'are cheap in clicks (4) and mid-priced in tab stops (20, counted from entering the column).',
    ],
    changed: [
      'The four period buttons became a year strip you drag on, with three 24 px flag buttons (W, S, D) pinned at their real days plus a Year button on the left; the band and a words line always say where you are.',
      'Resolution became automatic behind a words-first step label (year→day, week→hour, day→quarter) with an override menu; before, it was a three-way radio that always stood open.',
      'The nine chart buttons moved into one Chart menu with icon and word, grouped by mode; the modes stayed as three word tabs in the 32 px header.',
      'The six KPI tiles became six one-line rows under the chart; header, strip and chart head together cost about 135 px, so the chart top moved from about 420 px to about 140.',
      'One pointed corner (10 px cut, top right) on the column and on the flags — the corner language reopened on 5 August, spent on exactly two elements.',
    ],
    source: 'The navigator strip under every zoomable ECharts or Highcharts chart (dataZoom), Grafana\'s auto ' +
      'interval rule for the step, and today\'s LUX column for the grey compute banner and the teal accent.',
    link: { title: 'ECharts — dataZoom slider, the navigator strip this ribbon borrows', url: 'https://echarts.apache.org/en/option.html#dataZoom-slider' },
  };
})();
