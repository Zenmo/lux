/* ============================================================================
   VARIANT 10 — "Poster": the brand maximum, tamed.

   Round 1's "H Blocks" was loud everywhere; a poster works because it is loud
   exactly once. One display headline (the active chart title, HolonBLOCK2CAPS,
   white on the black brand band), black carrying every structure line, teal
   spent only on the active state, yellow doing ONE thing: the base bar that is
   the calculate act. Corners square, everywhere. Words, not icons — a poster
   is typographic.

   Column order: brand band (logo + headline + the i-affordance) / three mode
   tabs / chart chips of the active mode + "More" with all nine / the chart at
   chartH 260 with its legend / four period preset buttons / carriers plus the
   auto-resolution word / the selection in words / six key-figure rows / the
   yellow CALCULATE YEAR bar.

   Everything lives inside root; CSS is scoped to [data-var="v10"] in v10.css.
   ============================================================================ */
(function () {
  'use strict';

  var RES_WORD = { quarter: 'per quarter hour', hour: 'per hour', day: 'per day' };

  /* Grafana's interval rule: the bucket follows the window. A year in daily
     steps, a week in hours, a day in quarter hours. */
  function autoResFor(LAB, state) {
    var w = LAB.winOf(state);
    var span = w.d1 - w.d0;
    if (span >= 60) return 'day';
    if (span > 2.5) return 'hour';
    return 'quarter';
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v10'] = {
    mount: function (root, ctx) {
      var LAB = ctx.LAB;
      var resAuto = true;          /* resolution follows the window until overridden */
      var chipsMode = null;        /* which mode the chip row was last built for */
      var calcTimer = 0;

      var infoId = 'lab-' + ctx.id + '-info';
      var menuId = 'lab-' + ctx.id + '-menu';

      root.innerHTML =
        '<header class="v10-head">' +
        '<img class="v10-logo" src="assets/lux-logo.svg" alt="LUX">' +
        '<button type="button" class="v10-title" aria-expanded="false" aria-controls="' + infoId + '">' +
        '<span class="v10-title-word"></span>' +
        '<span class="v10-title-i" aria-hidden="true">' + LAB.icon('info', 14) + '</span>' +
        '</button>' +
        '</header>' +
        '<div class="v10-info" id="' + infoId + '" role="note" hidden></div>' +
        '<div class="v10-modes" role="tablist" aria-label="Mode" data-rove>' +
        LAB.MODES.map(function (m) {
          return '<button type="button" role="tab" class="v10-mode" data-act="1" data-mode="' + m.id + '"' +
            ' aria-selected="false" tabindex="-1">' + LAB.esc(m.label) + '</button>';
        }).join('') +
        '</div>' +
        '<div class="v10-chiprow" data-rove>' +
        '<div class="v10-chipset" role="group" aria-label="Chart"></div>' +
        '<button type="button" class="v10-more" aria-haspopup="menu" aria-expanded="false"' +
        ' aria-controls="' + menuId + '" tabindex="-1">More ' + LAB.icon('chevron', 12) + '</button>' +
        '<div class="v10-menu" id="' + menuId + '" role="menu" aria-label="All nine charts" hidden></div>' +
        '</div>' +
        '<div class="v10-chart" data-main-chart></div>' +
        '<div class="v10-period" role="radiogroup" aria-label="Period" data-rove>' +
        LAB.param('period').options.map(function (o) {
          return '<button type="button" role="radio" class="v10-per" data-act="1" data-period="' + o.id + '"' +
            ' aria-checked="false" tabindex="-1">' + LAB.esc(o.label) + '</button>';
        }).join('') +
        '</div>' +
        '<div class="v10-carrow">' +
        '<div class="v10-carrier" role="radiogroup" aria-label="Carrier" data-rove>' +
        LAB.param('carrier').options.map(function (o) {
          return '<button type="button" role="radio" class="v10-car" data-act="1" data-carrier="' + o.id + '"' +
            ' aria-checked="false" tabindex="-1">' + LAB.esc(o.label) + '</button>';
        }).join('') +
        '</div>' +
        '<button type="button" class="v10-res"></button>' +
        '</div>' +
        '<p class="v10-status">' +
        '<span class="v10-status-k">Showing</span> ' +
        '<span class="v10-status-w"></span> ' +
        '<span class="v10-status-h">Double-click the chart to jump back to the full year.</span>' +
        '</p>' +
        '<div class="v10-figures"></div>' +
        '<button type="button" class="v10-calc">' +
        '<span class="v10-calc-main">Calculate year</span>' +
        '<span class="v10-calc-sub">Showing last calculated result</span>' +
        '</button>' +
        '<span class="v10-live" aria-live="polite"></span>';

      var titleBtn = root.querySelector('.v10-title');
      var titleWord = root.querySelector('.v10-title-word');
      var infoPop = root.querySelector('.v10-info');
      var modeRow = root.querySelector('.v10-modes');
      var chipset = root.querySelector('.v10-chipset');
      var moreBtn = root.querySelector('.v10-more');
      var menu = root.querySelector('.v10-menu');
      var chartBox = root.querySelector('.v10-chart');
      var periodRow = root.querySelector('.v10-period');
      var carrierRow = root.querySelector('.v10-carrier');
      var resBtn = root.querySelector('.v10-res');
      var statusW = root.querySelector('.v10-status-w');
      var figures = root.querySelector('.v10-figures');
      var calcBtn = root.querySelector('.v10-calc');
      var calcMain = root.querySelector('.v10-calc-main');
      var calcSub = root.querySelector('.v10-calc-sub');
      var live = root.querySelector('.v10-live');

      LAB.tip.attach(titleBtn, 'About this chart');

      /* -------------------------------------------------------------- paint */

      function toggleRow(row, attr, onId, aria) {
        var any = null;
        [].forEach.call(row.querySelectorAll('button[data-' + attr + ']'), function (b) {
          var on = b.dataset[attr] === onId;
          b.classList.toggle('is-on', on);
          b.setAttribute(aria, String(on));
          b.tabIndex = on ? 0 : -1;
          if (on) any = b;
        });
        return any;
      }

      function paint(state) {
        var chart = LAB.chart(state.chart);

        titleWord.textContent = chart.label;
        titleBtn.setAttribute('aria-label', 'About this chart: ' + chart.label);

        toggleRow(modeRow, 'mode', state.mode, 'aria-selected');

        if (chipsMode !== state.mode) {
          chipsMode = state.mode;
          chipset.innerHTML = LAB.chartsOf(state.mode).map(function (c) {
            return '<button type="button" class="v10-chip" data-act="1" data-chart="' + c.id + '"' +
              ' aria-pressed="false" tabindex="-1">' + LAB.esc(c.label) + '</button>';
          }).join('');
        }
        toggleRow(chipset, 'chart', state.chart, 'aria-pressed');

        LAB.paintResult(chartBox, state);

        /* A free window lights no preset; the row then keeps Year as its
           keyboard entry point so it never falls out of the tab order. */
        var lit = toggleRow(periodRow, 'period', state.win ? '__none__' : state.period, 'aria-checked');
        if (!lit) periodRow.querySelector('button[data-period="year"]').tabIndex = 0;

        toggleRow(carrierRow, 'carrier', state.carrier, 'aria-checked');

        var word = RES_WORD[state.resolution] || RES_WORD.hour;
        resBtn.textContent = resAuto ? 'Auto · ' + word : word;
        resBtn.setAttribute('aria-label', 'Resolution: ' + (resAuto ? 'automatic, ' : '') + word +
          '. Activate to change; steps quarter hour, hour, day, then back to automatic.');

        statusW.textContent = LAB.label(state);

        figures.innerHTML = (LAB.KPIS[state.mode] || []).map(function (k) {
          var v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          var dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v10-fig">' +
            '<span class="v10-fig-l">' + LAB.esc(k.label) + '</span>' +
            '<span class="v10-fig-v">' + LAB.num(v, dec) + '<span class="v10-fig-u">' + LAB.esc(k.unit) + '</span></span>' +
            '<span class="v10-fig-d">' + LAB.esc(k.delta) + '</span></div>';
        }).join('');

        infoPop.innerHTML =
          '<b class="v10-info-t">' + LAB.esc(chart.label) + '</b>' +
          '<span class="v10-info-b">' + LAB.esc(chart.blurb) + '</span>' +
          '<span class="v10-info-s">' + LAB.esc(LAB.label(state)) + '</span>' +
          '<span class="v10-info-n">Stub — the shipped app explains the chart and its assumptions here.</span>';

        if (!menu.hidden) syncMenu(state);
      }

      /* ---------------------------------------------------------- the menus */

      function buildMenu(state) {
        menu.innerHTML = LAB.MODES.map(function (m) {
          return '<div class="v10-mg" role="group" aria-label="' + LAB.esc(m.label) + '">' +
            '<span class="v10-mg-t" aria-hidden="true">' + LAB.esc(m.label) + '</span>' +
            LAB.chartsOf(m.id).map(function (c) {
              var on = c.id === state.chart;
              return '<button type="button" class="v10-mi' + (on ? ' is-on' : '') + '" role="menuitemradio"' +
                ' data-chart="' + c.id + '" aria-checked="' + on + '" tabindex="-1">' +
                '<span class="v10-mi-c" aria-hidden="true">' + LAB.icon('check', 13) + '</span>' +
                LAB.esc(c.label) + '</button>';
            }).join('') + '</div>';
        }).join('');
      }
      function syncMenu(state) {
        [].forEach.call(menu.querySelectorAll('.v10-mi'), function (b) {
          var on = b.dataset.chart === state.chart;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
        });
      }
      function openMore() {
        buildMenu(ctx.state);
        menu.hidden = false;
        moreBtn.setAttribute('aria-expanded', 'true');
        var act = menu.querySelector('[aria-checked="true"]') || menu.querySelector('button');
        if (act) act.focus();
      }
      function closeMore(focusBack) {
        if (menu.hidden) return;
        menu.hidden = true;
        moreBtn.setAttribute('aria-expanded', 'false');
        if (focusBack) moreBtn.focus();
      }
      function openInfo() {
        infoPop.hidden = false;
        titleBtn.setAttribute('aria-expanded', 'true');
      }
      function closeInfo() {
        if (infoPop.hidden) return;
        infoPop.hidden = true;
        titleBtn.setAttribute('aria-expanded', 'false');
      }

      /* -------------------------------------------------------- the actions */

      function setPeriod(p) {
        if (resAuto) ctx.set({ period: p, resolution: autoResFor(LAB, { period: p }) });
        else ctx.set({ period: p });
      }

      function cycleRes() {
        var st = ctx.state;
        if (resAuto) { resAuto = false; ctx.set({ resolution: 'quarter' }); }
        else if (st.resolution === 'quarter') ctx.set({ resolution: 'hour' });
        else if (st.resolution === 'hour') ctx.set({ resolution: 'day' });
        else { resAuto = true; ctx.set({ resolution: autoResFor(LAB, st) }); }
      }

      function runCalc() {
        calcBtn.dataset.state = 'done';
        calcMain.innerHTML = LAB.icon('check', 14) + ' Calculated';
        calcSub.textContent = 'Year run is up to date';
        live.textContent = 'Year calculated. Results refreshed.';
        clearTimeout(calcTimer);
        calcTimer = setTimeout(function () {
          calcBtn.dataset.state = '';
          calcMain.textContent = 'Calculate year';
          calcSub.textContent = 'Showing last calculated result';
        }, 1600);
      }

      /* --------------------------------------------------------- the wiring */

      function onClick(e) {
        var btn = e.target.closest ? e.target.closest('button') : null;
        if (!btn || !root.contains(btn)) return;
        if (btn === titleBtn) { if (infoPop.hidden) openInfo(); else closeInfo(); return; }
        if (btn === moreBtn) { if (menu.hidden) openMore(); else closeMore(true); return; }
        if (btn === resBtn) { cycleRes(); return; }
        if (btn === calcBtn) { runCalc(); return; }
        if (btn.dataset.mode) { ctx.set({ mode: btn.dataset.mode }); return; }
        if (btn.dataset.chart) {
          var inMenu = !!btn.closest('.v10-menu');
          ctx.set({ chart: btn.dataset.chart });
          if (inMenu) closeMore(true);
          return;
        }
        if (btn.dataset.period) { setPeriod(btn.dataset.period); return; }
        if (btn.dataset.carrier) { ctx.set({ carrier: btn.dataset.carrier }); return; }
      }

      function onDbl() {
        var st = ctx.state;
        if (st.period === 'year' && !st.win) return;
        setPeriod('year');
      }

      function onKey(e) {
        if (e.key === 'Escape') {
          if (!menu.hidden) { closeMore(true); e.stopPropagation(); }
          else if (!infoPop.hidden) { closeInfo(); titleBtn.focus(); e.stopPropagation(); }
          return;
        }
        /* Inside the open menu the arrows run up and down its items. */
        if (!menu.hidden && e.target.closest && e.target.closest('.v10-menu')) {
          if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return;
          var items = [].slice.call(menu.querySelectorAll('.v10-mi'));
          var at = items.indexOf(e.target.closest('.v10-mi'));
          if (at < 0) return;
          items[(at + (e.key === 'ArrowDown' ? 1 : items.length - 1)) % items.length].focus();
          e.preventDefault();
          return;
        }
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight' && e.key !== 'Home' && e.key !== 'End') return;
        var row = e.target.closest ? e.target.closest('[data-rove]') : null;
        if (!row) return;
        var btns = [].slice.call(row.querySelectorAll('button')).filter(function (b) {
          return !b.closest('.v10-menu');
        });
        var i = btns.indexOf(e.target.closest('button'));
        if (i < 0) return;
        var j;
        if (e.key === 'Home') j = 0;
        else if (e.key === 'End') j = btns.length - 1;
        else j = (i + (e.key === 'ArrowRight' ? 1 : btns.length - 1)) % btns.length;
        var next = btns[j];
        next.focus();
        /* Selection follows focus on the picking buttons; "More" only takes
           focus, Enter opens it. */
        if (next.dataset.act) next.click();
        e.preventDefault();
      }

      function onDocDown(e) {
        /* The trigger itself is excluded: its own click handler toggles, and a
           pointerdown-close followed by a click-open would make the button
           unable to close what it opened. */
        if (!menu.hidden && !menu.contains(e.target) && !moreBtn.contains(e.target)) closeMore(false);
        if (!infoPop.hidden && !infoPop.contains(e.target) && !titleBtn.contains(e.target)) closeInfo();
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      chartBox.addEventListener('dblclick', onDbl);
      document.addEventListener('pointerdown', onDocDown);

      var off = ctx.on(paint);
      /* One opening set: the taller chart, and the automatic bucket for the
         year view (a year in daily steps — the Grafana rule). This notifies,
         which is the first paint. */
      ctx.set({ chartH: 260, resolution: autoResFor(LAB, ctx.state) });

      return {
        destroy: function () {
          clearTimeout(calcTimer);
          if (off) off();
          document.removeEventListener('pointerdown', onDocDown);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          chartBox.removeEventListener('dblclick', onDbl);
          if (LAB.tip) { LAB.tip.detach(titleBtn); LAB.tip.hide(); }
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v10'] = {
    num: '10',
    name: 'Poster',
    tagline: 'The brand maximum, tamed: one display headline on the black band, square corners, and a yellow base bar that IS the calculate act.',
    drive: 'Everything is a word. Three mode tabs, then chips for the active mode’s charts (More lists all nine), the chart, four period buttons, carriers under it. The teal resolution word follows the window on its own; click it to override. The yellow bar at the base runs the year.',
    period: 'Four sturdy preset buttons — Year, Winter week, Summer week, Day — written out in full, never clipped; double-click on the chart jumps back to the full year, and the 12 px line under the carriers says so.',
    cost: { clicks: 3, keys: 10 },
    why: [
      'Round 1’s H Blocks proved the brand can shout; it never learned when to stop. A poster works because it is loud exactly once. Here the one display moment is the black band with the LUX mark and the active chart title in HolonBLOCK2CAPS — the only display type on the column. Black carries all structure (the band, the active fills, the rule above the figures), teal appears only where something is active, and yellow does one single thing: the base bar is the calculate act. Rams’ point about colour is the discipline — spent, not sprayed — so the scarcest colour in the house marks the one action that changes the numbers.',
      'The rest is typography. No icons on any picking control, so no tooltip tax and nothing to learn: mode tabs, chart chips, period and carrier buttons are all words, squared off, with the active state carried three ways at once — fill flip, weight, and a teal underline — never by hue alone. “Winter week” and “Summer week” are written out at 12 px rather than clipped, because a poster that abbreviates its own words has lost the argument.',
      'Compactness comes from what is NOT a control: resolution follows the window (a year in daily steps, a week in hours, a day in quarters — Grafana’s interval rule) and shows itself as one teal word that cycles on click, which deletes a whole radio row. The chart tops out around 120 px from the column top and the full column lands around 710 px (measured 737 before the round-3 tightening: eight seams −2 px each, presets 34→30, the yellow bar 42→36) — under both lines of the brief.',
      'One honest overshoot: nineteen controls stand open, one over the panel’s ≤18 line. The nineteenth is the chart itself, which must stay focusable for its arrow-key readings; the alternative — burying the resolution word or the More list in a drawer — costs more than it saves.',
    ],
    changed: [
      'The whole column re-set as a poster: black brand band on top with the logo and the active chart title as the column’s single display heading, with the ⓘ affordance on the title itself.',
      'The shared surface’s own head and KPI tiles are hidden; the six key figures return as a typographic table — caps labels left, bold tabular values right — under a 2 px black rule.',
      'Resolution stopped being a radio row: it is automatic per window, shown as one word, and the word itself is the override (click cycles quarter → hour → day → auto).',
      'The grey compute banner became the yellow base bar — the only yellow surface on the column, per the house rule that yellow is scarce.',
      'Corners are square everywhere; the four period presets are full-word buttons and a double-click on the chart zooms back out to Year.',
    ],
    source: 'Round 1’s “H Blocks” variant grown up, disciplined by Dieter Rams’ writing on colour: strong colour only where something happens. The automatic resolution follows Grafana’s interval-follows-window rule.',
    link: { title: 'Rams Foundation — on colour, used sparingly and with intent', url: 'https://rams-foundation.org/magazine/texts/colors/' },
  };
})();
