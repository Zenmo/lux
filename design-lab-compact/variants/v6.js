/* ============================================================================
   VARIANT 6 — "Bubble"

   The column as a speech-bubble answer to the map card: the column, the
   popovers and the key-figure block all carry the 0 12 12 12 corner — square
   where the card is, round everywhere else — and the period is chosen from
   SMALL MULTIPLES: four miniatures of the model year, each with its own
   window band drawn on it, so you SEE what each period is before you click.
   A fifth narrow "…" button opens the free brush and the resolution override.
   Resolution is automatic (it follows the window) and says so in words.

   Everything lives under [data-var="v6"]; all CSS in v6.css behind that same
   prefix. Nothing outside these two files is touched.
   ============================================================================ */
(function () {
  'use strict';

  var ORDER = ['year', 'winter', 'summer', 'day'];
  var SHORT = { year: 'Year', winter: 'Winter', summer: 'Summer', day: 'Day' };
  var CALC_TEXT = 'Calculate year — showing last calculated result';

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_META = window.LAB_META || {};

  window.LAB_VAR['v6'] = {
    mount: function (root, ctx) {
      var LAB = ctx.LAB;
      var esc = LAB.esc;

      var resAuto = true;        // resolution follows the window until overridden
      var openPop = null;        // 'win' | 'more' | 'info' | null
      var lastMode = null;
      var lastMiniCarrier = null;
      var calcTimer = 0;
      var dead = false;
      var dragFrom = null;
      var dragMoved = false;
      var rafOn = false;
      var pendingWin = null;
      var off = null;

      /* ------------------------------------------------------------ helpers */

      function autoResFor(w) {
        var span = w.d1 - w.d0;
        return span > 45 ? 'day' : span > 2.5 ? 'hour' : 'quarter';
      }
      /* Every period/window change goes through here, so the automatic
         resolution can never be forgotten by one path and kept by another. */
      function setWin(patch) {
        if (resAuto) {
          var w = patch.period ? LAB.PRESET_WINDOWS[patch.period]
            : (LAB.clampWin(patch.win) || LAB.PRESET_WINDOWS.year);
          patch.resolution = autoResFor(w);
        }
        ctx.set(patch);
      }

      /* ----------------------------------------------------------- skeleton */

      var resChips = [{ id: 'auto', label: 'Auto' }].concat(LAB.param('resolution').options)
        .map(function (o) {
          return '<button type="button" class="v6-reschip" data-res="' + o.id + '" data-autosel="1"' +
            ' aria-pressed="false" tabindex="-1">' +
            '<span class="v6-chk" aria-hidden="true">' + LAB.icon('check', 12) + '</span>' +
            '<span>' + esc(o.label) + '</span></button>';
        }).join('');

      root.innerHTML =
        '<div class="v6-col">' +
        '<header class="v6-head">' +
        '<span class="v6-logo"><img src="assets/lux-logo.svg" alt="LUX"></span>' +
        '<div class="v6-modes" role="tablist" aria-label="Mode">' +
        LAB.MODES.map(function (m) {
          return '<button type="button" role="tab" class="v6-mode" data-mode="' + m.id + '"' +
            ' data-autosel="1" aria-selected="false" tabindex="-1">' + esc(m.label) + '</button>';
        }).join('') +
        '</div></header>' +

        '<div class="v6-periods" role="group" aria-label="Period">' +
        ORDER.map(function (id) {
          var opt = LAB.option('period', id);
          return '<button type="button" class="v6-mini" data-period="' + id + '" data-autosel="1"' +
            ' aria-pressed="false" tabindex="-1" aria-label="' + esc(opt.label) + '">' +
            '<span class="v6-mini-svg" aria-hidden="true"></span>' +
            '<span class="v6-mini-word">' + SHORT[id] + '</span></button>';
        }).join('') +
        '<button type="button" class="v6-dots" aria-haspopup="dialog" aria-expanded="false"' +
        ' aria-pressed="false" aria-label="Any window and resolution" tabindex="-1">' +
        '<span aria-hidden="true">…</span></button>' +
        '</div>' +

        '<div class="v6-charthead">' +
        '<span class="v6-title-ic" aria-hidden="true"></span>' +
        '<h2 class="v6-title"></h2>' +
        '<button type="button" class="v6-info" aria-haspopup="dialog" aria-expanded="false"' +
        ' aria-label="About this chart">' + LAB.icon('info', 15) + '</button>' +
        '</div>' +

        '<div class="v6-chips" role="group" aria-label="Chart"></div>' +

        '<div class="v6-meta">' +
        '<span class="v6-resword"></span>' +
        '<span class="v6-carrierwrap">' +
        '<label class="v6-metalabel" for="v6-carrier">Carrier</label>' +
        '<select id="v6-carrier" class="v6-select">' +
        LAB.param('carrier').options.map(function (o) {
          return '<option value="' + o.id + '">' + esc(o.label) + '</option>';
        }).join('') +
        '</select></span>' +
        '</div>' +

        '<div class="v6-result" data-main-chart></div>' +

        '<section class="v6-bubble" aria-label="Key figures">' +
        '<p class="v6-sentence"></p>' +
        '<div class="v6-kpis"></div>' +
        '</section>' +

        '<button type="button" class="v6-calc">' +
        '<span class="v6-calc-ic" aria-hidden="true">' + LAB.icon('play', 16) + '</span>' +
        '<span class="v6-calc-word">' + CALC_TEXT + '</span></button>' +

        /* the three popovers: absolutely placed, they never add column height */
        '<div class="v6-pop v6-winpop" hidden role="dialog" aria-label="Any window and resolution">' +
        '<div class="v6-pop-head"><span class="v6-pop-title">Any window</span>' +
        '<button type="button" class="v6-popclose" aria-label="Close">' + LAB.icon('close', 13) + '</button></div>' +
        '<div class="v6-brush" role="slider" tabindex="0" aria-label="Window on the model year"' +
        ' aria-valuemin="0" aria-valuemax="365"></div>' +
        '<p class="v6-winword"></p>' +
        '<div class="v6-resrow" role="group" aria-label="Resolution">' +
        '<span class="v6-metalabel">Resolution</span>' + resChips + '</div>' +
        '<p class="v6-pop-hint">Drag across the year for any window; a tap is one week. Arrow keys move it' +
        ' a day, PgUp/PgDn a week, Home/End to the year’s edges. A window that lands on a preset' +
        ' becomes that preset.</p>' +
        '</div>' +
        '<div class="v6-pop v6-morepop" hidden role="menu" aria-label="All charts"></div>' +
        '<div class="v6-pop v6-infopop" hidden role="dialog" aria-label="About this chart" tabindex="-1"></div>' +
        '</div>';

      /* --------------------------------------------------------------- refs */

      var colEl = root.querySelector('.v6-col');
      var modesEl = root.querySelector('.v6-modes');
      var periodsEl = root.querySelector('.v6-periods');
      var dotsEl = root.querySelector('.v6-dots');
      var headRowEl = root.querySelector('.v6-charthead');
      var titleIcEl = root.querySelector('.v6-title-ic');
      var titleEl = root.querySelector('.v6-title');
      var infoBtnEl = root.querySelector('.v6-info');
      var chipsEl = root.querySelector('.v6-chips');
      var resWordEl = root.querySelector('.v6-resword');
      var selectEl = root.querySelector('.v6-select');
      var resultEl = root.querySelector('.v6-result');
      var sentenceEl = root.querySelector('.v6-sentence');
      var kpisEl = root.querySelector('.v6-kpis');
      var calcEl = root.querySelector('.v6-calc');
      var calcWordEl = root.querySelector('.v6-calc-word');
      var winPopEl = root.querySelector('.v6-winpop');
      var brushEl = root.querySelector('.v6-brush');
      var winWordEl = root.querySelector('.v6-winword');
      var resRowEl = root.querySelector('.v6-resrow');
      var morePopEl = root.querySelector('.v6-morepop');
      var infoPopEl = root.querySelector('.v6-infopop');

      /* icon-only controls: the fast tooltip plus the aria-label, never title */
      LAB.tip.attach(dotsEl, 'Any window');
      LAB.tip.attach(infoBtnEl, 'About this chart');
      LAB.tip.attach(root.querySelector('.v6-popclose'), 'Close');
      [].forEach.call(periodsEl.querySelectorAll('.v6-mini'), function (b) {
        LAB.tip.attach(b, LAB.option('period', b.dataset.period).label);
      });

      /* ------------------------------------------------------------ drawing */

      function drawMinis(state) {
        [].forEach.call(periodsEl.querySelectorAll('.v6-mini'), function (b) {
          /* Chart pinned to profiles: the minis are pictures of the YEAR, and a
             duration-curve state would sort their lines into nonsense. */
          var ms = { mode: state.mode, chart: 'profiles', carrier: state.carrier, resolution: 'hour', period: b.dataset.period };
          b.querySelector('.v6-mini-svg').innerHTML = LAB.navSvg(ms, { h: 24, ticks: false });
        });
      }

      function buildChips(mode) {
        chipsEl.innerHTML = LAB.chartsOf(mode).map(function (c) {
          return '<button type="button" class="v6-chip" data-chart="' + c.id + '" data-autosel="1"' +
            ' aria-pressed="false" tabindex="-1">' +
            '<span class="v6-chip-ic" aria-hidden="true">' + LAB.icon(c.icon, 15) + '</span>' +
            '<span class="v6-chip-word">' + esc(c.label) + '</span></button>';
        }).join('') +
          '<button type="button" class="v6-morebtn" aria-haspopup="menu" aria-expanded="false" tabindex="-1">' +
          '<span>More</span>' + LAB.icon('chevron', 13) + '</button>';
      }

      function buildMore(state) {
        morePopEl.innerHTML = LAB.CHARTS.filter(function (c) { return c.mode !== state.mode; })
          .map(function (c) {
            return '<button type="button" role="menuitem" class="v6-mitem" data-chart="' + c.id + '" tabindex="-1">' +
              '<span class="v6-mitem-ic" aria-hidden="true">' + LAB.icon(c.icon, 15) + '</span>' +
              '<span class="v6-mitem-word">' + esc(c.label) + '</span>' +
              '<span class="v6-mitem-mode">' + esc(LAB.mode(c.mode).label) + '</span></button>';
          }).join('');
      }

      function paintWinPop(state) {
        var w = LAB.winOf(state);
        brushEl.innerHTML = LAB.navSvg(Object.assign({}, state, { chart: 'profiles' }), { h: 40 });
        brushEl.setAttribute('aria-valuenow', String(Math.round(w.d0)));
        brushEl.setAttribute('aria-valuetext', LAB.windowLabel(w));
        winWordEl.textContent = 'Window: ' + LAB.windowLabel(w) + '.';
        [].forEach.call(resRowEl.querySelectorAll('.v6-reschip'), function (b) {
          var on = b.dataset.res === 'auto' ? resAuto : (!resAuto && state.resolution === b.dataset.res);
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          b.tabIndex = on ? 0 : -1;
        });
      }

      function paint(state) {
        var chart = LAB.chart(state.chart);

        [].forEach.call(modesEl.querySelectorAll('.v6-mode'), function (b) {
          var on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        var freeWin = !!state.win;
        [].forEach.call(periodsEl.querySelectorAll('.v6-mini'), function (b) {
          var on = !freeWin && b.dataset.period === state.period;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        dotsEl.classList.toggle('is-on', freeWin);
        dotsEl.setAttribute('aria-pressed', String(freeWin));
        dotsEl.tabIndex = freeWin ? 0 : -1;
        if (lastMiniCarrier !== state.carrier) { drawMinis(state); lastMiniCarrier = state.carrier; }

        titleIcEl.innerHTML = LAB.icon(chart.icon, 18);
        titleEl.textContent = chart.label;

        if (lastMode !== state.mode) { buildChips(state.mode); lastMode = state.mode; }
        [].forEach.call(chipsEl.querySelectorAll('.v6-chip'), function (b) {
          var on = b.dataset.chart === state.chart;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-pressed', String(on));
          b.tabIndex = on ? 0 : -1;
        });

        resWordEl.textContent = LAB.option('resolution', state.resolution).label +
          (resAuto ? ' · auto' : ' · manual');
        selectEl.value = state.carrier;

        LAB.paintResult(resultEl, state);

        sentenceEl.textContent = LAB.label(state);
        kpisEl.innerHTML = (LAB.KPIS[state.mode] || []).map(function (k) {
          var v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          var dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v6-kpi">' +
            '<span class="v6-kpi-label">' + esc(k.label) + '</span>' +
            '<span class="v6-kpi-delta">' + esc(k.delta) + '</span>' +
            '<span class="v6-kpi-val">' + LAB.num(v, dec) +
            '<span class="v6-kpi-unit"> ' + esc(k.unit) + '</span></span></div>';
        }).join('');

        if (openPop === 'win') paintWinPop(state);
        if (openPop === 'info') {
          infoPopEl.innerHTML = infoHtml(chart);
        }
      }

      function infoHtml(chart) {
        return '<p class="v6-info-lede"><b>' + esc(chart.label) + '.</b> ' + esc(chart.blurb) + '</p>' +
          '<p class="v6-info-stub">In the app this popover explains the chart, its assumptions and its units. (Stub.)</p>';
      }

      /* ----------------------------------------------------------- popovers */

      function closePops(back) {
        if (openPop === null) return;
        var was = openPop;
        openPop = null;
        winPopEl.hidden = true;
        morePopEl.hidden = true;
        infoPopEl.hidden = true;
        dotsEl.setAttribute('aria-expanded', 'false');
        infoBtnEl.setAttribute('aria-expanded', 'false');
        var mb = chipsEl.querySelector('.v6-morebtn');
        if (mb) mb.setAttribute('aria-expanded', 'false');
        if (back) {
          if (was === 'win') dotsEl.focus();
          else if (was === 'more') { if (mb) mb.focus(); }
          else infoBtnEl.focus();
        }
      }
      function openWin() {
        closePops(false);
        openPop = 'win';
        winPopEl.hidden = false;
        winPopEl.style.top = (periodsEl.offsetTop + periodsEl.offsetHeight + 4) + 'px';
        dotsEl.setAttribute('aria-expanded', 'true');
        paintWinPop(ctx.state);
        brushEl.focus();
      }
      function openMore() {
        closePops(false);
        openPop = 'more';
        buildMore(ctx.state);
        morePopEl.hidden = false;
        morePopEl.style.top = (chipsEl.offsetTop + chipsEl.offsetHeight + 4) + 'px';
        var mb = chipsEl.querySelector('.v6-morebtn');
        if (mb) mb.setAttribute('aria-expanded', 'true');
        var first = morePopEl.querySelector('.v6-mitem');
        if (first) { first.tabIndex = 0; first.focus(); }
      }
      function openInfo() {
        closePops(false);
        openPop = 'info';
        infoPopEl.innerHTML = infoHtml(LAB.chart(ctx.state.chart));
        infoPopEl.hidden = false;
        infoPopEl.style.top = (headRowEl.offsetTop + headRowEl.offsetHeight + 4) + 'px';
        infoBtnEl.setAttribute('aria-expanded', 'true');
        infoPopEl.focus();
      }

      /* -------------------------------------------------------------- brush */

      function queueWin(w) {
        pendingWin = w;
        if (rafOn) return;
        rafOn = true;
        requestAnimationFrame(function () {
          rafOn = false;
          if (dead || !pendingWin) return;
          var p = pendingWin;
          pendingWin = null;
          setWin({ win: p });
        });
      }
      function brushDown(e) {
        var svg = brushEl.querySelector('svg');
        if (!svg) return;
        try { brushEl.setPointerCapture(e.pointerId); } catch (err) { /* older engines */ }
        dragFrom = LAB.navDayAt(svg, e.clientX);
        dragMoved = false;
        e.preventDefault();
      }
      function brushMove(e) {
        if (dragFrom === null) return;
        var svg = brushEl.querySelector('svg');
        if (!svg) return;
        var day = LAB.navDayAt(svg, e.clientX);
        if (Math.abs(day - dragFrom) >= 0.75) dragMoved = true;
        if (!dragMoved) return;
        queueWin({ d0: Math.min(dragFrom, day), d1: Math.max(dragFrom, day) });
      }
      function brushUp(e) {
        if (dragFrom === null) return;
        var svg = brushEl.querySelector('svg');
        var day = svg ? LAB.navDayAt(svg, e.clientX) : dragFrom;
        if (dragMoved) setWin({ win: { d0: Math.min(dragFrom, day), d1: Math.max(dragFrom, day) } });
        else setWin({ win: { d0: day - 3.5, d1: day + 3.5 } });   /* a tap: one week centred here */
        dragFrom = null;
        dragMoved = false;
      }
      function brushCancel() { dragFrom = null; dragMoved = false; }
      function brushKey(e) {
        var w = LAB.winOf(ctx.state);
        var span = w.d1 - w.d0;
        var d = null;
        if (e.key === 'ArrowLeft') d = -1;
        else if (e.key === 'ArrowRight') d = 1;
        else if (e.key === 'PageUp') d = -7;
        else if (e.key === 'PageDown') d = 7;
        else if (e.key === 'Home') { setWin({ win: { d0: 0, d1: span } }); e.preventDefault(); return; }
        else if (e.key === 'End') { setWin({ win: { d0: 365 - span, d1: 365 } }); e.preventDefault(); return; }
        if (d === null) return;
        var d0 = Math.max(0, Math.min(365 - span, w.d0 + d));
        setWin({ win: { d0: d0, d1: d0 + span } });
        e.preventDefault();
      }

      /* ---------------------------------------------------------- listening */

      function onClick(e) {
        var b;
        if ((b = e.target.closest('.v6-mode'))) { ctx.set({ mode: b.dataset.mode }); return; }
        if ((b = e.target.closest('.v6-mini'))) { setWin({ period: b.dataset.period }); return; }
        if ((b = e.target.closest('.v6-dots'))) { if (openPop === 'win') closePops(true); else openWin(); return; }
        if ((b = e.target.closest('.v6-chip'))) { ctx.set({ chart: b.dataset.chart }); return; }
        if ((b = e.target.closest('.v6-morebtn'))) { if (openPop === 'more') closePops(true); else openMore(); return; }
        if ((b = e.target.closest('.v6-mitem'))) {
          var id = b.dataset.chart;
          closePops(false);
          ctx.set({ chart: id });
          var chipOn = chipsEl.querySelector('.v6-chip.is-on');
          if (chipOn) chipOn.focus();
          return;
        }
        if ((b = e.target.closest('.v6-info'))) { if (openPop === 'info') closePops(true); else openInfo(); return; }
        if ((b = e.target.closest('.v6-popclose'))) { closePops(true); return; }
        if ((b = e.target.closest('.v6-reschip'))) {
          if (b.dataset.res === 'auto') {
            resAuto = true;
            ctx.set({ resolution: autoResFor(LAB.winOf(ctx.state)) });
          } else {
            resAuto = false;
            ctx.set({ resolution: b.dataset.res });
          }
          return;
        }
        if ((b = e.target.closest('.v6-calc'))) { runCalc(); return; }
      }

      function runCalc() {
        calcEl.classList.add('is-done');
        calcWordEl.textContent = 'Calculated ✓ — the year is up to date';
        clearTimeout(calcTimer);
        calcTimer = setTimeout(function () {
          if (dead) return;
          calcEl.classList.remove('is-done');
          calcWordEl.textContent = CALC_TEXT;
        }, 1500);
      }

      /* Roving tabindex + arrows in a row. Selection follows focus, except on
         the two buttons that only OPEN something ("…" and "More"). */
      function roveRow(container) {
        container.addEventListener('keydown', function (e) {
          if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
          var btns = [].slice.call(container.querySelectorAll('button'));
          var i = btns.indexOf(document.activeElement);
          if (i < 0) return;
          e.preventDefault();
          var next = btns[(i + (e.key === 'ArrowRight' ? 1 : btns.length - 1)) % btns.length];
          next.focus();
          if (next.dataset.autosel === '1') next.click();
        });
      }
      roveRow(modesEl);
      roveRow(periodsEl);
      roveRow(chipsEl);
      roveRow(resRowEl);

      function moreKey(e) {
        if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp' && e.key !== 'Home' && e.key !== 'End') return;
        var items = [].slice.call(morePopEl.querySelectorAll('.v6-mitem'));
        if (!items.length) return;
        var i = items.indexOf(document.activeElement);
        var n = e.key === 'ArrowDown' ? (i + 1) % items.length
          : e.key === 'ArrowUp' ? (i - 1 + items.length) % items.length
            : e.key === 'Home' ? 0 : items.length - 1;
        items[n].focus();
        e.preventDefault();
      }

      function onRootKey(e) {
        if (e.key === 'Escape' && openPop !== null) {
          closePops(true);
          e.stopPropagation();
        }
      }
      function onDocDown(e) {
        if (openPop === null) return;
        if (root.contains(e.target)) {
          if (e.target.closest('.v6-pop') || e.target.closest('.v6-dots, .v6-morebtn, .v6-info')) return;
        }
        closePops(false);
      }
      function onSelect() { ctx.set({ carrier: selectEl.value }); }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onRootKey);
      document.addEventListener('pointerdown', onDocDown, true);
      selectEl.addEventListener('change', onSelect);
      brushEl.addEventListener('pointerdown', brushDown);
      brushEl.addEventListener('pointermove', brushMove);
      brushEl.addEventListener('pointerup', brushUp);
      brushEl.addEventListener('pointercancel', brushCancel);
      brushEl.addEventListener('keydown', brushKey);
      morePopEl.addEventListener('keydown', moreKey);

      /* -------------------------------------------------------------- start */

      off = ctx.on(paint);
      var st0 = ctx.state;
      var patch0 = { chartH: 250 };
      if (st0.win) patch0.win = st0.win; else patch0.period = st0.period;
      if (resAuto) {
        patch0.resolution = autoResFor(st0.win
          ? (LAB.clampWin(st0.win) || LAB.PRESET_WINDOWS.year)
          : (LAB.PRESET_WINDOWS[st0.period] || LAB.PRESET_WINDOWS.year));
      }
      ctx.set(patch0);           /* notifies -> paint() runs once, fully */

      return {
        destroy: function () {
          dead = true;
          clearTimeout(calcTimer);
          if (off) off();
          document.removeEventListener('pointerdown', onDocDown, true);
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onRootKey);
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META['v6'] = {
    num: '6',
    name: 'Bubble',
    tagline: 'The column as a speech-bubble answer to the map, with the four periods shown as small multiples you can see before you choose.',
    drive: 'Click a mode word, then a chart chip. The four little year-pictures ARE the periods — each shows its own window on the model year; click one. Carrier sits in the list next to the chart. The … button opens any other window and the resolution override; the teal band at the foot is the calculate act.',
    period: 'Four small multiples: every preset button is a miniature of the whole model year with that preset’s window drawn on it as a teal band, so you see what each period IS before you click it. The … button opens the same year as a 48 px brush: drag any window (a tap is one week), arrows move it a day, PgUp/PgDn a week, Home/End to the year’s edges — and a window that lands on a preset becomes that preset. Resolution follows the window automatically (year → day, week → hour, day → quarter hour), says so in words next to the carrier, and can be overridden in the same popover.',
    cost: { clicks: 4, keys: 9 },
    why: [
      'The period buttons in every earlier round were four words you had to already understand. Tufte’s argument for small multiples is that the eye compares pictures faster than it decodes labels — so here each period IS a picture: the same little year four times, differing only in where the window band sits. Choosing a period becomes pointing at the window you want, and the free brush in the … popover is the same picture one size larger.',
      'The column is drawn as a speech bubble answering the map: the column, the popovers and the key-figure block all share the 0 12 12 12 corner — square only at the top-left, the side the map card sits on. The tinted key-figure block reads as the bubble’s "spoken" summary: first the whole selection in one sentence, then the six figures it implies.',
      'There is deliberately no yellow anywhere in this variant. The calculate band — the one action that changes the world — is solid teal with a white word, and it still reads as the single loudest thing on the column because everything else is outline, tint or text. If that holds up next to the yellow-button variants, it shows the scarce colour can be saved for the map.',
      'Resolution is an automatism with words: it follows the window (Grafana’s rule), the meta line says "Hour · auto" so the automatism is never silent, and the manual override sits one click away in the … popover. The cost counts are a real walkthrough: clicks Storage chip, Winter miniature, then two on the carrier list; keys Tab Tab → (winter) Tab Tab → → (storage) Tab ↓ (heat) = 9, with selection following focus in every row.',
    ],
    changed: [
      'The four period words became four miniatures of the model year with their window drawn on — small multiples instead of labels — plus a … button for every other window.',
      'The whole column speaks bubble: 0 12px 12px 12px on the column, both popovers and the key-figure block; the sharp corner faces the map card.',
      'Resolution became automatic-with-words (follows the window, override in the … popover), and carrier became a one-control list next to the resolution words, which keeps the column at 17 open controls.',
      'The chart moved up to ~185 px from the column top (baseline ~420) by hiding the stock header and KPI tiles and re-speaking them as the title row and the six bubble rows below the chart.',
      'The grey calculate banner became a teal band with a white word — the only filled surface on the column — and clicking it confirms "Calculated ✓" for a moment.',
    ],
    source: 'Edward Tufte on small multiples and sparklines ("intense, simple, word-sized graphics"); Grafana’s auto interval rule for the resolution automatism; the app’s own ResultsPanel for the words.',
    link: { title: 'Edward Tufte — Sparkline theory and practice', url: 'https://www.edwardtufte.com/notebook/sparkline-theory-and-practice-edward-tufte/' },
  };
})();
