/* ============================================================================
   MECHANISM M — "Direct": there is no menu. You pick by touching the result.

   The bet: a results column already shows every noun the menu would have listed
   — the key figures ARE the charts, the coloured series ARE the carriers, and
   the x-axis IS the period. A menu next to that is the same vocabulary written
   out twice. So this mechanism deletes the menu and makes the picture itself the
   control surface, the way an observability dashboard does: click a legend entry
   to isolate a series, drag across the time axis to zoom in, and a breadcrumb
   plus one back arrow to get out again.

   Three consequences that shape the whole file:

     1. It has to draw its OWN interactive copy of the result. The shared panel
        below is the reference and must stay untouched, so the copy is compact —
        the same series paths, read straight out of LAB.chartSvg so the two can
        never disagree, at a third of the height.
     2. Resolution is not chosen, it FOLLOWS the zoom (year → daily, week →
        hourly, day → quarter-hourly), the way Grafana's auto interval does.
        That is the honest cost: three of the twelve period/resolution pairs
        cannot be expressed at all.
     3. paint() may never rebuild a node that can hold focus. Every button here
        is created once and only ever relabelled, because in a mechanism where
        moving the highlight IS selecting, losing focus mid-arrow-key would make
        the keyboard path fall apart.

   Scope: everything lives under [data-mech="m"], all CSS in m-direct.css behind
   that same selector, nothing written outside these two files.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* Copied from model.js on purpose rather than exported: the tile numbers have
     to be the SAME numbers the shared panel prints underneath, and a second
     source here would be visible to the reader the moment the two drift. */
  const PERIOD_FACTOR = { year: 1, summer: 0.019, winter: 0.026, day: 0.0031 };

  /* Zoom depth decides sampling. This is the whole reason there is no third
     control row: at year level a quarter-hourly answer is not a question anyone
     asks, and at day level a daily one is not an answer. */
  const RES_FOR = { year: 'day', summer: 'hour', winter: 'hour', day: 'quarter' };

  /* Which chart each key figure opens. Not decoration: a tile is only a control
     if the reader can predict where it lands, so every one of them goes to the
     chart that actually explains that number. */
  const KPI_CHART = {
    energy: ['profiles', 'profiles', 'grid', 'grid', 'storage', 'duration'],
    money: ['totals', 'totals', 'balance', 'balance', 'devices', 'devices'],
    green: ['flows', 'flows', 'flows', 'simultaneity', 'simultaneity', 'simultaneity'],
  };

  const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
  const COLD = [0, 1, 2, 9, 10, 11];          // months that land in the winter week

  /* The plot rectangle inside model.js's 400x150 chart. Cropped at the top and
     bottom so the copy is the curve and the axis, without the tick band. */
  const PL = 6, PW = 388, VY = 4, VH = 132, VBOX = '0 4 400 132';

  /* Same formatting as the shared panel, for the same reason as PERIOD_FACTOR. */
  function nl(v, dec) {
    const neg = v < 0;
    const s = Math.abs(v).toFixed(dec);
    const parts = s.split('.');
    const whole = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return (neg ? '−' : '') + whole + (parts[1] ? ',' + parts[1] : '');
  }
  function kpiValue(k, period) {
    const v = k.scale ? k.base * PERIOD_FACTOR[period] : k.base;
    const dec = k.scale && v < 100 ? 1 : k.dec;
    return nl(v, dec);
  }
  function clamp(v, lo, hi) { return v < lo ? lo : v > hi ? hi : v; }

  /* The series and the axis ticks are taken out of the shared chart rather than
     regenerated: two generators would eventually disagree, and then the copy
     would be lying about the panel it sits above. */
  function chartBits(state) {
    const holder = document.createElement('div');
    holder.innerHTML = LAB.chartSvg(state);
    return {
      lines: [].slice.call(holder.querySelectorAll('path.res__line')).map(function (p) {
        return { d: p.getAttribute('d'), cls: p.getAttribute('class') };
      }),
      ticks: [].slice.call(holder.querySelectorAll('text.res__tick')).map(function (t) {
        return t.textContent;
      }),
    };
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['m'] = {
    mount: function (root, ctx) {
      const carriers = LAB.param('carrier').options;

      let lastWeek = 'winter';      // which week a Day was reached through, for stepping out
      let segLabels = [];
      let segN = 12;
      let cursor = null;            // the stretch under the pointer or the keyboard
      let dragging = false;
      let dragPid = null;
      let dragA = null, dragB = null;
      let hintOverride = '';
      let lastPeriod = null;
      let bandRect = null;

      root.innerHTML =
        '<div class="m__top">' +
        '<button type="button" class="m__back" hidden>' + LAB.icon('back', 16) + '</button>' +
        '<span class="m__crumb" aria-live="polite"></span>' +
        '<span class="m__modes" role="tablist" aria-label="Mode">' +
        LAB.MODES.map(function (m) {
          return '<button type="button" role="tab" class="m__mode" data-mode="' + LAB.esc(m.id) + '" tabindex="-1">' +
            LAB.icon(m.icon, 18) + '</button>';
        }).join('') +
        '</span></div>' +

        '<div class="m__kpis" role="group" aria-label="Key figures — each one opens its own chart">' +
        '123456'.split('').map(function (_, i) {
          return '<button type="button" class="m__kpi" data-kpi="' + i + '" tabindex="-1"></button>';
        }).join('') +
        '</div>' +

        '<div class="m__chart" tabindex="0" role="group" aria-label="Chart. Left and right arrows pick a stretch of time, Enter or Down zooms into it, Backspace or Up zooms out."></div>' +

        '<div class="m__legend" role="group" aria-label="Series">' +
        carriers.map(function (o) {
          return '<button type="button" class="m__chip" data-carrier="' + LAB.esc(o.id) + '" tabindex="-1">' +
            '<span class="m__swatch m__swatch--' + LAB.esc(o.id) + '" aria-hidden="true"></span>' +
            LAB.icon(o.icon, 16) + '</button>';
        }).join('') +
        '</div>';

      const backBtn = root.querySelector('.m__back');
      const crumbEl = root.querySelector('.m__crumb');
      const chartEl = root.querySelector('.m__chart');
      const modeBtns = [].slice.call(root.querySelectorAll('.m__mode'));
      const kpiBtns = [].slice.call(root.querySelectorAll('.m__kpi'));
      const chipBtns = [].slice.call(root.querySelectorAll('.m__chip'));

      LAB.tip.attach(chartEl, 'Drag across the chart to zoom into a shorter period');
      chipBtns.forEach(function (b) {
        const o = LAB.option('carrier', b.dataset.carrier);
        const word = o.label + ' — show ' + (o.id === 'all' ? 'every series' : 'only this series');
        b.setAttribute('aria-label', word);
        LAB.tip.attach(b, word);
      });
      modeBtns.forEach(function (b) {
        const m = LAB.mode(b.dataset.mode);
        b.setAttribute('aria-label', m.label);
        LAB.tip.attach(b, m.label);
      });

      /* ---------------------------------------------------------- drawing -- */

      function weekWord(p) { return p === 'summer' ? 'Summer week' : 'Winter week'; }
      function outTarget(state) {
        if (state.period === 'day') return weekWord(lastWeek);
        return 'Year';
      }

      function updateBand() {
        if (!bandRect) return;
        let x = 0, w = 0;
        if (dragging && dragA !== null) {
          const a = Math.min(dragA, dragB), b = Math.max(dragA, dragB);
          x = PL + a * PW;
          w = Math.max(2, (b - a) * PW);
        } else if (cursor !== null) {
          x = PL + (cursor / segN) * PW;
          w = PW / segN;
        }
        bandRect.setAttribute('x', x.toFixed(1));
        bandRect.setAttribute('width', w.toFixed(1));
        bandRect.setAttribute('opacity', w > 0 ? '1' : '0');
      }

      function drawChart(state) {
        const bits = chartBits(state);
        segLabels = bits.ticks;
        segN = Math.max(1, segLabels.length);
        let seps = '';
        for (let i = 1; i < segN; i++) {
          const x = (PL + (i / segN) * PW).toFixed(1);
          seps += '<line class="m__sep" x1="' + x + '" x2="' + x + '" y1="' + VY + '" y2="' + (VY + VH) + '"/>';
        }
        /* non-scaling-stroke because the copy is squashed vertically to fit the
           column budget; without it the line thickness would go anisotropic. */
        chartEl.innerHTML =
          '<svg class="m__svg" viewBox="' + VBOX + '" preserveAspectRatio="none" aria-hidden="true" focusable="false">' +
          '<rect class="m__band" x="0" y="' + VY + '" width="0" height="' + VH + '" opacity="0"/>' + seps +
          '<line class="m__axis" x1="' + PL + '" x2="' + (PL + PW) + '" y1="134" y2="134"/>' +
          bits.lines.map(function (l) {
            return '<path class="' + l.cls + '" d="' + l.d + '" vector-effect="non-scaling-stroke"/>';
          }).join('') + '</svg>';
        bandRect = chartEl.querySelector('.m__band');
        updateBand();
      }

      function paintCrumb(state) {
        const path = state.period === 'year' ? ['Year']
          : state.period === 'day' ? ['Year', weekWord(lastWeek), 'Day']
            : ['Year', weekWord(state.period)];
        let hint = hintOverride;
        if (!hint && cursor !== null) {
          if (state.period === 'year') {
            hint = (MONTHS[cursor] || segLabels[cursor]) + ' — click for the ' +
              (COLD.indexOf(cursor) >= 0 ? 'winter' : 'summer') + ' week';
          } else if (state.period === 'day') {
            hint = 'already at the deepest zoom';
          } else {
            hint = (DAYS[cursor] || segLabels[cursor]) + ' — click for that day';
          }
        }
        crumbEl.innerHTML = '<b>' + path.map(LAB.esc).join(' › ') + '</b>' +
          (hint ? '<span class="m__hint"> · ' + LAB.esc(hint) + '</span>' : '');
      }

      function paint(state) {
        if (state.period !== lastPeriod) {   // a new zoom level invalidates the old stretch
          cursor = null;
          hintOverride = '';
          lastPeriod = state.period;
        }

        modeBtns.forEach(function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        backBtn.hidden = state.period === 'year';
        const outWord = 'Zoom out to ' + outTarget(state);
        backBtn.setAttribute('aria-label', outWord);
        LAB.tip.attach(backBtn, outWord);

        const ks = LAB.KPIS[state.mode] || LAB.KPIS.energy;
        const map = KPI_CHART[state.mode] || KPI_CHART.energy;
        let firstOn = -1;
        kpiBtns.forEach(function (b, i) {
          const k = ks[i];
          const c = LAB.chart(map[i]);
          const val = kpiValue(k, state.period);
          b.dataset.chart = c.id;
          /* Only the children are replaced, never the button — the button is
             what holds focus while the arrow keys walk the grid. */
          b.innerHTML = '<span class="m__kpi-ic">' + LAB.icon(c.icon, 16) + '</span>' +
            '<span class="m__kpi-val">' + LAB.esc(val) + '</span>';
          const word = k.label + ' ' + val + ' ' + k.unit + ' — opens ' + c.label;
          b.setAttribute('aria-label', word);
          LAB.tip.attach(b, word);
          const on = c.id === state.chart;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          if (on && firstOn < 0) firstOn = i;
        });
        const rove = firstOn < 0 ? 0 : firstOn;
        kpiBtns.forEach(function (b, i) { b.tabIndex = i === rove ? 0 : -1; });

        chipBtns.forEach(function (b) {
          const on = b.dataset.carrier === state.carrier;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        drawChart(state);
        /* A zoom that landed while the chart had focus would otherwise leave a
           focused region with nothing aimed at: the next arrow key would have no
           visible starting point. */
        if (cursor === null && document.activeElement === chartEl) cursor = 0;
        updateBand();
        paintCrumb(state);
      }

      /* --------------------------------------------------------- the drill -- */

      function drill(i) {
        const st = ctx.state;
        if (st.period === 'year') {
          const target = COLD.indexOf(i) >= 0 ? 'winter' : 'summer';
          lastWeek = target;
          ctx.set({ period: target, resolution: RES_FOR[target] });
        } else if (st.period === 'summer' || st.period === 'winter') {
          lastWeek = st.period;
          ctx.set({ period: 'day', resolution: RES_FOR.day });
        } else {
          hintOverride = 'already at the deepest zoom';
          paintCrumb(st);
        }
      }

      function stepOut() {
        const st = ctx.state;
        if (st.period === 'day') ctx.set({ period: lastWeek, resolution: RES_FOR[lastWeek] });
        else if (st.period !== 'year') ctx.set({ period: 'year', resolution: RES_FOR.year });
      }

      function setCursor(i) {
        cursor = i === null ? null : clamp(i, 0, segN - 1);
        hintOverride = '';
        updateBand();
        paintCrumb(ctx.state);
      }

      /* ------------------------------------------------------------ input -- */

      function plotFrac(clientX) {
        const r = chartEl.getBoundingClientRect();
        if (!r.width) return 0;
        const f = (clientX - r.left) / r.width;      // 0..1 of the whole viewBox
        return clamp((f * 400 - PL) / PW, 0, 1);      // 0..1 of the plot area
      }
      function segAt(f) { return clamp(Math.floor(f * segN), 0, segN - 1); }

      function onDown(e) {
        if (e.button !== 0) return;
        chartEl.focus();
        dragging = true;
        dragPid = e.pointerId;
        dragA = dragB = plotFrac(e.clientX);
        /* Pointer capture instead of document listeners: a drag that leaves the
           440 px column keeps working, and there is nothing global to leak. */
        try { chartEl.setPointerCapture(e.pointerId); } catch (err) { /* not fatal */ }
        setCursor(segAt(dragA));
        e.preventDefault();
      }
      function onMove(e) {
        if (dragging) {
          dragB = plotFrac(e.clientX);
          updateBand();
          setCursorQuiet(segAt((dragA + dragB) / 2));
        } else {
          setCursor(segAt(plotFrac(e.clientX)));
        }
      }
      /* during a drag the band is the drag, so only the crumb needs the segment */
      function setCursorQuiet(i) {
        cursor = clamp(i, 0, segN - 1);
        hintOverride = '';
        paintCrumb(ctx.state);
      }
      function onUp(e) {
        if (!dragging) return;
        dragging = false;
        try { chartEl.releasePointerCapture(dragPid); } catch (err) { /* already gone */ }
        dragPid = null;
        const mid = (dragA + dragB) / 2;
        dragA = dragB = null;
        drill(segAt(mid));
      }
      function onLeave() {
        if (!dragging) setCursor(null);
      }
      function onFocus() {
        if (cursor === null) setCursor(0);       // the keyboard needs something to aim at
      }
      function onBlur() {
        if (!dragging) setCursor(null);
      }

      function chartKeys(e) {
        const k = e.key;
        if (k === 'ArrowLeft' || k === 'ArrowRight') {
          setCursor((cursor === null ? 0 : cursor) + (k === 'ArrowRight' ? 1 : -1));
        } else if (k === 'Home') { setCursor(0); }
        else if (k === 'End') { setCursor(segN - 1); }
        else if (k === 'Enter' || k === ' ' || k === 'ArrowDown') { drill(cursor === null ? 0 : cursor); }
        else if (k === 'Backspace' || k === 'ArrowUp') { stepOut(); }
        else if (k === 'Escape') { setCursor(null); }
        else return;
        e.preventDefault();
      }

      function onClick(e) {
        if (e.target.closest('.m__back')) { stepOut(); return; }
        const mb = e.target.closest('[data-mode]');
        if (mb) { ctx.set({ mode: mb.dataset.mode }); return; }
        const kb = e.target.closest('[data-kpi]');
        if (kb) { ctx.set({ chart: kb.dataset.chart }); return; }
        const cb = e.target.closest('[data-carrier]');
        if (cb) { ctx.set({ carrier: cb.dataset.carrier }); }
      }

      /* One roving group per row; the key figures are a 3-wide grid, so they get
         up and down as well. Moving the highlight selects — in a mechanism whose
         claim is directness, a separate "confirm" press would contradict it. */
      function onKey(e) {
        if (e.target === chartEl) { chartKeys(e); return; }
        const group = e.target.closest('.m__modes, .m__kpis, .m__legend');
        if (!group) return;
        const items = [].slice.call(group.querySelectorAll('button'));
        const i = items.indexOf(e.target.closest('button'));
        if (i < 0) return;
        const cols = group.classList.contains('m__kpis') ? 3 : items.length;
        let j = i;
        if (e.key === 'ArrowRight') j = i + 1;
        else if (e.key === 'ArrowLeft') j = i - 1;
        else if (e.key === 'ArrowDown') j = i + cols;
        else if (e.key === 'ArrowUp') j = i - cols;
        else if (e.key === 'Home') j = 0;
        else if (e.key === 'End') j = items.length - 1;
        else return;
        e.preventDefault();
        j = clamp(j, 0, items.length - 1);
        if (j === i) return;
        items[j].focus();
        items[j].click();
      }

      /* Escape has to reach a drag that is in progress, and a drag in progress
         means the pointer owns the events — so this one listener is global. */
      function onDocKey(e) {
        if (e.key !== 'Escape') return;
        if (dragging) {
          dragging = false;
          try { chartEl.releasePointerCapture(dragPid); } catch (err) { /* already gone */ }
          dragPid = null;
          dragA = dragB = null;
        }
        if (cursor !== null) setCursor(null);
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      chartEl.addEventListener('pointerdown', onDown);
      chartEl.addEventListener('pointermove', onMove);
      chartEl.addEventListener('pointerup', onUp);
      chartEl.addEventListener('pointercancel', onLeave);
      chartEl.addEventListener('pointerleave', onLeave);
      chartEl.addEventListener('focus', onFocus);
      chartEl.addEventListener('blur', onBlur);
      document.addEventListener('keydown', onDocKey);

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          chartEl.removeEventListener('pointerdown', onDown);
          chartEl.removeEventListener('pointermove', onMove);
          chartEl.removeEventListener('pointerup', onUp);
          chartEl.removeEventListener('pointercancel', onLeave);
          chartEl.removeEventListener('pointerleave', onLeave);
          chartEl.removeEventListener('focus', onFocus);
          chartEl.removeEventListener('blur', onBlur);
          document.removeEventListener('keydown', onDocKey);
          if (off) off();
          modeBtns.concat(kpiBtns, chipBtns, [backBtn, chartEl]).forEach(function (el) {
            LAB.tip.detach(el);
          });
          LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['m'] = {
    letter: 'M',
    name: 'Direct',
    tagline: 'No menu at all: you choose by clicking the result itself.',
    drive: 'Click a key figure to open its chart, drag across the chart to zoom into a shorter period, ' +
      'click a colour chip to keep one series, and use the back arrow at the top left to zoom out again.',
    cost: { clicks: 3, keys: 8 },
    why: [
      'It assumes the reader is looking at the picture, not at the panel next to it. A results column already ' +
      'names everything a menu would name: the key figures are the charts, the coloured series are the ' +
      'carriers, and the horizontal axis is the period. Writing those same nouns out a second time as buttons ' +
      'is the duplication this mechanism removes.',

      'What it buys is that choosing and reading become one motion. You never translate "I want to know why ' +
      'self-consumption is 87 %" into "which of nine buttons is that" — you click the 87 %. Zooming is the ' +
      'same gesture people already make on a map, and the breadcrumb is the only place words survive, so it ' +
      'can say exactly where you are without competing with a menu for space.',

      'What it costs is discoverability and reach. Nothing on screen announces that the numbers are clickable ' +
      'until you hover one, so a first-time reader can sit in front of a fully working control surface and see ' +
      'a static report. And because sampling follows the zoom — year gives daily steps, a week gives hourly, ' +
      'a day gives quarter-hourly — three of the twelve period/resolution combinations simply cannot be asked ' +
      'for. Any reader who wants a whole year in quarter-hour steps is stuck, and the fix is to bring a control ' +
      'back, which is the thing this mechanism is trying not to do.',
    ],
    changed: [
      'The chart menu is gone. Nine buttons become six key-figure tiles that were already on screen, each one ' +
      'opening the chart that explains it.',
      'The parameter rows are gone too. Carrier is picked by clicking a series chip in the legend; period is ' +
      'picked by dragging across the time axis; resolution is not picked at all, it follows the zoom.',
      'The second, indented row of three charts disappears with the rest of the menu — there is no row left to ' +
      'overflow.',
      'A breadcrumb replaces the selected-state highlight: Year › Winter week › Day, with one back arrow that ' +
      'steps out one level.',
      'Hovering anything says what clicking it will do, in the crumb line and in the fast tooltip, so the ' +
      'consequence is readable before the click rather than after it.',
    ],
    source: 'Drill-down in observability tools — clicking a legend entry to isolate a series and dragging the ' +
      'time axis to zoom are the two gestures Grafana and Datadog both put on the panel itself rather than in ' +
      'a sidebar. Underneath it is Shneiderman\'s direct-manipulation argument: act on the object you can see, ' +
      'and let the result of the action be visible immediately.',
    link: {
      title: 'Direct manipulation interface — Wikipedia',
      url: 'https://en.wikipedia.org/wiki/Direct_manipulation_interface',
    },
  };
})();
