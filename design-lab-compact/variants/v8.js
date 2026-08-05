/* ============================================================================
   VARIANT 8 — "Cockpit": the density champion.

   Everything visible, nothing hidden, and the whole column still ends around
   530 px. The honest continuation of round 1's A Terminal — the key figures
   live IN the chart corner again — without the sins: no monospace wall, no
   10 px text, no 20 px targets. Every word is 12 px or more, every control
   24 px or more.

   The price is stated up front: this variant stands ~28 controls open at
   once, over the panel's 18-control line. That is the bet — an expert who
   reads this column daily never opens a menu, never waits for a tooltip.

   Layout, top to bottom:
     1. head strip     mode segment (words) + logo
     2. chart grid     all NINE charts as icon+word chips, two rows,
                       a thin separator between the mode groups
     3. parameter row  carrier segment left, resolution segment right
     4. period row     "Period" — dual-handle slider over the year with four
                       preset notches (Y W S D) — window label in words
     5. THE CHART      chartH 240, head hidden; the six key figures float in
                       the top-right corner behind a "Figures" toggle
     6. legend         one inline row: mark, name, MWh, %
     7. showing line   ⓘ + the full selection sentence
     8. compute band   the grey banner-as-button, as today

   Scope: everything lives under [data-var="v8"]; all CSS is in v8.css behind
   that same selector. Nothing outside these two files is touched.
   ============================================================================ */
