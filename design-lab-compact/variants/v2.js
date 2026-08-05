/* ============================================================================
   VARIANT 2 — "Navigator": chart first, the period as a window on the year.

   The bet: the chart is what the eyes come for, so it starts about 70 px from
   the top instead of about 420. Everything that used to stand above it becomes
   one line each — three word-tabs, one chart-menu line — and below the chart a
   year strip IS the period control: the overview-plus-detail brush every stock
   chart ships. The four presets stay as chips (one obvious interaction), and
   snapping makes the brush and the chips the same control seen twice.

   Resolution is Grafana's rule: the bucket follows the window (year -> per
   day, week -> per hour, day -> per quarter hour), said in words, with a
   manual override behind a small menu. Nothing computes by itself: the single
   yellow button at the foot is the one act that produces a result (Braun
   ET66 — one yellow key on the whole machine).

   Files: variants/v2.js + variants/v2.css. Scope: [data-var="v2"] only.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* Month arithmetic for the slider handles' aria-valuetext. model.js keeps
     its own dateOf private, and two lines of month lengths are cheaper than a
     new export. */
  const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  const MLEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  function dstr(doy) {
    let d = Math.max(0, Math.min(364, Math.floor(doy)));
    let m = 0;
    while (d >= MLEN[m]) { d -= MLEN[m]; m++; }
    return (d + 1) + ' ' + MONTHS[m];
  }

  const RES_WORD = { quarter: 'per quarter hour', hour: 'per hour', day: 'per day' };
  const PRESET_SPAN = { year: 365, winter: 7, summer: 7, day: 1 };
  /* The window->bucket rule, in one place: a year of quarter hours is a wall
     of ink, a single day of daily samples is one dot. Grafana's auto interval. */
  function autoRes(span) { return span >= 45 ? 'day' : span > 2.5 ? 'hour' : 'quarter'; }
  function spanOf(state) { const w = LAB.winOf(state); return w.d1 - w.d0; }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v2'] = {
    mount: function (root, ctx) {
      const esc = LAB.esc, icon = LAB.icon;
      let resMode = 'auto';   /* 'auto' or 'manual' — the override menu flips it */
      let flashT = 0;         /* the calculate button's short confirmation */
      let raf = 0;            /* brush drags repaint at most once a frame */
      let drag = null;        /* {type:'e0'|'e1'|'pan', off?, span?} */
      let pendX = null;

      /* ------------------------------------------------------------ template */

      const menuGroups = LAB.MODES.map(function (m) {
        return '<div class="v2-menu__group" role="group" aria-label="' + esc(m.label) + '">' +
          '<span class="v2-menu__h">' + esc(m.label) + '</span>' +
          '<div class="v2-menu__grid">' +
          LAB.chartsOf(m.id).map(function (c) {
            return '<button type="button" class="v2-menu__item" role="menuitemradio" data-chart="' + c.id + '" aria-checked="false" tabindex="-1">' +
              '<span class="v2-menu__ic">' + icon(c.icon, 18) + '</span>' +
              '<span class="v2-menu__word">' + esc(c.label) + '</span>' +
              '<span class="v2-menu__check" aria-hidden="true">' + icon('check', 13) + '</span></button>';
          }).join('') +
          '</div></div>';
      }).join('');

      const resItems = [
        { id: 'auto', word: 'Auto — follows the window' },
        { id: 'quarter', word: 'Quarter hour' },
        { id: 'hour', word: 'Hour' },
        { id: 'day', word: 'Day' },
      ].map(function (o) {
        return '<button type="button" class="v2-resmenu__item" role="menuitemradio" data-res="' + o.id + '" aria-checked="false" tabindex="-1">' +
          '<span class="v2-menu__word">' + esc(o.word) + '</span>' +
          '<span class="v2-menu__check" aria-hidden="true">' + icon('check', 13) + '</span></button>';
      }).join('');

      const chips = [['year', 'Year'], ['winter', 'Winter week'], ['summer', 'Summer week'], ['day', 'Day']]
        .map(function (p) {
          return '<button type="button" class="v2-chip" role="radio" data-period="' + p[0] + '" aria-checked="false" tabindex="-1">' + p[1] + '</button>';
        }).join('');

      root.innerHTML =
        '<div class="v2-modes">' +
        '<div class="v2-modes__tabs" role="tablist" aria-label="Mode">' +
        LAB.MODES.map(function (m) {
          return '<button type="button" role="tab" class="v2-mode" data-mode="' + m.id + '" aria-selected="false" tabindex="-1">' + esc(m.label) + '</button>';
        }).join('') +
        '</div>' +
        '<span class="v2-logo"><img src="assets/lux-logo.svg" alt="LUX"></span>' +
        '</div>' +

        '<div class="v2-head">' +
        '<span class="v2-head__ic" data-ref="chartIcon" aria-hidden="true"></span>' +
        '<h2 class="v2-head__title" data-ref="chartTitle"></h2>' +
        '<button type="button" class="v2-info" data-ref="info" aria-expanded="false" aria-label="About this chart">' + icon('info', 16) + '</button>' +
        '<span class="v2-step" data-ref="stepWord"></span>' +
        '<button type="button" class="v2-chartbtn" data-ref="chartBtn" aria-haspopup="menu" aria-expanded="false">Chart ' + icon('chevron', 14) + '</button>' +
        '</div>' +

        '<div class="v2-popwrap">' +
        '<div class="v2-infopop" data-ref="infoPop" hidden></div>' +
        '<div class="v2-menu" data-ref="chartMenu" role="menu" aria-label="All nine charts" hidden>' + menuGroups + '</div>' +
        '</div>' +

        '<div class="v2-chart" data-main-chart data-ref="chart"></div>' +

        '<div class="v2-nav" data-ref="nav">' +
        '<div class="v2-nav__svg" data-ref="navBox" aria-hidden="true"></div>' +
        '<div class="v2-handle" data-ref="h0" role="slider" tabindex="0" aria-label="Window start" aria-orientation="horizontal" aria-valuemin="0" aria-valuemax="365"><span class="v2-handle__bar"></span></div>' +
        '<div class="v2-handle" data-ref="h1" role="slider" tabindex="0" aria-label="Window end" aria-orientation="horizontal" aria-valuemin="0" aria-valuemax="365"><span class="v2-handle__bar"></span></div>' +
        '</div>' +

        '<div class="v2-presets" role="radiogroup" aria-label="Period">' + chips +
        '<span class="v2-free" data-ref="freeLabel" hidden></span>' +
        '</div>' +

        '<p class="v2-status"><b>Showing:</b> <span data-ref="statusWords"></span></p>' +

        '<div class="v2-carrier">' +
        '<div class="v2-seg" role="radiogroup" aria-label="Carrier">' +
        LAB.param('carrier').options.map(function (o) {
          return '<button type="button" class="v2-seg__btn" role="radio" data-carrier="' + o.id + '" aria-checked="false" tabindex="-1">' + esc(o.label) + '</button>';
        }).join('') +
        '</div>' +
        '<button type="button" class="v2-resbtn" data-ref="resBtn" aria-haspopup="menu" aria-expanded="false"><span data-ref="resWord"></span>' + icon('chevron', 12) + '</button>' +
        '</div>' +

        '<div class="v2-reswrap">' +
        '<div class="v2-resmenu" data-ref="resMenu" role="menu" aria-label="Resolution" hidden>' + resItems + '</div>' +
        '</div>' +

        '<div class="v2-kpis" data-ref="kpis"></div>' +

        '<button type="button" class="v2-calc" data-ref="calc">' +
        '<span class="v2-calc__word">Calculate year</span>' +
        '<span class="v2-calc__status" data-ref="calcStatus" aria-live="polite">showing last calculated result</span>' +
        '</button>';

      function $(n) { return root.querySelector('[data-ref="' + n + '"]'); }
      const chartIcon = $('chartIcon'), chartTitle = $('chartTitle'), infoBtn = $('info'),
        stepWord = $('stepWord'), chartBtn = $('chartBtn'), infoPop = $('infoPop'),
        chartMenu = $('chartMenu'), chartEl = $('chart'), nav = $('nav'), navBox = $('navBox'),
        h0 = $('h0'), h1 = $('h1'), freeLabel = $('freeLabel'), statusWords = $('statusWords'),
        resBtn = $('resBtn'), resWord = $('resWord'), resMenu = $('resMenu'),
        kpis = $('kpis'), calc = $('calc'), calcStatus = $('calcStatus');
      const modesTabs = root.querySelector('.v2-modes__tabs');
      const presetRow = root.querySelector('.v2-presets');
      const segRow = root.querySelector('.v2-seg');

      /* --------------------------------------------------------------- paint */

      function positionHandle(el, d, svg) {
        const PL = svg ? Number(svg.dataset.pl) || 6 : 6;
        const PR = svg ? Number(svg.dataset.pr) || 6 : 6;
        const W = svg ? Number(svg.dataset.w) || 400 : 400;
        let pct = ((PL + (d / 365) * (W - PL - PR)) / W) * 100;
        /* keep the 24 px hit/focus area fully inside the 440 px column */
        pct = Math.max(2.8, Math.min(97.2, pct));
        el.style.left = pct.toFixed(3) + '%';
      }

      function paint(state) {
        const chart = LAB.chart(state.chart);
        const mode = LAB.mode(state.mode);

        [].forEach.call(modesTabs.querySelectorAll('button[data-mode]'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        chartIcon.innerHTML = icon(chart.icon, 20);
        chartTitle.textContent = chart.label;
        stepWord.textContent = RES_WORD[state.resolution];
        infoPop.innerHTML = '<b>' + esc(chart.label) + '</b> — ' + esc(chart.blurb) +
          '<span class="v2-infopop__sub">Shown under ' + esc(mode.label) +
          '. (Stub: the shipped app opens the full explainer here.)</span>';

        [].forEach.call(chartMenu.querySelectorAll('[data-chart]'), function (b) {
          b.setAttribute('aria-checked', String(b.dataset.chart === state.chart));
        });

        /* The chart itself. paintResult draws head + KPI tiles + chart +
           legend; this variant keeps only chart and legend — the head became
           row 2 and the KPIs became the stat rows below. The nodes are
           REMOVED, not merely hidden: the numbers panel anchors on the first
           svg inside [data-main-chart], and a display:none head still holds
           an svg (the chart-type mark), which would corrupt that measurement. */
        LAB.paintResult(chartEl, state);
        const hd = chartEl.querySelector('.res__head');
        if (hd && hd.parentNode) hd.parentNode.removeChild(hd);
        const kp = chartEl.querySelector('.res__kpis');
        if (kp && kp.parentNode) kp.parentNode.removeChild(kp);

        navBox.innerHTML = LAB.navSvg(state, { h: 36 });
        const nsvg = navBox.querySelector('svg');
        const w = LAB.winOf(state);
        positionHandle(h0, w.d0, nsvg);
        positionHandle(h1, w.d1, nsvg);
        h0.setAttribute('aria-valuenow', String(Math.round(w.d0)));
        h0.setAttribute('aria-valuetext', 'window starts ' + dstr(w.d0));
        h1.setAttribute('aria-valuenow', String(Math.round(w.d1)));
        h1.setAttribute('aria-valuetext', 'window ends ' + dstr(Math.min(364.9, w.d1)));

        const free = !!state.win;
        let anyOn = false;
        const chipEls = [].slice.call(presetRow.querySelectorAll('button[data-period]'));
        chipEls.forEach(function (b) {
          const on = !free && b.dataset.period === state.period;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          if (on) anyOn = true;
        });
        chipEls.forEach(function (b, i) {
          b.tabIndex = (b.classList.contains('is-on') || (!anyOn && i === 0)) ? 0 : -1;
        });
        presetRow.classList.toggle('is-free', free);
        freeLabel.hidden = !free;
        if (free) freeLabel.textContent = LAB.windowLabel(state.win);

        statusWords.textContent = LAB.label(state);

        [].forEach.call(segRow.querySelectorAll('button[data-carrier]'), function (b) {
          const on = b.dataset.carrier === state.carrier;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        resWord.textContent = RES_WORD[state.resolution] + ' · ' + (resMode === 'auto' ? 'auto' : 'manual');
        [].forEach.call(resMenu.querySelectorAll('[data-res]'), function (b) {
          const id = b.dataset.res;
          const on = id === 'auto' ? resMode === 'auto' : state.resolution === id;
          b.setAttribute('aria-checked', String(on));
        });

        kpis.innerHTML = (LAB.KPIS[state.mode] || []).map(function (k) {
          const v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          const dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v2-kpi">' +
            '<span class="v2-kpi__l">' + esc(k.label) + '</span>' +
            '<span class="v2-kpi__v">' + LAB.num(v, dec) + '<span class="v2-kpi__u">' + esc(k.unit) + '</span></span>' +
            '<span class="v2-kpi__d">' + esc(k.delta) + '</span></div>';
        }).join('');
      }

      /* ---- word rows: click picks; arrows move AND pick (roving tabindex) -- */

      function rowKeys(container) {
        container.addEventListener('keydown', function (e) {
          if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
          const btns = [].slice.call(container.querySelectorAll('button'));
          const i = btns.indexOf(document.activeElement);
          if (i < 0) return;
          const next = btns[(i + (e.key === 'ArrowRight' ? 1 : btns.length - 1)) % btns.length];
          next.focus();
          next.click();
          e.preventDefault();
        });
      }
      modesTabs.addEventListener('click', function (e) {
        const b = e.target.closest('button[data-mode]');
        if (b) ctx.set({ mode: b.dataset.mode });
      });
      presetRow.addEventListener('click', function (e) {
        const b = e.target.closest('button[data-period]');
        if (!b) return;
        const patch = { period: b.dataset.period };
        if (resMode === 'auto') patch.resolution = autoRes(PRESET_SPAN[b.dataset.period]);
        ctx.set(patch);
      });
      segRow.addEventListener('click', function (e) {
        const b = e.target.closest('button[data-carrier]');
        if (b) ctx.set({ carrier: b.dataset.carrier });
      });
      rowKeys(modesTabs); rowKeys(presetRow); rowKeys(segRow);

      /* ---- the two menus (chart grid, resolution override) ----------------- */
      /* Menu-button behaviour: Enter/Space/click toggles, ArrowDown opens,
         focus lands on the checked item, arrows walk the items, Escape closes
         with focus returned to the button, Tab closes and moves on. */

      function menuWire(btn, menu, onPick) {
        function items() { return [].slice.call(menu.querySelectorAll('[role="menuitemradio"]')); }
        function open() {
          menu.hidden = false;
          btn.setAttribute('aria-expanded', 'true');
          const list = items();
          let cur = null;
          list.forEach(function (b) { b.tabIndex = -1; if (!cur && b.getAttribute('aria-checked') === 'true') cur = b; });
          cur = cur || list[0];
          if (cur) { cur.tabIndex = 0; cur.focus(); }
        }
        function close(refocus) {
          if (menu.hidden) return;
          menu.hidden = true;
          btn.setAttribute('aria-expanded', 'false');
          if (refocus) btn.focus();
        }
        btn.addEventListener('click', function () { if (menu.hidden) open(); else close(true); });
        btn.addEventListener('keydown', function (e) {
          if (e.key === 'ArrowDown' && menu.hidden) { open(); e.preventDefault(); }
        });
        menu.addEventListener('keydown', function (e) {
          const list = items();
          const i = list.indexOf(document.activeElement);
          let next = null;
          if (e.key === 'ArrowDown' || e.key === 'ArrowRight') next = list[(i + 1) % list.length];
          else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') next = list[(i - 1 + list.length) % list.length];
          else if (e.key === 'Home') next = list[0];
          else if (e.key === 'End') next = list[list.length - 1];
          else if (e.key === 'Escape') { close(true); e.preventDefault(); return; }
          else if (e.key === 'Tab') { close(true); return; }
          else return;
          if (next) { list.forEach(function (b) { b.tabIndex = -1; }); next.tabIndex = 0; next.focus(); }
          e.preventDefault();
        });
        menu.addEventListener('click', function (e) {
          const it = e.target.closest('[role="menuitemradio"]');
          if (!it) return;
          onPick(it);
          close(true);
        });
        return { open: open, close: close };
      }

      const chartMenuCtl = menuWire(chartBtn, chartMenu, function (it) {
        ctx.set({ chart: it.dataset.chart });
      });
      const resMenuCtl = menuWire(resBtn, resMenu, function (it) {
        const id = it.dataset.res;
        if (id === 'auto') { resMode = 'auto'; ctx.set({ resolution: autoRes(spanOf(ctx.state)) }); }
        else { resMode = 'manual'; ctx.set({ resolution: id }); }
      });

      /* ---- the i affordance: a stub popover -------------------------------- */

      function hideInfo() {
        infoPop.hidden = true;
        infoBtn.setAttribute('aria-expanded', 'false');
      }
      infoBtn.addEventListener('click', function () {
        const opening = infoPop.hidden;
        infoPop.hidden = !opening;
        infoBtn.setAttribute('aria-expanded', String(opening));
      });
      function onRootKey(e) {
        if (e.key !== 'Escape' || infoPop.hidden) return;
        hideInfo();
        infoBtn.focus();
      }
      root.addEventListener('keydown', onRootKey);

      function onDocDown(e) {
        if (!root.contains(e.target)) {
          chartMenuCtl.close(false); resMenuCtl.close(false); hideInfo();
          return;
        }
        if (!chartMenu.hidden && !chartMenu.contains(e.target) && !chartBtn.contains(e.target)) chartMenuCtl.close(false);
        if (!resMenu.hidden && !resMenu.contains(e.target) && !resBtn.contains(e.target)) resMenuCtl.close(false);
        if (!infoPop.hidden && !infoPop.contains(e.target) && !infoBtn.contains(e.target)) hideInfo();
      }
      document.addEventListener('pointerdown', onDocDown);

      /* ---- the brush on the year strip ------------------------------------- */
      /* Band = pan, edges = resize, a tap outside the band brings the nearest
         edge to the finger. On release, within two days of a preset the window
         BECOMES that preset (and the chip lights). Pointer capture on the
         container, so the drag survives the per-frame navSvg redraw. */

      function pxOfDay(svg, d) {
        const r = svg.getBoundingClientRect();
        const PL = Number(svg.dataset.pl) || 6, PR = Number(svg.dataset.pr) || 6, W = Number(svg.dataset.w) || 400;
        return r.left + ((PL + (d / 365) * (W - PL - PR)) / W) * r.width;
      }
      function applyWin(d0, d1) {
        const patch = { win: { d0: d0, d1: d1 } };
        if (resMode === 'auto') patch.resolution = autoRes(Math.abs(d1 - d0));
        ctx.set(patch);
      }
      function moveTo(day) {
        if (!drag) return;
        const w = LAB.winOf(ctx.state);
        if (drag.type === 'e0') applyWin(Math.max(0, Math.min(day, w.d1 - 0.75)), w.d1);
        else if (drag.type === 'e1') applyWin(w.d0, Math.min(365, Math.max(day, w.d0 + 0.75)));
        else if (drag.type === 'pan') {
          let d0 = day - drag.off;
          d0 = Math.max(0, Math.min(365 - drag.span, d0));
          applyWin(d0, d0 + drag.span);
        }
      }
      nav.addEventListener('pointerdown', function (e) {
        const svg = navBox.querySelector('svg');
        if (!svg) return;
        const w = LAB.winOf(ctx.state);
        const day = LAB.navDayAt(svg, e.clientX);
        const near0 = Math.abs(e.clientX - pxOfDay(svg, w.d0)) <= 8;
        const near1 = Math.abs(e.clientX - pxOfDay(svg, w.d1)) <= 8;
        if (near0 && near1) {
          /* on a narrow window the two edges overlap: take the side of the middle */
          drag = { type: day < (w.d0 + w.d1) / 2 ? 'e0' : 'e1' };
        } else if (near0) drag = { type: 'e0' };
        else if (near1) drag = { type: 'e1' };
        else if (day > w.d0 && day < w.d1) drag = { type: 'pan', off: day - w.d0, span: w.d1 - w.d0 };
        else {
          const t = Math.abs(day - w.d0) <= Math.abs(day - w.d1) ? 'e0' : 'e1';
          drag = { type: t };
          moveTo(day);
        }
        try { nav.setPointerCapture(e.pointerId); } catch (err) { /* older engines */ }
        e.preventDefault();
      });
      nav.addEventListener('pointermove', function (e) {
        if (!drag) return;
        pendX = e.clientX;
        if (!raf) {
          raf = requestAnimationFrame(function () {
            raf = 0;
            const svg = navBox.querySelector('svg');
            if (svg && pendX !== null && drag) moveTo(LAB.navDayAt(svg, pendX));
          });
        }
      });
      function endDrag(e) {
        if (!drag) return;
        drag = null;
        try { nav.releasePointerCapture(e.pointerId); } catch (err) { /* already released */ }
        const p = LAB.nearestPreset(LAB.winOf(ctx.state), 2);
        if (p) {
          const patch = { period: p };
          if (resMode === 'auto') patch.resolution = autoRes(PRESET_SPAN[p]);
          ctx.set(patch);
        }
      }
      nav.addEventListener('pointerup', endDrag);
      nav.addEventListener('pointercancel', endDrag);

      /* The same brush for the keyboard: two ARIA sliders. Arrow = 1 day,
         PageUp/Down = 7, Home/End = as far as this edge can go. */
      function handleKeys(el, isStart) {
        el.addEventListener('keydown', function (e) {
          const w = LAB.winOf(ctx.state);
          let d = isStart ? w.d0 : w.d1;
          if (e.key === 'ArrowRight' || e.key === 'ArrowUp') d += 1;
          else if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') d -= 1;
          else if (e.key === 'PageUp') d += 7;
          else if (e.key === 'PageDown') d -= 7;
          else if (e.key === 'Home') d = isStart ? 0 : w.d0 + 0.75;
          else if (e.key === 'End') d = isStart ? w.d1 - 0.75 : 365;
          else return;
          e.preventDefault();
          if (isStart) applyWin(Math.max(0, Math.min(d, w.d1 - 0.75)), w.d1);
          else applyWin(w.d0, Math.min(365, Math.max(d, w.d0 + 0.75)));
        });
      }
      handleKeys(h0, true);
      handleKeys(h1, false);

      /* ---- the one yellow act ---------------------------------------------- */

      calc.addEventListener('click', function () {
        clearTimeout(flashT);
        calcStatus.textContent = 'calculated — result is current';
        flashT = setTimeout(function () {
          calcStatus.textContent = 'showing last calculated result';
        }, 1600);
      });

      /* ---- go ---------------------------------------------------------------- */

      LAB.tip.attach(infoBtn, 'About this chart');
      LAB.tip.attach(h0, 'Window start — arrows move it');
      LAB.tip.attach(h1, 'Window end — arrows move it');

      const off = ctx.on(paint);
      /* One presentation field (tall chart) plus the automatism's first act:
         the default year window gets its daily bucket. This set() also paints. */
      ctx.set({ chartH: 280, resolution: autoRes(spanOf(ctx.state)) });

      return {
        destroy: function () {
          clearTimeout(flashT);
          if (raf) cancelAnimationFrame(raf);
          if (off) off();
          document.removeEventListener('pointerdown', onDocDown);
          root.removeEventListener('keydown', onRootKey);
          LAB.tip.detach(infoBtn);
          LAB.tip.detach(h0);
          LAB.tip.detach(h1);
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v2'] = {
    num: '2', name: 'Navigator',
    tagline: 'Chart first; the period is a draggable window on one model year, the way a stock chart scrubs time.',
    drive: 'Three word-tabs on top, then the chart. Drag the band under it to pan, drag its edges to stretch, tap the strip to pull the nearest edge over, or hit a preset chip. Chart ▾ opens all nine charts in one grid. Carrier is a word row; the resolution follows the window by itself (the small menu overrides it). The one yellow button computes.',
    period: 'The year strip under the chart is a full brush: drag the band to pan, its edges to resize, tap to bring the nearest edge to the finger. Within two days of a preset the window snaps onto it and the chip lights; a free window dims every chip and states itself in words. Two slim slider handles give the same brush to the keyboard: arrows a day, PageUp/Down a week, Home/End as far as the edge goes.',
    cost: { clicks: 4, keys: 14 },
    why: [
      'The chart is what the eyes come for — that was the clearest thing the earlier rounds showed — and today it starts about 420 px down, under two banners and a paragraph of controls. Here it starts around 70 px, at 280 viewBox height instead of 150, and everything that used to stand above it is one line each: the modes stay words, the nine charts move behind one labelled menu button, and the whole choosing apparatus below the chart answers to it rather than the other way round.',
      'The period control is the overview-plus-detail brush that every stock chart and every audio editor converged on: the whole year always visible as a small strip, the current view as a band you drag. The four presets did not disappear — they are chips AND snap targets, so the brush and the chips are one control seen twice, and "winter week" stays a single obvious click. A free window dims the chips and says itself in words, so the screen never claims a preset it is not showing.',
      'Resolution stopped being a question the reader must answer. The bucket follows the window — a year per day, a week per hour, a day per quarter hour — exactly Grafana\'s auto interval, and the active step is always printed in words ("per hour · auto") with a small override menu, because an automatism you cannot see or veto is a bug with good intentions.',
      'The declared keystroke count is 14, above the 8 the brief hoped for, and it is honest: the tall chart and the two brush handles each cost a tab stop on the way down. The click count is 4. The trade was deliberate — this variant spends its budget on reaching the chart fast with the eyes, not with the Tab key; the chips keep every preset one arrow away once you are there.',
    ],
    changed: [
      'The variant draws the entire column: word-tabs, chart header with ⓘ, the 280-high chart, the year-strip brush with snapping and two keyboard handles, preset chips, a Showing sentence, carrier words, auto resolution with override, six stat rows, and the single yellow Calculate button.',
      'The KPI tiles became six one-line stat rows (label left, tabular number right, delta faint) — same figures, a third of the height.',
      'The nine chart buttons became one menu button opening a grid grouped by mode, icon plus word, with a check on the active one.',
      'Resolution is automatic (year → per day, week → per hour, day → per quarter hour) and always stated in words; a manual override menu keeps all three steps reachable.',
      'The grey compute banner became the column\'s only yellow surface: one yellow key that produces the result, Braun ET66 style.',
    ],
    source: 'The overview-plus-detail navigator every stock chart ships (Highcharts Stock), Grafana\'s auto-interval rule for the bucket, and the round-2 finding that the chart — not the picker — is what the column is for.',
    link: { title: 'Highcharts Stock — the navigator', url: 'https://www.highcharts.com/docs/stock/navigator' },
  };
})();
