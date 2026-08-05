/* ============================================================================
   VARIANT 9 — "Duet": overview and detail as two real charts.

   The whole model year is ALWAYS on screen as a small true chart (paintResult
   on a second container with its own year-state); the current period is a teal
   band brushed directly across it. The big chart below is the same physics
   through the same arithmetic, zoomed to that band. The four presets are chips
   between the two — bookmarks, two-way bound to the band. Resolution follows
   the window (Grafana's rule), stated in words, with a small override menu.

   Everything lives inside root[data-var="v9"]; all CSS in v9.css behind that
   same selector. The skeleton nodes are persistent — paint() only rewrites
   leaves (the two chart containers, the figure rows, texts, classes) so focus
   on chips, tabs, handles and buttons survives every repaint.
   ============================================================================ */
(function () {
  'use strict';

  var MONTHS = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  var MONTH_LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  var RES_WORD = { quarter: 'per quarter hour', hour: 'per hour', day: 'per day' };

  /* Day-of-year float -> "12 May", for the two sliders' aria-valuetext. */
  function dayLabel(doy) {
    var d = Math.max(0, Math.min(364, Math.floor(doy)));
    var m = 0;
    while (d >= MONTH_LEN[m]) { d -= MONTH_LEN[m]; m++; }
    return (d + 1) + ' ' + MONTHS[m];
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v9'] = {
    mount: function (root, ctx) {
      var LAB = ctx.LAB;
      var doc = root.ownerDocument;

      /* ---------------- local, non-model UI state ---------------- */
      var resAuto = true;     /* resolution follows the window until overridden */
      var figsOpen = false;   /* the last two key figures                       */
      var openPop = null;     /* 'chart' | 'res' | 'info'                      */
      var yearSig = '';       /* what the year navigator was last painted with */
      var drag = null;        /* live brush drag                               */
      var calcTimer = 0;

      /* The automatism: bucket follows the window. A rank, not a measurement —
         a year per day, a week per hour, a day per quarter hour. */
      function autoResFor(state) {
        var w = LAB.winOf(state);
        var span = w.d1 - w.d0;
        if (span <= 2.5) return 'quarter';
        if (span <= 45) return 'hour';
        return 'day';
      }

      /* ---------------- skeleton (persistent nodes) ---------------- */
      root.innerHTML =
        '<header class="v9__top">' +
        '<div class="v9__modes" role="tablist" aria-label="Mode" data-rove>' +
        LAB.MODES.map(function (m) {
          return '<button type="button" role="tab" class="v9__mode" data-mode="' + m.id +
            '" aria-selected="false" tabindex="-1">' + LAB.esc(m.label) + '</button>';
        }).join('') +
        '</div>' +
        '<img class="v9__logo" src="assets/lux-logo.svg" alt="LUX">' +
        '</header>' +

        '<div class="v9__chartbar">' +
        '<h2 class="v9__title"></h2>' +
        '<button type="button" class="v9__info" aria-label="About this chart" aria-haspopup="dialog" aria-expanded="false">' +
        LAB.icon('info', 16) + '</button>' +
        '<button type="button" class="v9__menubtn" aria-haspopup="menu" aria-expanded="false">' +
        LAB.icon('grid4', 14) + '<span>Chart</span>' + LAB.icon('chevron', 12) + '</button>' +
        '<button type="button" class="v9__stepbtn" aria-haspopup="menu" aria-expanded="false" aria-label="Resolution">' +
        '<span class="v9__step-word"></span>' + LAB.icon('chevron', 12) + '</button>' +
        '<div class="v9__pop v9__pop--info" role="dialog" aria-label="About this chart" tabindex="-1" hidden></div>' +
        '<div class="v9__pop v9__pop--chart" role="menu" aria-label="All nine charts" hidden></div>' +
        '<div class="v9__pop v9__pop--res" role="menu" aria-label="Resolution" hidden></div>' +
        '</div>' +

        '<div class="v9__yearwrap">' +
        '<div class="v9__year"></div>' +
        '<div class="v9__brush">' +
        '<div class="v9__band"></div>' +
        '<div class="v9__handle v9__handle--a" role="slider" tabindex="0" aria-orientation="horizontal"' +
        ' aria-label="Window start" aria-valuemin="0" aria-valuemax="365"><span class="v9__grip"></span></div>' +
        '<div class="v9__handle v9__handle--b" role="slider" tabindex="0" aria-orientation="horizontal"' +
        ' aria-label="Window end" aria-valuemin="0" aria-valuemax="365"><span class="v9__grip"></span></div>' +
        '</div>' +
        '</div>' +

        '<div class="v9__chips">' +
        '<div class="v9__chiprow" role="radiogroup" aria-label="Period" data-rove>' +
        ['year', 'winter', 'summer', 'day'].map(function (id) {
          return '<button type="button" role="radio" class="v9__chip" data-period="' + id +
            '" aria-checked="false" tabindex="-1">' + LAB.esc(LAB.option('period', id).label) + '</button>';
        }).join('') +
        '</div>' +
        '<span class="v9__free"></span>' +
        '</div>' +

        '<div class="v9__main" data-main-chart></div>' +

        '<div class="v9__carrier" role="radiogroup" aria-label="Carrier" data-rove>' +
        '<span class="v9__rowword" aria-hidden="true">Carrier</span>' +
        LAB.param('carrier').options.map(function (o) {
          return '<button type="button" role="radio" class="v9__car" data-carrier="' + o.id +
            '" aria-checked="false" tabindex="-1">' + LAB.esc(o.label) + '</button>';
        }).join('') +
        '</div>' +

        '<div class="v9__figs">' +
        '<div class="v9__figs-head">' +
        '<span class="v9__rowword">Key figures</span>' +
        '<button type="button" class="v9__figs-toggle" aria-expanded="false">' +
        '<span class="v9__figs-word">All figures</span>' + LAB.icon('chevron', 12) + '</button>' +
        '</div>' +
        '<div class="v9__figs-rows"></div>' +
        '</div>' +

        '<button type="button" class="v9__calc">' +
        '<span class="v9__calc-ic">' + LAB.icon('play', 18) + '</span>' +
        '<span class="v9__calc-words"><b>Calculate year</b>' +
        '<span class="v9__calc-sub" aria-live="polite"> — showing last calculated result</span></span>' +
        '</button>';

      /* ---------------- refs ---------------- */
      var modeRow = root.querySelector('.v9__modes');
      var titleEl = root.querySelector('.v9__title');
      var infoBtn = root.querySelector('.v9__info');
      var menuBtn = root.querySelector('.v9__menubtn');
      var stepBtn = root.querySelector('.v9__stepbtn');
      var stepWord = root.querySelector('.v9__step-word');
      var yearEl = root.querySelector('.v9__year');
      var brush = root.querySelector('.v9__brush');
      var band = root.querySelector('.v9__band');
      var hA = root.querySelector('.v9__handle--a');
      var hB = root.querySelector('.v9__handle--b');
      var chipRow = root.querySelector('.v9__chiprow');
      var freeEl = root.querySelector('.v9__free');
      var mainEl = root.querySelector('.v9__main');
      var carRow = root.querySelector('.v9__carrier');
      var figsRows = root.querySelector('.v9__figs-rows');
      var figsToggle = root.querySelector('.v9__figs-toggle');
      var figsWord = root.querySelector('.v9__figs-word');
      var calcBtn = root.querySelector('.v9__calc');
      var calcIc = root.querySelector('.v9__calc-ic');
      var calcSub = root.querySelector('.v9__calc-sub');
      var pops = {
        info: root.querySelector('.v9__pop--info'),
        chart: root.querySelector('.v9__pop--chart'),
        res: root.querySelector('.v9__pop--res'),
      };
      var popBtns = { info: infoBtn, chart: menuBtn, res: stepBtn };

      LAB.tip.attach(infoBtn, 'About this chart');
      LAB.tip.attach(hA, 'Window start — drag, or arrow keys');
      LAB.tip.attach(hB, 'Window end — drag, or arrow keys');

      /* ---------------- popovers (one open at a time) ---------------- */
      function closePop(focusBack) {
        if (!openPop) return;
        pops[openPop].hidden = true;
        popBtns[openPop].setAttribute('aria-expanded', 'false');
        if (focusBack) popBtns[openPop].focus();
        openPop = null;
      }

      function buildPop(name, state) {
        if (name === 'chart') {
          pops.chart.innerHTML = LAB.MODES.map(function (m) {
            return '<div class="v9__group" aria-hidden="true">' + LAB.esc(m.label) + '</div>' +
              LAB.chartsOf(m.id).map(function (c) {
                var on = c.id === state.chart;
                return '<button type="button" role="menuitemradio" class="v9__mi" data-chart="' + c.id +
                  '" aria-checked="' + on + '" tabindex="-1">' + LAB.icon(c.icon, 16) +
                  '<span class="v9__mi-word">' + LAB.esc(c.label) + '</span>' +
                  (on ? '<span class="v9__mi-check">' + LAB.icon('check', 14) + '</span>' : '') +
                  '</button>';
              }).join('');
          }).join('');
        } else if (name === 'res') {
          var rows = [{ id: 'auto', label: 'Auto — follows the window', icon: 'dial', on: resAuto }]
            .concat(LAB.param('resolution').options.map(function (o) {
              return { id: o.id, label: o.label, icon: o.icon, on: !resAuto && state.resolution === o.id };
            }));
          pops.res.innerHTML = rows.map(function (r) {
            return '<button type="button" role="menuitemradio" class="v9__mi" data-res="' + r.id +
              '" aria-checked="' + r.on + '" tabindex="-1">' + LAB.icon(r.icon, 16) +
              '<span class="v9__mi-word">' + LAB.esc(r.label) + '</span>' +
              (r.on ? '<span class="v9__mi-check">' + LAB.icon('check', 14) + '</span>' : '') +
              '</button>';
          }).join('');
        } else {
          var c = LAB.chart(state.chart);
          pops.info.innerHTML = '<h3 class="v9__pop-h">' + LAB.esc(c.label) + '</h3>' +
            '<p class="v9__pop-p">' + LAB.esc(c.blurb) + '</p>' +
            '<p class="v9__pop-p"><b>Showing:</b> ' + LAB.esc(LAB.label(state)) + '</p>';
        }
      }

      function openPopover(name) {
        if (openPop === name) { closePop(true); return; }
        closePop(false);
        buildPop(name, ctx.state);
        pops[name].hidden = false;
        popBtns[name].setAttribute('aria-expanded', 'true');
        openPop = name;
        if (name === 'info') { pops.info.focus(); return; }
        var checked = pops[name].querySelector('[aria-checked="true"]') || pops[name].querySelector('button');
        if (checked) checked.focus();
      }

      function popKey(e) {
        if (e.key === 'Escape') { e.preventDefault(); closePop(true); return; }
        if (e.key === 'Tab') { closePop(true); return; }   /* focus moves on from the button */
        var items = [].slice.call(e.currentTarget.querySelectorAll('button'));
        if (!items.length) return;
        var i = items.indexOf(doc.activeElement);
        var j = null;
        if (e.key === 'ArrowDown') j = i < 0 ? 0 : (i + 1) % items.length;
        else if (e.key === 'ArrowUp') j = i < 0 ? items.length - 1 : (i + items.length - 1) % items.length;
        else if (e.key === 'Home') j = 0;
        else if (e.key === 'End') j = items.length - 1;
        if (j === null) return;
        e.preventDefault();
        items[j].focus();
      }
      pops.chart.addEventListener('keydown', popKey);
      pops.res.addEventListener('keydown', popKey);
      pops.info.addEventListener('keydown', popKey);

      function onDocDown(e) {
        if (!openPop) return;
        var t = e.target;
        if (root.contains(t) && t.closest &&
          (t.closest('.v9__pop') || t.closest('.v9__info, .v9__menubtn, .v9__stepbtn'))) return;
        closePop(false);
      }
      doc.addEventListener('pointerdown', onDocDown, true);

      /* ---------------- the brush ---------------- */
      /* The overlay is aligned exactly to the chart's plot area (see v9.css),
         so pointer x -> day of year is a straight linear map. */
      function dayAt(clientX) {
        var r = brush.getBoundingClientRect();
        if (!r.width) return 0;
        return Math.max(0, Math.min(365, ((clientX - r.left) / r.width) * 365));
      }
      function edgeSet(fixedDay, movingDay) {
        var m = Math.max(0, Math.min(365, movingDay));
        ctx.set({ win: { d0: Math.min(fixedDay, m), d1: Math.max(fixedDay, m) } });
      }
      function onBrushDown(e) {
        if (e.button !== undefined && e.button > 0) return;
        closePop(false);
        var w = LAB.winOf(ctx.state);
        var r = brush.getBoundingClientRect();
        var pxPerDay = r.width / 365;
        var d = dayAt(e.clientX);
        var distA = Math.abs(d - w.d0) * pxPerDay;
        var distB = Math.abs(d - w.d1) * pxPerDay;
        if (Math.min(distA, distB) <= 14) {
          /* grab the nearest edge without jumping it to the pointer */
          var aNear = distA <= distB;
          drag = { kind: 'edge', fixed: aNear ? w.d1 : w.d0, grab: d - (aNear ? w.d0 : w.d1) };
        } else if (d > w.d0 && d < w.d1) {
          drag = { kind: 'move', grab: d - w.d0, span: w.d1 - w.d0 };
        } else {
          /* a click outside the band throws the nearest edge there */
          drag = { kind: 'edge', fixed: d < w.d0 ? w.d1 : w.d0, grab: 0 };
          edgeSet(drag.fixed, d);
        }
        brush.classList.add('is-dragging');
        try { brush.setPointerCapture(e.pointerId); } catch (err) { /* older engines */ }
        e.preventDefault();
      }
      function onBrushMove(e) {
        if (!drag) return;
        var d = dayAt(e.clientX);
        if (drag.kind === 'move') {
          var d0 = Math.max(0, Math.min(365 - drag.span, d - drag.grab));
          ctx.set({ win: { d0: d0, d1: d0 + drag.span } });
        } else {
          edgeSet(drag.fixed, d - drag.grab);
        }
      }
      function onBrushEnd() { drag = null; brush.classList.remove('is-dragging'); }
      brush.addEventListener('pointerdown', onBrushDown);
      brush.addEventListener('pointermove', onBrushMove);
      brush.addEventListener('pointerup', onBrushEnd);
      brush.addEventListener('pointercancel', onBrushEnd);

      /* The keyboard path over the same band: two ARIA sliders.
         Arrows = 1 day, PgUp/PgDn = 7, Home/End = the edges of what is legal. */
      function onHandleKey(e) {
        var isA = e.currentTarget === hA;
        var w = LAB.winOf(ctx.state);
        var cur = isA ? w.d0 : w.d1;
        var d = null;
        if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') d = cur - 1;
        else if (e.key === 'ArrowRight' || e.key === 'ArrowUp') d = cur + 1;
        else if (e.key === 'PageDown') d = cur - 7;
        else if (e.key === 'PageUp') d = cur + 7;
        else if (e.key === 'Home') d = isA ? 0 : w.d0 + 1;
        else if (e.key === 'End') d = isA ? w.d1 - 1 : 365;
        if (d === null) return;
        e.preventDefault();
        edgeSet(isA ? w.d1 : w.d0, d);
      }
      hA.addEventListener('keydown', onHandleKey);
      hB.addEventListener('keydown', onHandleKey);

      /* ---------------- the compute act ---------------- */
      function doCalc() {
        clearTimeout(calcTimer);
        calcBtn.classList.add('is-done');
        calcIc.innerHTML = LAB.icon('check', 18);
        calcSub.textContent = ' — calculated, result is current';
        calcTimer = setTimeout(function () {
          calcBtn.classList.remove('is-done');
          calcIc.innerHTML = LAB.icon('play', 18);
          calcSub.textContent = ' — showing last calculated result';
        }, 1800);
      }

      /* ---------------- one click listener for the whole column ---------------- */
      function onClick(e) {
        var t = e.target;
        if (!t.closest) return;
        var mi = t.closest('.v9__mi');
        if (mi) {
          if (mi.dataset.chart) { ctx.set({ chart: mi.dataset.chart }); closePop(true); return; }
          if (mi.dataset.res) {
            if (mi.dataset.res === 'auto') { resAuto = true; ctx.set({ resolution: autoResFor(ctx.state) }); }
            else { resAuto = false; ctx.set({ resolution: mi.dataset.res }); }
            closePop(true); return;
          }
        }
        var mode = t.closest('.v9__mode');
        if (mode) { ctx.set({ mode: mode.dataset.mode }); return; }
        var chip = t.closest('.v9__chip');
        if (chip) { ctx.set({ period: chip.dataset.period }); return; }
        var car = t.closest('.v9__car');
        if (car) { ctx.set({ carrier: car.dataset.carrier }); return; }
        if (t.closest('.v9__info')) { openPopover('info'); return; }
        if (t.closest('.v9__menubtn')) { openPopover('chart'); return; }
        if (t.closest('.v9__stepbtn')) { openPopover('res'); return; }
        if (t.closest('.v9__figs-toggle')) { figsOpen = !figsOpen; paintFigs(ctx.state); return; }
        if (t.closest('.v9__calc')) { doCalc(); return; }
      }
      root.addEventListener('click', onClick);

      /* Roving tabindex in the three word-rows; Escape closes any popover. */
      function onRootKey(e) {
        if (e.key === 'Escape' && openPop) { closePop(true); return; }
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight' && e.key !== 'Home' && e.key !== 'End') return;
        if (!e.target.closest) return;
        if (e.target.closest('.v9__pop') || e.target.closest('.v9__handle')) return;
        var row = e.target.closest('[data-rove]');
        if (!row) return;
        var btns = [].slice.call(row.querySelectorAll('button'));
        var i = btns.indexOf(e.target.closest('button'));
        if (i < 0) return;
        var j;
        if (e.key === 'Home') j = 0;
        else if (e.key === 'End') j = btns.length - 1;
        else j = (i + (e.key === 'ArrowRight' ? 1 : btns.length - 1)) % btns.length;
        e.preventDefault();
        btns[j].focus();
        btns[j].click();
      }
      root.addEventListener('keydown', onRootKey);

      /* ---------------- paint ---------------- */
      function paintFigs(state) {
        var list = LAB.KPIS[state.mode] || [];
        var f = LAB.factorOf(state);
        figsRows.innerHTML = (figsOpen ? list : list.slice(0, 4)).map(function (k) {
          var v = k.scale ? k.base * f : k.base;
          var dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v9__fig">' +
            '<span class="v9__fig-label">' + LAB.esc(k.label) + '</span>' +
            '<span class="v9__fig-val">' + LAB.num(v, dec) +
            '<span class="v9__fig-unit">' + LAB.esc(k.unit) + '</span></span>' +
            '<span class="v9__fig-delta">' + LAB.esc(k.delta) + '</span>' +
            '</div>';
        }).join('');
        figsWord.textContent = figsOpen ? 'Fewer figures' : 'All figures';
        figsToggle.setAttribute('aria-expanded', String(figsOpen));
      }

      function paint(state) {
        /* The automatism first: if the bucket should follow the window and does
           not yet, set it and let the fresh notification do the painting. */
        if (resAuto) {
          var want = autoResFor(state);
          if (state.resolution !== want) { ctx.set({ resolution: want }); return; }
        }

        /* mode line-tabs */
        [].forEach.call(modeRow.querySelectorAll('.v9__mode'), function (b) {
          var on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        /* chart title + the step in words */
        titleEl.textContent = LAB.chart(state.chart).label;
        stepWord.textContent = RES_WORD[state.resolution] + (resAuto ? ' · auto' : '');

        /* the year navigator — a real chart; repaint only when its own drawing
           inputs move (never on a window change: the year is the year). */
        var sig = state.chart + '|' + state.carrier + '|' + state.resolution;
        if (sig !== yearSig) {
          yearSig = sig;
          LAB.paintResult(yearEl, {
            mode: state.mode, chart: state.chart, carrier: state.carrier,
            resolution: state.resolution, period: 'year', chartH: 120,
          });
          /* The navigator is operated through the brush and the two sliders;
             its own hover/focus layer would be a second, buried tab stop. */
          var ysvg = yearEl.querySelector('.res__svg');
          if (ysvg) { ysvg.setAttribute('tabindex', '-1'); ysvg.setAttribute('aria-hidden', 'true'); }
        }

        /* the band mirrors the state — the state never mirrors the band */
        var w = LAB.winOf(state);
        var p0 = (w.d0 / 365) * 100;
        var p1 = (w.d1 / 365) * 100;
        band.style.left = p0 + '%';
        band.style.width = (p1 - p0) + '%';
        hA.style.left = 'calc(' + p0 + '% - 12px)';
        hB.style.left = 'calc(' + p1 + '% - 12px)';
        hA.setAttribute('aria-valuenow', String(Math.round(w.d0)));
        hA.setAttribute('aria-valuemax', String(Math.round(w.d1)));
        hA.setAttribute('aria-valuetext', dayLabel(w.d0));
        hB.setAttribute('aria-valuenow', String(Math.round(w.d1)));
        hB.setAttribute('aria-valuemin', String(Math.round(w.d0)));
        hB.setAttribute('aria-valuetext', dayLabel(w.d1));

        /* chips + the free-window words (two-way: a band on a preset lights
           the chip, a chip moves the band) */
        var chips = [].slice.call(chipRow.querySelectorAll('.v9__chip'));
        var lit = null;
        chips.forEach(function (b) {
          var on = !state.win && b.dataset.period === state.period;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          if (on) lit = b;
        });
        chips.forEach(function (b) { b.tabIndex = (lit ? b === lit : b === chips[0]) ? 0 : -1; });
        freeEl.textContent = state.win ? LAB.windowLabel(w) : '';

        /* the detail chart — the real state, hover and all */
        LAB.paintResult(mainEl, state);

        /* carrier words */
        [].forEach.call(carRow.querySelectorAll('.v9__car'), function (b) {
          var on = b.dataset.carrier === state.carrier;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        paintFigs(state);
      }

      var off = ctx.on(paint);
      /* One presentation patch at mount; its notification is the first paint. */
      ctx.set({ chartH: 240, resolution: autoResFor(ctx.state) });

      return {
        destroy: function () {
          if (off) off();
          doc.removeEventListener('pointerdown', onDocDown, true);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onRootKey);
          clearTimeout(calcTimer);
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v9'] = {
    num: '9',
    name: 'Duet',
    tagline: 'Overview and detail as two real charts: the whole year is always on screen, and the period is a teal band you drag across it.',
    drive: 'Chart ▾ opens all nine charts, icon and word. Frame time by dragging the teal band on the small year chart — the edges resize it, a click outside it throws the nearest edge there, the chips underneath are the four bookmarks. The words under the big chart switch carrier; the yellow button calculates.',
    period: 'The year never leaves the screen: it IS the small upper chart, drawn by the same arithmetic as the big one. The current period is a teal band on it — drag the band to move the window, drag an edge to resize it, click beside it to jump the nearest edge, or press one of the four chips. A band that lands on a preset becomes that preset, and picking a preset moves the band; a free window is spelled out in words next to the chips. Two focusable handles drive the same band without a mouse (arrows = 1 day, PgUp/PgDn = 7, Home/End = the edges). Resolution follows the window and says so in words ("per day · auto"); the small menu behind those words overrides it.',
    cost: { clicks: 4, keys: 14 },
    why: [
      'Round 2 kept asking which period button to press; this column tries to dissolve the question instead of answering it faster. Overview plus detail — the arrangement Cockburn, Karlson and Bederson\'s survey found to beat zooming-in-place precisely because context never disappears — keeps the whole year visible at all times above the zoomed view, so nobody has to remember where the winter week lives: it is visibly the left edge of the year. And because the band IS the state, the chips, the label and the brush can never disagree.',
      'The navigator is not a thumbnail or a schematic strip: it is a second real chart of the same series through the same arithmetic (paintResult called twice, once with a pinned year-state), so a spike seen in the overview is exactly the spike landed on when it is brushed. Dimmed fills and no legend keep it quiet; the detail chart below carries the hover, the legend and the data-main-chart mark.',
      'Resolution stopped being a question: the bucket follows the window — per day for a year, per hour for a week, per quarter hour for a day, Grafana\'s rule — printed in words beside the chart title with a small override menu behind them. The choice moved; it did not disappear. That, plus folding the nine chart buttons into one menu, brings the column to 18 open controls with all nine charts, all four bookmarks and all six figures one obvious step away.',
      'The honest price: the year strip spends about 130 px that a plain preset row would not, so the detail chart tops out near 230 px — inside the brief, but with little air. And on the Duration curve the navigator sorts its year too, so there the band reads as a share of the year rather than a stretch of calendar; the chips remain the calendar path in that one chart.',
    ],
    changed: [
      'The four period buttons became four chips under a year navigator that is itself a real chart; a free window exists at all — draggable, resizable, keyboard-steppable, spelled out in words, and snapping back to a preset when it lands on one.',
      'The six KPI tiles became four quiet rows with an "All figures" toggle for the last two — reachable, never deleted.',
      'The nine chart buttons moved into one "Chart ▾" menu (icon and word, grouped by mode); the three modes became line tabs in the header next to the logo.',
      'Resolution became automatic-with-override, stated in words ("per day · auto"); the grey compute banner became the column\'s only yellow surface, a Calculate button at the foot.',
    ],
    source: 'The overview+detail literature (Cockburn et al., ACM Computing Surveys 2009); the band is the Grafana / ECharts dataZoom navigator pattern rebuilt on LAB.paintResult called twice with two states; the band-to-preset snap is model.js\'s own reconcile rule doing the work.',
    link: { title: 'Cockburn, Karlson & Bederson — A review of overview+detail, zooming, and focus+context interfaces', url: 'https://dl.acm.org/doi/10.1145/1456650.1456652' },
  };
})();