(function () {
  'use strict';

  const MONTH_NAMES = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  const MONTH_LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];

  /* day-of-year float -> "21 January", clamped into the year. */
  function dayText(d) {
    d = Math.max(0, Math.min(364, Math.floor(d)));
    let m = 0;
    while (d >= MONTH_LEN[m]) { d -= MONTH_LEN[m]; m++; }
    return (d + 1) + ' ' + MONTH_NAMES[m];
  }

  /* The four preset notches, in visual (day) order along the track.
     Centre of each preset window; Y sits at the far right end and reads as
     "the whole thing" — one press is the whole year. */
  const NOTCHES = [
    { id: 'winter', letter: 'W', word: 'Winter week', day: 23.5 },
    { id: 'day', letter: 'D', word: 'Day', day: 46.5 },
    { id: 'summer', letter: 'S', word: 'Summer week', day: 193.5 },
    { id: 'year', letter: 'Y', word: 'Year', day: 365 },
  ];

  function pct(day) { return ((day / 365) * 100).toFixed(3) + '%'; }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v8'] = {
    mount: function (root, ctx) {
      const LAB = ctx.LAB || window.LAB;

      /* ------------------------------------------------------------ markup */

      function chipHtml(c) {
        return '<button type="button" class="v8__chip" role="radio" data-chart="' + c.id + '"' +
          ' aria-checked="false" tabindex="-1">' + LAB.icon(c.icon, 13) +
          '<span class="v8__chip-w">' + LAB.esc(c.label) + '</span></button>';
      }
      function groupHtml(modeId, extra) {
        return '<span class="v8__chartgroup' + (extra ? ' v8__chartgroup--sep' : '') + '">' +
          LAB.chartsOf(modeId).map(chipHtml).join('') + '</span>';
      }
      function segBtn(role, dataAttr, id, label) {
        return '<button type="button" class="v8__seg-btn" role="' + role + '" ' + dataAttr + '="' + id + '"' +
          (role === 'tab' ? ' aria-selected="false"' : ' aria-checked="false"') +
          ' tabindex="-1">' + LAB.esc(label) + '</button>';
      }

      root.innerHTML =
        '<div class="v8__panel">' +

        '<div class="v8__head">' +
        '<div class="v8__seg" role="tablist" aria-label="Mode">' +
        LAB.MODES.map(function (m) { return segBtn('tab', 'data-mode', m.id, m.label); }).join('') +
        '</div>' +
        '<img class="v8__logo" src="assets/lux-logo.svg" alt="LUX">' +
        '</div>' +

        '<div class="v8__charts" role="radiogroup" aria-label="Chart">' +
        '<div class="v8__chartrow">' + groupHtml('energy', false) + '</div>' +
        '<div class="v8__chartrow">' + groupHtml('money', false) + groupHtml('green', true) + '</div>' +
        '</div>' +

        '<div class="v8__params">' +
        '<div class="v8__seg" role="radiogroup" aria-label="Carrier" data-group="carrier">' +
        LAB.param('carrier').options.map(function (o) { return segBtn('radio', 'data-opt', o.id, o.label); }).join('') +
        '</div>' +
        '<div class="v8__seg" role="radiogroup" aria-label="Resolution" data-group="resolution">' +
        LAB.param('resolution').options.map(function (o) { return segBtn('radio', 'data-opt', o.id, o.label); }).join('') +
        '</div>' +
        '</div>' +

        '<div class="v8__period">' +
        '<span class="v8__period-name">Period</span>' +
        '<div class="v8__track" data-track>' +
        '<span class="v8__rail" aria-hidden="true"></span>' +
        '<span class="v8__band" data-band aria-hidden="true"></span>' +
        '<span class="v8__notches" role="radiogroup" aria-label="Period presets">' +
        NOTCHES.map(function (n) {
          return '<button type="button" class="v8__notch" role="radio" data-preset="' + n.id + '"' +
            ' style="left:' + pct(n.day) + '" aria-checked="false" tabindex="-1"' +
            ' aria-label="' + LAB.esc(n.word) + '">' + n.letter + '</button>';
        }).join('') +
        '</span>' +
        '<button type="button" class="v8__handle v8__handle--a" data-handle="a" role="slider"' +
        ' aria-orientation="horizontal" aria-valuemin="0" aria-valuemax="365" aria-valuenow="0"' +
        ' aria-label="Window start"></button>' +
        '<button type="button" class="v8__handle v8__handle--b" data-handle="b" role="slider"' +
        ' aria-orientation="horizontal" aria-valuemin="0" aria-valuemax="365" aria-valuenow="365"' +
        ' aria-label="Window end"></button>' +
        '</div>' +
        '<span class="v8__period-label" data-winlabel></span>' +
        '</div>' +

        '<div class="v8__chartwrap">' +
        '<div class="v8__res" data-main-chart data-res></div>' +
        '<button type="button" class="v8__figs-toggle" data-figstoggle aria-pressed="true">' +
        '<span class="v8__figs-check" aria-hidden="true">✓</span>Figures</button>' +
        '<div class="v8__figs" data-figs></div>' +
        '</div>' +

        '<div class="v8__legend" data-legend></div>' +

        '<div class="v8__showing">' +
        '<button type="button" class="v8__info" data-info aria-label="About this chart"' +
        ' aria-expanded="false">' + LAB.icon('info', 16) + '</button>' +
        '<span class="v8__showing-text" data-showing></span>' +
        '<div class="v8__pop" data-pop hidden role="note"></div>' +
        '</div>' +

        '<button type="button" class="v8__cta" data-cta aria-live="polite">' +
        'Calculate year — showing last calculated result</button>' +

        '</div>';

      const resEl = root.querySelector('[data-res]');
      const figsEl = root.querySelector('[data-figs]');
      const figsToggle = root.querySelector('[data-figstoggle]');
      const legendEl = root.querySelector('[data-legend]');
      const showingEl = root.querySelector('[data-showing]');
      const winLabelEl = root.querySelector('[data-winlabel]');
      const track = root.querySelector('[data-track]');
      const band = root.querySelector('[data-band]');
      const handleA = root.querySelector('[data-handle="a"]');
      const handleB = root.querySelector('[data-handle="b"]');
      const infoBtn = root.querySelector('[data-info]');
      const popEl = root.querySelector('[data-pop]');
      const ctaBtn = root.querySelector('[data-cta]');

      /* tooltips on everything that shows less than a word */
      const tipped = [];
      function tip(el, word) { if (el) { LAB.tip.attach(el, word); tipped.push(el); } }
      [].forEach.call(root.querySelectorAll('.v8__notch'), function (b) {
        const n = NOTCHES.filter(function (x) { return x.id === b.dataset.preset; })[0];
        tip(b, n ? n.word : b.dataset.preset);
      });
      tip(handleA, 'Window start — drag, or arrow keys');
      tip(handleB, 'Window end — drag, or arrow keys');
      tip(infoBtn, 'About this chart');

      /* ------------------------------------------------------------- paint */

      let figsOn = true;

      function figsHtml(state) {
        return (LAB.KPIS[state.mode] || LAB.KPIS.energy).map(function (k) {
          const v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          const dec = k.scale && v < 100 ? 1 : k.dec;
          return '<span class="v8__fig">' +
            '<span class="v8__fig-l">' + LAB.esc(k.label) + '</span>' +
            '<span class="v8__fig-v">' + LAB.num(v, dec) + ' ' + LAB.esc(k.unit) + '</span>' +
            '<span class="v8__fig-d">' + LAB.esc(k.delta) + '</span></span>';
        }).join('');
      }

      function legendHtml(state) {
        return LAB.metrics(state).rows.map(function (s) {
          return '<span class="v8__leg">' +
            '<span class="res__legend-mark res__legend-mark--' + s.shape + ' res__legend-mark--s' + s.slot + '" aria-hidden="true"></span>' +
            '<span class="v8__leg-n">' + LAB.esc(s.name) + '</span>' +
            '<span class="v8__leg-v">' + LAB.num(s.mwh, 0) + ' MWh</span>' +
            '<span class="v8__leg-s">' + LAB.num(s.share, 0) + ' %</span></span>';
        }).join('');
      }

      function fillPop(state) {
        const c = LAB.chart(state.chart);
        popEl.innerHTML = '<b class="v8__pop-t">' + LAB.esc(c.label) + '</b>' +
          '<p class="v8__pop-b">' + LAB.esc(c.blurb) + '</p>' +
          '<p class="v8__pop-s">Stub — in the app this ⓘ opens the Extra information popover.</p>';
      }

      function rove(btns, onFn) {
        let seen = false;
        btns.forEach(function (b) {
          const on = onFn(b);
          b.classList.toggle('is-on', on);
          if (b.getAttribute('role') === 'tab') b.setAttribute('aria-selected', String(on));
          else b.setAttribute('aria-checked', String(on));
          b.tabIndex = on ? 0 : -1;
          if (on) seen = true;
        });
        if (!seen && btns.length) btns[0].tabIndex = 0;
      }

      function paint(state) {
        rove([].slice.call(root.querySelectorAll('[data-mode]')),
          function (b) { return b.dataset.mode === state.mode; });
        rove([].slice.call(root.querySelectorAll('[data-chart]')),
          function (b) { return b.dataset.chart === state.chart; });
        [].forEach.call(root.querySelectorAll('[data-group]'), function (g) {
          const key = g.dataset.group;
          rove([].slice.call(g.querySelectorAll('[data-opt]')),
            function (b) { return b.dataset.opt === state[key]; });
        });

        const w = LAB.winOf(state);
        band.style.left = pct(w.d0);
        band.style.width = pct(w.d1 - w.d0);
        handleA.style.left = pct(w.d0);
        handleB.style.left = pct(w.d1);
        handleA.setAttribute('aria-valuenow', String(Math.round(w.d0)));
        handleA.setAttribute('aria-valuetext', dayText(w.d0));
        handleB.setAttribute('aria-valuenow', String(Math.round(w.d1)));
        handleB.setAttribute('aria-valuetext', w.d1 >= 365 ? '31 December, end of year' : dayText(w.d1));
        const activePreset = state.win ? null : state.period;
        rove([].slice.call(root.querySelectorAll('[data-preset]')),
          function (b) { return b.dataset.preset === activePreset; });
        winLabelEl.textContent = LAB.windowLabel(w);

        LAB.paintResult(resEl, state);
        figsEl.innerHTML = figsHtml(state);
        figsEl.hidden = !figsOn;
        figsToggle.setAttribute('aria-pressed', String(figsOn));
        figsToggle.classList.toggle('is-on', figsOn);
        legendEl.innerHTML = legendHtml(state);
        showingEl.textContent = LAB.label(state);
        if (!popEl.hidden) fillPop(state);
      }

      /* ------------------------------------------------------------ events */

      let ctaTimer = 0;

      function closePop(refocus) {
        if (popEl.hidden) return;
        popEl.hidden = true;
        infoBtn.setAttribute('aria-expanded', 'false');
        if (refocus) infoBtn.focus();
      }

      function onClick(e) {
        const mode = e.target.closest('[data-mode]');
        if (mode) { ctx.set({ mode: mode.dataset.mode }); return; }
        const chip = e.target.closest('[data-chart]');
        if (chip) { ctx.set({ chart: chip.dataset.chart }); return; }
        const opt = e.target.closest('[data-opt]');
        if (opt) {
          const patch = {};
          patch[opt.closest('[data-group]').dataset.group] = opt.dataset.opt;
          ctx.set(patch);
          return;
        }
        const notch = e.target.closest('[data-preset]');
        if (notch) { ctx.set({ period: notch.dataset.preset }); return; }
        if (e.target.closest('[data-figstoggle]')) {
          figsOn = !figsOn;
          figsEl.hidden = !figsOn;
          figsToggle.setAttribute('aria-pressed', String(figsOn));
          figsToggle.classList.toggle('is-on', figsOn);
          return;
        }
        if (e.target.closest('[data-info]')) {
          if (popEl.hidden) {
            fillPop(ctx.state);
            popEl.hidden = false;
            infoBtn.setAttribute('aria-expanded', 'true');
          } else closePop(false);
          return;
        }
        if (e.target.closest('[data-cta]')) {
          clearTimeout(ctaTimer);
          ctaBtn.textContent = '✓ Calculated — result up to date';
          ctaTimer = setTimeout(function () {
            ctaBtn.textContent = 'Calculate year — showing last calculated result';
          }, 1400);
        }
      }

      /* Arrow keys move AND select inside each roving row, the way the
         baseline's tablist behaves. Home/End jump to the row's ends. */
      function roveKey(e, list) {
        const i = list.indexOf(e.target);
        if (i < 0) return false;
        let n = null;
        if (e.key === 'ArrowRight' || e.key === 'ArrowDown') n = (i + 1) % list.length;
        else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') n = (i - 1 + list.length) % list.length;
        else if (e.key === 'Home') n = 0;
        else if (e.key === 'End') n = list.length - 1;
        if (n === null) return false;
        list[n].focus();
        list[n].click();
        e.preventDefault();
        return true;
      }

      function onKey(e) {
        if (e.key === 'Escape' && !popEl.hidden) { closePop(true); return; }

        const handle = e.target.closest('[data-handle]');
        if (handle) {
          const w = LAB.winOf(ctx.state);
          const isA = handle.dataset.handle === 'a';
          let d = isA ? w.d0 : w.d1;
          let delta = null;
          if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') delta = -1;
          else if (e.key === 'ArrowRight' || e.key === 'ArrowUp') delta = 1;
          else if (e.key === 'PageUp') delta = 7;
          else if (e.key === 'PageDown') delta = -7;
          else if (e.key === 'Home') d = isA ? 0 : w.d0 + 1;
          else if (e.key === 'End') d = isA ? w.d1 - 1 : 365;
          else return;
          if (delta !== null) d = Math.round(d + delta);
          if (isA) ctx.set({ win: { d0: Math.max(0, Math.min(d, w.d1 - 1)), d1: w.d1 } });
          else ctx.set({ win: { d0: w.d0, d1: Math.min(365, Math.max(d, w.d0 + 1)) } });
          e.preventDefault();
          return;
        }

        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight' &&
          e.key !== 'ArrowUp' && e.key !== 'ArrowDown' &&
          e.key !== 'Home' && e.key !== 'End') return;

        if (e.target.closest('[data-mode]')) {
          roveKey(e, [].slice.call(root.querySelectorAll('[data-mode]')));
        } else if (e.target.closest('[data-chart]')) {
          roveKey(e, [].slice.call(root.querySelectorAll('[data-chart]')));
        } else if (e.target.closest('[data-opt]')) {
          const g = e.target.closest('[data-group]');
          roveKey(e, [].slice.call(g.querySelectorAll('[data-opt]')));
        } else if (e.target.closest('[data-preset]')) {
          roveKey(e, [].slice.call(root.querySelectorAll('[data-preset]')));
        }
      }

      /* ---- the slider's pointer wiring: drag a handle, or click the track
         to throw the nearest handle there. Preset notches keep their own
         click (handled above); reconcile snaps a window that lands on a
         preset back onto that preset. ---- */

      let dragging = null;

      function dayAt(clientX) {
        const r = track.getBoundingClientRect();
        if (!r.width) return 0;
        return Math.max(0, Math.min(365, ((clientX - r.left) / r.width) * 365));
      }
      function applyDrag(day) {
        const w = LAB.winOf(ctx.state);
        const d = Math.round(day);
        if (dragging === 'a') ctx.set({ win: { d0: Math.min(d, w.d1 - 1), d1: w.d1 } });
        else ctx.set({ win: { d0: w.d0, d1: Math.max(d, w.d0 + 1) } });
      }
      function onTrackDown(e) {
        if (e.target.closest('[data-preset]')) return;      /* the notch click stands */
        const h = e.target.closest('[data-handle]');
        const w = LAB.winOf(ctx.state);
        if (h) {
          dragging = h.dataset.handle;
          h.focus();
        } else {
          const d = dayAt(e.clientX);
          dragging = Math.abs(d - w.d0) <= Math.abs(d - w.d1) ? 'a' : 'b';
          applyDrag(d);
          (dragging === 'a' ? handleA : handleB).focus();
        }
        try { track.setPointerCapture(e.pointerId); } catch (err) { /* older pointer models */ }
        e.preventDefault();
      }
      function onTrackMove(e) { if (dragging) applyDrag(dayAt(e.clientX)); }
      function onTrackUp() { dragging = null; }

      /* The ⓘ popover closes on any press outside itself. */
      function onDocDown(e) {
        if (popEl.hidden) return;
        if (e.target.closest && (e.target.closest('.v8__pop') || e.target.closest('[data-info]'))) return;
        closePop(false);
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      track.addEventListener('pointerdown', onTrackDown);
      track.addEventListener('pointermove', onTrackMove);
      track.addEventListener('pointerup', onTrackUp);
      track.addEventListener('pointercancel', onTrackUp);
      document.addEventListener('pointerdown', onDocDown);

      const off = ctx.on(paint);
      ctx.set({ chartH: 240 });      /* one notify -> the first paint */

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          track.removeEventListener('pointerdown', onTrackDown);
          track.removeEventListener('pointermove', onTrackMove);
          track.removeEventListener('pointerup', onTrackUp);
          track.removeEventListener('pointercancel', onTrackUp);
          document.removeEventListener('pointerdown', onDocDown);
          clearTimeout(ctaTimer);
          tipped.forEach(function (el) { LAB.tip.detach(el); });
          if (LAB.tip) LAB.tip.hide();
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v8'] = {
    num: '8',
    name: 'Cockpit',
    tagline: 'The density champion: every choice of the column stands open at once, and the whole thing still ends around 530 px.',
    drive: 'Everything is one press away. Click a chart chip, a carrier word or a resolution word; drag the two period handles, click the track, or hit a notch letter (Y W S D) for a preset. The Figures button hides or shows the key-figure overlay in the chart corner.',
    period: 'A dual-handle slider spans the whole model year. Drag either handle or click the track to throw the nearest handle there; on a handle the arrow keys move 1 day, PageUp/Down 7 days, Home/End run to that handle’s far stop. The four notch letters on the track — W, D, S, Y — are the presets, one click or one Enter each, and a dragged window that lands on a preset becomes that preset. The words for the current window always stand right of the track.',
    cost: { clicks: 3, keys: 11 },
    why: [
      'This is A Terminal from round 1, kept honest. What that variant proved is that an expert who reads this column every day is not served by menus: every hidden choice is a hover, a wait, a click that a visible control never costs. What it got wrong was the price it paid for density — monospace everywhere, 10 px labels, targets you had to aim at. Cockpit keeps the bet and drops the sins: everything is 12 px or more, every target 24 px or more, and the fonts are the house fonts.',
      'The density comes from arrangement, not from shrinking. Nine charts become nine icon+word chips in two rows with a thin rule between the mode groups — the six-plus-three leftover rows of the shipped column are gone. Carrier and resolution share one line because they never need more. The four period buttons become four notch letters ON the year slider, so the preset row and the free-window control are the same 28 pixels. And the six key figures move into the chart’s own top-right corner — A Terminal’s one real find — behind a Figures toggle, so the tallest block of the old column now costs zero rows.',
      'The declared price: about 28 controls stand open at rest, over the panel’s 18-control line. That is not an accident, it is the thesis — the same thesis Carbon’s dense data tables run on: density is fine when discipline carries it. Discipline here means one corner radius (sm), one text size for everything secondary (12 px), fill-plus-weight on every active state so no meaning rides on hue alone, and a strict top-to-bottom reading order: what am I looking at, under which conditions, the picture, the numbers, the words, the act.',
      'The chart top lands around 175 px from the column top (the brief asks ≤ 240) and the full column around 530 px (brief ≤ 720, today’s column ≈ 910). The numbers panel can check both.',
    ],
    changed: [
      'The nine charts: from a six-plus-three word list to a two-row icon+word chip grid, grouped per mode with a thin separator. One roving tab stop, arrows walk all nine.',
      'The period: from four radio buttons to a year-long dual-handle slider with the four presets as notch letters (Y W S D) on the track. Free windows are new; the presets stay one press.',
      'The key figures: from six tiles above the chart to a six-line overlay IN the chart’s top-right corner, on a semi-transparent surface, with a Figures toggle. The vs-start deltas ride along.',
      'The legend: from three rows to one inline row — mark, name, MWh, share. It wraps only when all carriers are on.',
      'The chart head is hidden; the active chip is the title, and the ⓘ moved to the Showing line, where the full selection is written out in words.',
      'The compute band is unchanged on purpose: the grey banner-as-button, exactly as shipped.',
    ],
    source: 'Round 1’s A Terminal (the figures-in-the-chart-corner idea and the density bet), the shipped results column for the compute banner, and Carbon’s data-table density options for the discipline that makes density readable.',
    link: { title: 'Carbon Design System — data table style (density with discipline)', url: 'https://carbondesignsystem.com/components/data-table/style/' },
  };
})();
