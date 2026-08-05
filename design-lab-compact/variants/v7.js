/* ============================================================================
   VARIANT 7 — "Ledger": typographic quiet, no boxes.

   The bet: a results column is a reading, not a dashboard of cards. So there
   is not one framed box in it — only white, hairlines, and weight. Choosing
   is done by clicking words: the chart title itself opens the list of nine,
   the periods are four text links with a teal underline, the carriers are a
   quiet word row, and the resolution is one word that follows the zoom.
   The chart is the biggest thing on the sheet and it earns the interaction:
   drag across the plot to zoom into any window (Grafana's gesture),
   double-click to get the year back. Yellow appears exactly once, 8 by 8
   pixels, on the one act that computes.

   Everything lives under [data-var="v7"]; all CSS is in v7.css behind that
   same selector. Nothing outside these two files is touched.
   ============================================================================ */
(function () {
  'use strict';

  var PERIOD_ORDER = ['year', 'winter', 'summer', 'day'];

  /* Resolution follows the window the way Grafana's interval does: the finer
     the window, the finer the step. A rank, not a measurement. */
  function autoResFor(span) {
    return span <= 3 ? 'quarter' : span <= 90 ? 'hour' : 'day';
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v7'] = {
    mount: function (root, ctx) {
      var LAB = ctx.LAB || window.LAB;
      var calcTimer = 0;
      /* 'auto' until the reader grabs the resolution word by hand. Presentation
         state, so it lives here, not on the model state. */
      var resMode = 'auto';

      /* ------------------------------------------------------- the skeleton */

      var modeBtns = LAB.MODES.map(function (m) {
        return '<button type="button" role="tab" class="v7__mode" data-mode="' + m.id + '"' +
          ' aria-selected="false" tabindex="-1">' + LAB.esc(m.label) + '</button>';
      }).join('');

      var prevMode = null;
      var menuItems = LAB.CHARTS.map(function (c) {
        var group = prevMode && prevMode !== c.mode ? ' v7__mitem--group' : '';
        prevMode = c.mode;
        return '<button type="button" role="option" class="v7__mitem' + group + '" data-chart="' + c.id + '"' +
          ' aria-selected="false" tabindex="-1">' +
          '<span class="v7__mic" aria-hidden="true">' + LAB.icon(c.icon, 18) + '</span>' +
          '<span class="v7__mword">' + LAB.esc(c.label) + '</span>' +
          '<span class="v7__mcheck" aria-hidden="true">' + LAB.icon('check', 14) + '</span></button>';
      }).join('');

      var periodBtns = PERIOD_ORDER.map(function (id, i) {
        var o = LAB.option('period', id);
        return (i ? '<span class="v7__dot" aria-hidden="true">·</span>' : '') +
          '<button type="button" role="radio" class="v7__word v7__p" data-period="' + id + '"' +
          ' aria-checked="false" tabindex="-1">' + LAB.esc(o.label) + '</button>';
      }).join('');

      var carrierBtns = LAB.param('carrier').options.map(function (o, i) {
        return (i ? '<span class="v7__dot" aria-hidden="true">·</span>' : '') +
          '<button type="button" role="radio" class="v7__word v7__c" data-carrier="' + o.id + '"' +
          ' aria-checked="false" tabindex="-1">' + LAB.esc(o.label) + '</button>';
      }).join('');

      root.innerHTML =
        '<header class="v7__top">' +
        '<span class="v7__eyebrow">Results</span>' +
        '<div class="v7__modes" role="tablist" aria-label="Mode">' + modeBtns + '</div>' +
        '<img class="v7__logo" src="assets/lux-logo.svg" alt="LUX">' +
        '</header>' +
        '<div class="v7__charthead">' +
        '<button type="button" class="v7__title" aria-haspopup="listbox" aria-expanded="false">' +
        '<span class="v7__title-word"></span>' + LAB.icon('chevron', 14) + '</button>' +
        '<button type="button" class="v7__info" aria-label="About this chart" aria-expanded="false">' +
        LAB.icon('info', 16) + '</button>' +
        '<div class="v7__menu" role="listbox" aria-label="Chart" hidden>' + menuItems + '</div>' +
        '<div class="v7__pop" role="note" hidden>' +
        '<p class="v7__pop-blurb"></p><p class="v7__pop-sentence"></p></div>' +
        '</div>' +
        '<div class="v7__chart" data-main-chart>' +
        '<div class="v7__chartpaint"></div>' +
        '<div class="v7__band" hidden aria-hidden="true"></div>' +
        '</div>' +
        '<p class="v7__hint">drag to zoom · double-click for the year</p>' +
        '<div class="v7__periods" role="radiogroup" aria-label="Period">' + periodBtns +
        '<span class="v7__winlabel" hidden></span></div>' +
        '<div class="v7__legend"></div>' +
        '<p class="v7__sentence"></p>' +
        '<div class="v7__carrierline">' +
        '<div class="v7__carrierrow" role="radiogroup" aria-label="Carrier">' + carrierBtns + '</div>' +
        '<button type="button" class="v7__res"></button>' +
        '</div>' +
        '<div class="v7__kpis"></div>' +
        '<div class="v7__calc">' +
        '<button type="button" class="v7__calcbtn">' +
        '<span class="v7__calcdot" aria-hidden="true"></span>Calculate year</button>' +
        '<span class="v7__calcnote" role="status">showing last calculated result</span>' +
        '</div>';

      var titleBtn = root.querySelector('.v7__title');
      var titleWord = root.querySelector('.v7__title-word');
      var infoBtn = root.querySelector('.v7__info');
      var menu = root.querySelector('.v7__menu');
      var pop = root.querySelector('.v7__pop');
      var popBlurb = root.querySelector('.v7__pop-blurb');
      var popSentence = root.querySelector('.v7__pop-sentence');
      var chartWrap = root.querySelector('.v7__chart');
      var chartPaint = root.querySelector('.v7__chartpaint');
      var band = root.querySelector('.v7__band');
      var modesEl = root.querySelector('.v7__modes');
      var periodsEl = root.querySelector('.v7__periods');
      var winLabel = root.querySelector('.v7__winlabel');
      var legendEl = root.querySelector('.v7__legend');
      var sentenceEl = root.querySelector('.v7__sentence');
      var carrierEl = root.querySelector('.v7__carrierrow');
      var resBtn = root.querySelector('.v7__res');
      var kpisEl = root.querySelector('.v7__kpis');
      var calcNote = root.querySelector('.v7__calcnote');

      if (LAB.tip) LAB.tip.attach(infoBtn, 'About this chart');

      /* ---------------------------------------------------- paint the state */

      function paint(state) {
        LAB.paintResult(chartPaint, state);

        titleWord.textContent = LAB.chart(state.chart).label;
        [].forEach.call(menu.querySelectorAll('.v7__mitem'), function (it) {
          var on = it.dataset.chart === state.chart;
          it.classList.toggle('is-on', on);
          it.setAttribute('aria-selected', String(on));
          it.tabIndex = on ? 0 : -1;
        });

        [].forEach.call(modesEl.querySelectorAll('.v7__mode'), function (b) {
          var on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        var anyPeriod = false;
        [].forEach.call(periodsEl.querySelectorAll('.v7__p'), function (b) {
          var on = !state.win && b.dataset.period === state.period;
          if (on) anyPeriod = true;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        /* A free window checks no preset; the row must stay tabbable. */
        if (!anyPeriod) {
          var firstP = periodsEl.querySelector('.v7__p');
          if (firstP) firstP.tabIndex = 0;
        }
        if (state.win) {
          winLabel.hidden = false;
          winLabel.textContent = LAB.windowLabel(LAB.winOf(state));
        } else {
          winLabel.hidden = true;
          winLabel.textContent = '';
        }

        legendEl.innerHTML = LAB.metrics(state).rows.map(function (s) {
          return '<div class="v7__lrow">' +
            '<span class="res__legend-mark res__legend-mark--' + s.shape + ' res__legend-mark--s' + s.slot + '" aria-hidden="true"></span>' +
            '<span class="v7__lname v7__lname--s' + s.slot + '">' + LAB.esc(s.name) + '</span>' +
            '<span class="v7__lval">' + LAB.num(s.mwh, 0) + ' MWh</span>' +
            '<span class="v7__lshare">' + LAB.num(s.share, 0) + ' %</span></div>';
        }).join('');

        sentenceEl.textContent = LAB.label(state);

        [].forEach.call(carrierEl.querySelectorAll('.v7__c'), function (b) {
          var on = b.dataset.carrier === state.carrier;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        var resWord = LAB.option('resolution', state.resolution).label;
        resBtn.textContent = resWord + (resMode === 'auto' ? ' · auto' : '');
        resBtn.setAttribute('aria-label', 'Resolution: ' + resWord +
          (resMode === 'auto' ? ', automatic — follows the zoom' : ', set by hand') +
          '. Activate to change.');

        kpisEl.innerHTML = (LAB.KPIS[state.mode] || []).map(function (k) {
          var v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          var dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v7__kpi">' +
            '<span class="v7__kval">' + LAB.num(v, dec) +
            '<span class="v7__kunit">' + LAB.esc(k.unit) + '</span></span>' +
            '<span class="v7__klabel">' + LAB.esc(k.label) +
            ' <span class="v7__kdelta">' + LAB.esc(k.delta) + '</span></span></div>';
        }).join('');

        popBlurb.textContent = LAB.chart(state.chart).blurb;
        popSentence.textContent = LAB.label(state);
      }

      /* -------------------------------------------- menu, popover, choosing */

      function openMenu() {
        menu.hidden = false;
        titleBtn.setAttribute('aria-expanded', 'true');
        var cur = menu.querySelector('.v7__mitem.is-on') || menu.querySelector('.v7__mitem');
        if (cur) cur.focus();
      }
      function closeMenu(back) {
        if (menu.hidden) return;
        menu.hidden = true;
        titleBtn.setAttribute('aria-expanded', 'false');
        if (back) titleBtn.focus();
      }
      function openPop() {
        pop.hidden = false;
        infoBtn.setAttribute('aria-expanded', 'true');
      }
      function closePop(back) {
        if (pop.hidden) return;
        pop.hidden = true;
        infoBtn.setAttribute('aria-expanded', 'false');
        if (back) infoBtn.focus();
      }

      /* Fold the automatic resolution into the SAME patch that moves the
         window — never a second set from inside a listener. */
      function withRes(patch, span) {
        if (resMode === 'auto') patch.resolution = autoResFor(span);
        return patch;
      }

      function cycleRes() {
        var cur = ctx.state.resolution;
        if (resMode === 'auto') {
          resMode = 'manual';
          ctx.set({ resolution: 'quarter' });
        } else if (cur === 'quarter') {
          ctx.set({ resolution: 'hour' });
        } else if (cur === 'hour') {
          ctx.set({ resolution: 'day' });
        } else {
          resMode = 'auto';
          var w = LAB.winOf(ctx.state);
          ctx.set({ resolution: autoResFor(w.d1 - w.d0) });
        }
      }

      function calcNow() {
        calcNote.textContent = 'calculated — up to date';
        clearTimeout(calcTimer);
        calcTimer = setTimeout(function () {
          calcNote.textContent = 'showing last calculated result';
        }, 1800);
      }

      function onClick(e) {
        var b = e.target.closest('.v7__mode');
        if (b) { ctx.set({ mode: b.dataset.mode }); return; }
        if (e.target.closest('.v7__title')) {
          if (menu.hidden) openMenu(); else closeMenu(false);
          return;
        }
        if (e.target.closest('.v7__info')) {
          if (pop.hidden) openPop(); else closePop(false);
          return;
        }
        b = e.target.closest('.v7__mitem');
        if (b) { ctx.set({ chart: b.dataset.chart }); closeMenu(true); return; }
        b = e.target.closest('.v7__p');
        if (b) {
          var pw = LAB.PRESET_WINDOWS[b.dataset.period];
          ctx.set(withRes({ period: b.dataset.period }, pw.d1 - pw.d0));
          return;
        }
        b = e.target.closest('.v7__c');
        if (b) { ctx.set({ carrier: b.dataset.carrier }); return; }
        if (e.target.closest('.v7__res')) { cycleRes(); return; }
        if (e.target.closest('.v7__calcbtn')) { calcNow(); return; }
      }

      function onRootKey(e) {
        var t = e.target;
        /* Inside the open chart list: arrows walk it, Escape hands focus back. */
        if (!menu.hidden && menu.contains(t)) {
          var its = [].slice.call(menu.querySelectorAll('.v7__mitem'));
          var i = its.indexOf(t);
          if (e.key === 'ArrowDown') { its[Math.min(i + 1, its.length - 1)].focus(); e.preventDefault(); }
          else if (e.key === 'ArrowUp') { its[Math.max(i - 1, 0)].focus(); e.preventDefault(); }
          else if (e.key === 'Home') { its[0].focus(); e.preventDefault(); }
          else if (e.key === 'End') { its[its.length - 1].focus(); e.preventDefault(); }
          else if (e.key === 'Escape') { closeMenu(true); e.preventDefault(); }
          else if (e.key === 'Tab') { closeMenu(false); }
          return;
        }
        if (e.key === 'Escape') {
          if (!menu.hidden) { closeMenu(true); e.preventDefault(); }
          if (!pop.hidden) { closePop(true); e.preventDefault(); }
          return;
        }
        if (t === titleBtn && e.key === 'ArrowDown') { openMenu(); e.preventDefault(); return; }
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
        var btn = t.closest ? t.closest('[role="tab"], [role="radio"]') : null;
        if (!btn || !root.contains(btn)) return;
        var row = [].slice.call(btn.parentElement.querySelectorAll('button'));
        var at = row.indexOf(btn);
        var next = row[(at + (e.key === 'ArrowRight' ? 1 : row.length - 1)) % row.length];
        if (next) { next.focus(); next.click(); }
        e.preventDefault();
      }

      /* A click on the title must not be undone by the document closer that
         fires on the same pointerdown — both title and menu are excluded. */
      function onDocDown(e) {
        if (!menu.hidden && !menu.contains(e.target) && !titleBtn.contains(e.target)) closeMenu(false);
        if (!pop.hidden && !pop.contains(e.target) && !infoBtn.contains(e.target)) closePop(false);
      }

      /* ------------------------------------------- drag to zoom on the plot */

      var dragX0 = null;
      var dragging = false;

      function plotRect() {
        var svg = chartWrap.querySelector('.res__svg');
        if (!svg) return null;
        var sb = svg.getBoundingClientRect();
        if (!sb.width) return null;
        var W = Number(svg.dataset.w) || 400;
        var PL = Number(svg.dataset.pl) || 6;
        var PR = Number(svg.dataset.pr) || 6;
        return { l: sb.left + (PL / W) * sb.width, r: sb.left + ((W - PR) / W) * sb.width };
      }

      function onDragMove(e) {
        if (dragX0 === null) return;
        if (!dragging) {
          if (Math.abs(e.clientX - dragX0) < 5) return;
          dragging = true;
          band.hidden = false;
        }
        var p = plotRect();
        if (!p) return;
        var a = Math.max(p.l, Math.min(dragX0, e.clientX));
        var b = Math.min(p.r, Math.max(dragX0, e.clientX));
        var wr = chartWrap.getBoundingClientRect();
        band.style.left = (a - wr.left) + 'px';
        band.style.width = Math.max(0, b - a) + 'px';
      }

      function endDrag(e, commit) {
        window.removeEventListener('pointermove', onDragMove);
        window.removeEventListener('pointerup', onDragUp);
        window.removeEventListener('pointercancel', onDragCancel);
        band.hidden = true;
        band.style.width = '0px';
        if (commit && dragging && e) {
          var p = plotRect();
          if (p && p.r > p.l) {
            var x0 = Math.min(dragX0, e.clientX);
            var x1 = Math.max(dragX0, e.clientX);
            if (x1 - x0 >= 6) {
              var w = LAB.winOf(ctx.state);
              var span = w.d1 - w.d0;
              var f0 = Math.max(0, Math.min(1, (x0 - p.l) / (p.r - p.l)));
              var f1 = Math.max(0, Math.min(1, (x1 - p.l) / (p.r - p.l)));
              var d0 = w.d0 + f0 * span;
              var d1 = w.d0 + f1 * span;
              ctx.set(withRes({ win: { d0: d0, d1: d1 } }, Math.max(0.75, d1 - d0)));
            }
          }
        }
        dragX0 = null;
        dragging = false;
      }
      function onDragUp(e) { endDrag(e, true); }
      function onDragCancel() { endDrag(null, false); }

      function onChartDown(e) {
        if (e.button !== 0) return;
        dragX0 = e.clientX;
        dragging = false;
        window.addEventListener('pointermove', onDragMove);
        window.addEventListener('pointerup', onDragUp);
        window.addEventListener('pointercancel', onDragCancel);
      }
      function onChartDbl() {
        ctx.set(withRes({ period: 'year' }, 365));
      }

      /* ------------------------------------------------------------- wire up */

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onRootKey);
      chartWrap.addEventListener('pointerdown', onChartDown);
      chartWrap.addEventListener('dblclick', onChartDbl);
      document.addEventListener('pointerdown', onDocDown);

      var off = ctx.on(paint);
      /* One set at mount: the chart's own height. It notifies, which is the
         first paint — so mount draws exactly once. */
      ctx.set({ chartH: 280 });

      return {
        destroy: function () {
          if (off) off();
          clearTimeout(calcTimer);
          endDrag(null, false);
          document.removeEventListener('pointerdown', onDocDown);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onRootKey);
          chartWrap.removeEventListener('pointerdown', onChartDown);
          chartWrap.removeEventListener('dblclick', onChartDbl);
          if (LAB.tip) LAB.tip.detach(infoBtn);
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v7'] = {
    num: '7',
    name: 'Ledger',
    tagline: 'Typographic quiet: no boxes, only hairlines and white — and the chart itself is the zoom control.',
    drive: 'Click the chart title to swap charts; click a quiet word to switch mode, period or carrier. Drag across the plot to zoom into any window; double-click brings the year back. The yellow square marks the one act that computes.',
    period: 'The four presets are text links with a teal underline; a free window comes from dragging on the plot itself, and its dates appear as a grey phrase where the links live. Resolution follows the zoom automatically — always shown in words — and clicking the word overrides it by hand (quarter, hour, day, back to auto).',
    cost: { clicks: 4, keys: 12 },
    why: [
      'The bet is that boxes cost height and attention that a results column does not have. Round 1\'s quietest variant read best precisely because it drew least, so here nothing is framed at all: the column is one white sheet, set in type, with a hairline only where a border would otherwise shout — under the header, between the legend rows, above the compute line. Radius zero everywhere; the rest is white space and weight.',
      'The chart is the biggest thing on the sheet, so it carries the biggest interaction: drag across the plot and the band you drew becomes the window (Grafana\'s gesture), double-click and the year is back. That frees the period controls to shrink into four quiet words, with the free window\'s dates appearing in grey beside them — and it lets the resolution become an automatism with its word always on show and a manual override one click away.',
      'Selection is never carried by colour alone, because the owner cannot rely on colour: every active word is underlined AND heavier, the chosen chart in the list carries a check as well as its weight, and the legend pairs each recoloured series name with the filled-or-open marker shape. Yellow — scarce in this house — appears once, eight pixels square, in front of "Calculate year".',
      'The honest cost: the keyboard errand takes 12 keystrokes, over the 8-key floor, because the tab stops for the info button and the chart itself sit between the title and the period words. The presets keep every named view reachable by keyboard in one obvious step; the drag-zoom is pointer-only by design, with the four words as its keyboard path.',
    ],
    changed: [
      'Every box is gone: no card borders, no fills behind controls, radius 0. Hairlines only under the header, between legend rows and above the compute row.',
      'Chart picking moved into the title itself — click the word (or press ArrowDown on it) and all nine appear in words, icon in front, check on the current one, hairlines between the mode groups.',
      'The shared surface\'s head, KPI tiles and legend are hidden; the six key figures return as two quiet columns of large HOLONline numbers, the legend as direct labels: series name set in (a readable mix of) its series colour, value and share right-aligned.',
      'Zoom lives on the plot: click-drag draws a selection band and sets the window; double-click resets to Year; a grey microline under the chart says so. Resolution follows the window (quarter ≤ 3 days, hour ≤ 90, day above) with the word always visible and a click-to-override.',
      'The compute act is a text line with an 8×8 yellow square, not a grey banner: "Calculate year — showing last calculated result".',
    ],
    source: 'Round 1 variant E ("Ledger" — the quiet one), Grafana\'s drag-on-the-panel zoom, and direct labelling in the Tufte ledger tradition; the chart, hover and window arithmetic are all model.js.',
    link: { title: 'Grafana — use dashboards: zoom by dragging on a panel', url: 'https://grafana.com/docs/grafana/latest/dashboards/use-dashboards/' },
  };
})();
