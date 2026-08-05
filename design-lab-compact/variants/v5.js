/* ============================================================================
   VARIANT 5 — "Bevel"
   The sober engineer's column. Braun-flat: hairlines, no shadows, no radii,
   words everywhere, and ONE cut corner (bottom-left, 12 px) as the signature —
   on the column and on the calculate band, nowhere else. Yellow is spent
   exactly once at rest: the 6 px edge of that band. Choosing happens in
   NATIVE <select>s — the OS supplies the picker, the keyboard behaviour and
   the screen-reader plumbing for free — plus two ‹ › steppers that walk the
   four period bookmarks in order (the ETM drives its hourly charts the same
   way). Focus is the GOV.UK yellow/black construction, demonstrated on every
   control class in the column.

   Files: variants/v5.js + variants/v5.css. Everything scoped to
   [data-var="v5"]; nothing outside these two files is touched.
   ============================================================================ */
(function () {
  'use strict';

  const PERIODS = ['year', 'summer', 'winter', 'day'];
  const NOTE_REST = 'showing last calculated result';

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v5'] = {
    mount: function (root, ctx) {
      const LAB = ctx.LAB;
      const st0 = ctx.state;

      /* ------------------------------------------------------------ build -- */

      const modesHtml = LAB.MODES.map(function (m) {
        const on = m.id === st0.mode;
        return '<button type="button" role="tab" class="bv-mode' + (on ? ' is-on' : '') + '"' +
          ' data-mode="' + m.id + '" aria-selected="' + on + '" tabindex="' + (on ? '0' : '-1') + '">' +
          LAB.esc(m.label) + '</button>';
      }).join('');

      /* All nine charts in ONE native select, grouped per mode — the OS picker
         replaces two rows of buttons, and optgroup gives the grouping words. */
      const chartOptions = LAB.MODES.map(function (m) {
        return '<optgroup label="' + LAB.esc(m.label) + '">' +
          LAB.chartsOf(m.id).map(function (c) {
            return '<option value="' + c.id + '">' + LAB.esc(c.label) + '</option>';
          }).join('') + '</optgroup>';
      }).join('');

      function optionsOf(paramId) {
        return LAB.param(paramId).options.map(function (o) {
          return '<option value="' + o.id + '">' + LAB.esc(o.label) + '</option>';
        }).join('');
      }

      root.innerHTML =
        '<header class="bv-top">' +
          '<div class="bv-modes" role="tablist" aria-label="Mode">' + modesHtml + '</div>' +
          '<span class="bv-logohold"><img class="bv-logo" src="assets/lux-logo.svg" alt="LUX"></span>' +
        '</header>' +

        '<div class="bv-charthead">' +
          '<h2 class="bv-title">—</h2>' +
          '<button type="button" class="bv-info" aria-label="About this chart"' +
            ' aria-expanded="false" aria-controls="v5-pop">' + LAB.icon('info', 16) + '</button>' +
          '<select class="bv-select bv-select--chart" aria-label="Chart">' + chartOptions + '</select>' +
          '<div class="bv-pop" id="v5-pop" hidden>' +
            '<p class="bv-pop__name"></p>' +
            '<p class="bv-pop__blurb"></p>' +
          '</div>' +
        '</div>' +

        '<div class="bv-period">' +
          '<select class="bv-select bv-select--period" aria-label="Period">' + optionsOf('period') + '</select>' +
          '<button type="button" class="bv-step" data-step="-1" aria-label="Previous period">&lsaquo;</button>' +
          '<button type="button" class="bv-step" data-step="1" aria-label="Next period">&rsaquo;</button>' +
          '<select class="bv-select bv-select--carrier" aria-label="Carrier">' + optionsOf('carrier') + '</select>' +
          '<select class="bv-select bv-select--res" aria-label="Resolution">' + optionsOf('resolution') + '</select>' +
        '</div>' +

        '<div class="bv-result"></div>' +

        '<p class="bv-showing"><span class="bv-showing__key">Showing</span>' +
          '<span class="bv-showing__txt"></span></p>' +

        '<div class="bv-kpis"></div>' +

        '<button type="button" class="bv-calc">' +
          '<span class="bv-calc__label">Calculate year</span>' +
          '<span class="bv-calc__note">' + NOTE_REST + '</span>' +
        '</button>' +
        '<span class="bv-live" aria-live="polite"></span>';

      const titleEl = root.querySelector('.bv-title');
      const infoBtn = root.querySelector('.bv-info');
      const popEl = root.querySelector('.bv-pop');
      const popName = root.querySelector('.bv-pop__name');
      const popBlurb = root.querySelector('.bv-pop__blurb');
      const chartSel = root.querySelector('.bv-select--chart');
      const periodSel = root.querySelector('.bv-select--period');
      const carrierSel = root.querySelector('.bv-select--carrier');
      const resSel = root.querySelector('.bv-select--res');
      const prevBtn = root.querySelector('.bv-step[data-step="-1"]');
      const nextBtn = root.querySelector('.bv-step[data-step="1"]');
      const resultEl = root.querySelector('.bv-result');
      const showTxt = root.querySelector('.bv-showing__txt');
      const kpisEl = root.querySelector('.bv-kpis');
      const calcBtn = root.querySelector('.bv-calc');
      const noteEl = root.querySelector('.bv-calc__note');
      const liveEl = root.querySelector('.bv-live');

      /* ------------------------------------------------------------ paint -- */

      function kpisHtml(state) {
        const f = LAB.factorOf(state);
        return (LAB.KPIS[state.mode] || LAB.KPIS.energy).map(function (k) {
          const v = k.scale ? k.base * f : k.base;
          const dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="bv-kpi">' +
            '<span class="bv-kpi__label">' + LAB.esc(k.label) + '</span>' +
            '<span class="bv-kpi__delta">' + LAB.esc(k.delta) + '</span>' +
            '<span class="bv-kpi__value">' + LAB.num(v, dec) +
              '<span class="bv-kpi__unit">' + LAB.esc(k.unit) + '</span></span>' +
            '</div>';
        }).join('');
      }

      function paint(state) {
        [].forEach.call(root.querySelectorAll('.bv-mode'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        const chart = LAB.chart(state.chart);
        titleEl.textContent = chart.label;
        popName.textContent = chart.label + ' — ' + LAB.mode(chart.mode).label;
        popBlurb.textContent = chart.blurb;
        chartSel.value = state.chart;
        periodSel.value = state.period;
        carrierSel.value = state.carrier;
        resSel.value = state.resolution;
        /* The shared result surface draws the chart with its working axis
           hover; head and KPI tiles are hidden by scoped CSS, the legend
           stays. Marked after every repaint so the numbers panel measures
           THIS chart's top. */
        LAB.paintResult(resultEl, state);
        const holder = resultEl.querySelector('.res__chart');
        if (holder) holder.setAttribute('data-main-chart', '');
        showTxt.textContent = LAB.label(state);
        kpisEl.innerHTML = kpisHtml(state);
      }

      /* ----------------------------------------------------------- wiring -- */

      function togglePop(open) {
        popEl.hidden = !open;
        infoBtn.setAttribute('aria-expanded', String(open));
      }

      let calcTimer = 0;
      function calculate() {
        clearTimeout(calcTimer);
        calcBtn.classList.add('is-done');
        noteEl.innerHTML = LAB.icon('check', 12) + ' calculated just now';
        liveEl.textContent = 'Year calculated — the results below are fresh.';
        calcTimer = setTimeout(function () {
          calcBtn.classList.remove('is-done');
          noteEl.textContent = NOTE_REST;
        }, 1800);
      }

      function onClick(e) {
        const mode = e.target.closest('.bv-mode');
        if (mode) { ctx.set({ mode: mode.dataset.mode }); return; }
        const step = e.target.closest('.bv-step');
        if (step) {
          const i = PERIODS.indexOf(ctx.state.period);
          const j = ((i < 0 ? 0 : i) + Number(step.dataset.step) + PERIODS.length) % PERIODS.length;
          ctx.set({ period: PERIODS[j] });
          return;
        }
        if (e.target.closest('.bv-info')) { togglePop(popEl.hidden); return; }
        if (e.target.closest('.bv-calc')) { calculate(); }
      }

      /* change bubbles, so all four selects ride one root listener. */
      function onChange(e) {
        const el = e.target;
        if (el === chartSel) ctx.set({ chart: el.value });
        else if (el === periodSel) ctx.set({ period: el.value });
        else if (el === carrierSel) ctx.set({ carrier: el.value });
        else if (el === resSel) ctx.set({ resolution: el.value });
      }

      /* Roving tabindex in the mode row: one tab stop, arrows move and pick. */
      function onKeydown(e) {
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
        const btn = e.target.closest('.bv-mode');
        if (!btn) return;
        const row = [].slice.call(root.querySelectorAll('.bv-mode'));
        const i = row.indexOf(btn);
        const next = row[(i + (e.key === 'ArrowRight' ? 1 : row.length - 1)) % row.length];
        if (next) { next.focus(); next.click(); }
        e.preventDefault();
      }

      function onDocDown(e) {
        if (popEl.hidden) return;
        if (popEl.contains(e.target) || infoBtn.contains(e.target)) return;
        togglePop(false);
      }
      function onDocKey(e) {
        if (e.key === 'Escape' && !popEl.hidden) { togglePop(false); infoBtn.focus(); }
      }

      root.addEventListener('click', onClick);
      root.addEventListener('change', onChange);
      root.addEventListener('keydown', onKeydown);
      document.addEventListener('pointerdown', onDocDown, true);
      document.addEventListener('keydown', onDocKey);

      LAB.tip.attach(infoBtn, 'About this chart');
      LAB.tip.attach(prevBtn, 'Previous period');
      LAB.tip.attach(nextBtn, 'Next period');

      const off = ctx.on(paint);
      /* One set does two jobs: the tall chart (viewBox 400x260, paired with
         the scoped aspect-ratio rule) and the first paint via the notify. */
      ctx.set({ chartH: 260 });

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('change', onChange);
          root.removeEventListener('keydown', onKeydown);
          document.removeEventListener('pointerdown', onDocDown, true);
          document.removeEventListener('keydown', onDocKey);
          LAB.tip.detach(infoBtn);
          LAB.tip.detach(prevBtn);
          LAB.tip.detach(nextBtn);
          clearTimeout(calcTimer);
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v5'] = {
    num: '5',
    name: 'Bevel',
    tagline: 'The Braun-flat engineer’s column: hairlines, native selects, one cut corner, and yellow spent on exactly one edge.',
    drive: 'Read top to bottom. Pick a mode word, pick any of the nine charts from the dropdown next to the title, then set period, carrier and resolution in one row of native selects — the OS renders every picker. ‹ and › step through the four periods in order. The flat band at the bottom is the calculate act.',
    period: 'A native select holds Year / Summer week / Winter week / Day, and two ‹ › steppers walk the same four bookmarks in order — no free window, no brush, all of it keyboard-native for the cost of 30 pixels.',
    cost: { clicks: 6, keys: 12 },
    why: [
      'The bet is Rams’ tenth principle: as little design as possible. No shadows, no rounded corners, no filled surfaces except the one active mode word — hairlines carry all the structure, and the single 12 px cut corner (column and calculate band, bottom-left) is the whole signature. If every other variant spends pixels on chrome, this one spends them on the chart: it starts about 115 px down, against roughly 420 in the baseline.',
      'The choosing is deliberately boring. A native select costs 26 px of height for nine charts, and the operating system supplies the picker, the type-ahead, the arrow keys and the screen-reader plumbing — code this lab never has to write or maintain. The Energy Transition Model drives its hourly charts with exactly such a plain select, which is evidence the sober tool survives contact with real energy modellers.',
      'The period is where earlier rounds overspent: a brush is lovely but costs height, wiring and an ARIA slider layer. Here the four bookmarks are a select plus two steppers, so stepping year → summer → winter for a comparison is one click per step, and the whole period mechanism fits in the same 30 px row as carrier and resolution.',
      'Focus is the GOV.UK construction — yellow fill with a black underline on buttons, yellow outline with a black inset on the selects — demonstrated here on every control class in the column. It is the one focus recipe with a decade of public-sector accessibility audits behind it, and it is visible in both themes without depending on hue.',
    ],
    changed: [
      'Everything above the chart is now three hairline rows totalling about 105 px: mode words plus logo, chart title plus a native chart select, and one row holding period, carrier and resolution. The chart top moves from ~420 px to ~115 px.',
      'All nine charts moved into ONE native select with an optgroup per mode — the OS option list replaces two rows of chart buttons.',
      'The period presets became a native select plus two ‹ › steppers that cycle the four bookmarks; resolution stays manual, in words, in the same row.',
      'The six KPI tiles became six hairline ledger rows with tabular numerals, always visible below the legend; the grey compute banner became a flat "Calculate year" band with a 6 px yellow left edge — the column’s only yellow at rest — and the same cut corner as the column.',
      'Focus restyled from the teal outline to the GOV.UK yellow/black construction on every control.',
    ],
    source: 'Dieter Rams’ Braun instrument panels (flat surfaces, hairline divisions, one accent); the GOV.UK Design System focus state; the Energy Transition Model’s hourly-chart date select — a plain native select as the period control in a shipping energy model.',
    link: { title: 'ETM — DateSelect.ts, the native select behind the hourly charts', url: 'https://github.com/quintel/etmodel/blob/master/app/javascript/charts/HourlyBase/DateSelect.ts' },
  };
})();
