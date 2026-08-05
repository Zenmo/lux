/* ============================================================================
   VARIANT 1 — "Hybrid": the external counter-reading's own proposal (part 3,
   4 August 2026), built faithfully rather than improved.

   What it transcribes, state for state:
     - a six-cell value bar over the full width: icon above the CURRENT value
       as a word (Energy | Profiles | Year | Electricity | Hour | Choose);
       the open cell gets a teal icon, teal word and a teal underline across
       the cell; Choose additionally gets a light teal fill while open
     - clicking one of the five left cells opens a scoped panel IN THE FLOW
       (everything below slides down): only that dimension's alternatives —
       icon gallery for mode/view/carrier, a compact text list for the period,
       an ordered segmented control with stepper arrows for the resolution
     - one interaction contract: hover/focus previews (the sentence says
       "Previewing:"), click/Enter commits, Escape restores the committed state
     - the Showing sentence with five teal dotted-underlined tokens, each
       opening the same scoped panel
     - Choose = universal search (also Ctrl/Cmd+K) over views, key figures and
       chart series; the chart and the sentence stay committed while typing
     - a teal calculate band ("Calculate year" — nothing computes by itself)
     - the result card via LAB.paintResult, with the KPI tiles replaced by six
       thin KEY FIGURES rows under the legend, exactly as their drawing has it

   Scope: everything lives under [data-var="v1"]; all CSS in v1.css behind the
   same selector. Nothing outside these two files is touched.
   ============================================================================ */
(function () {
  'use strict';

  var LAB = window.LAB;

  var SEL_KEYS = ['mode', 'chart', 'period', 'carrier', 'resolution'];
  var DIM_ORDER = ['mode', 'chart', 'period', 'carrier', 'resolution'];
  var DIM = {
    mode: { word: 'Mode', panel: 'Choose mode', kind: 'icons' },
    chart: { word: 'View', panel: 'Choose view', kind: 'icons' },
    period: { word: 'Period', panel: 'Choose period', kind: 'list' },
    carrier: { word: 'Carrier', panel: 'Choose carrier', kind: 'icons' },
    resolution: { word: 'Resolution', panel: 'Choose resolution', kind: 'seg' },
  };

  /* The cell is 73 px wide; these are the values whose full word will not fit
     at the 12 px floor. The full word stays in the sentence, the tooltip and
     the aria-label — the cell shows the shortest honest form of the VALUE. */
  var SHORT = {
    'Summer week': 'Summer', 'Winter week': 'Winter', 'Quarter hour': 'Quarter',
    'All carriers': 'All', 'Duration curve': 'Duration', 'Simultaneity': 'Simult.',
    'Sustainability': 'Sustain.',
  };

  var PERIOD_TOKEN = { year: 'a full year', summer: 'one summer week', winter: 'one winter week', day: 'a single day' };
  var CARRIER_TOKEN = { elec: 'electricity', heat: 'heat', all: 'all carriers' };
  var RES_TOKEN = { quarter: 'quarter-hour steps', hour: 'hourly steps', day: 'daily steps' };

  var CALC_NOTE = {
    rest: 'Showing last calculated result',
    stale: 'Inputs changed — last calculated result',
    flash: 'Calculated ✓',
  };

  function optionsOf(dim) {
    if (dim === 'mode') return LAB.MODES;
    if (dim === 'chart') return LAB.CHARTS;
    return LAB.param(dim).options;
  }
  function optOf(dim, id) {
    var list = optionsOf(dim);
    for (var i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return list[0];
  }
  function sameSel(a, b) {
    for (var i = 0; i < SEL_KEYS.length; i++) if (a[SEL_KEYS[i]] !== b[SEL_KEYS[i]]) return false;
    return true;
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v1'] = {
    mount: function (root, ctx) {
      var esc = LAB.esc;

      /* Presentation field, set before anything subscribes: the counter-
         proposal gives the chart the tall half of the card (about 45 of 100
         panel-width units — 200 on a 400 viewBox is that ratio). */
      ctx.set({ chartH: 200 });

      var committed = ctx.state;   // the last COMMITTED selection (a copy)
      var openDim = null;          // 'mode'|'chart'|'period'|'carrier'|'resolution'|'search'|null
      var trigger = null;          // {kind:'cell'|'token', dim} — where focus returns
      var infoOpen = false;
      var calcNote = 'rest';       // 'rest' | 'stale' | 'flash'
      var calcTimer = 0;
      var searchQ = '';
      var searchHi = 0;
      var searchItems = [];

      /* ------------------------------------------------------------ shell -- */

      var cellsHtml = DIM_ORDER.map(function (d) {
        return '<button type="button" class="v1-cell" data-dim="' + d + '"' +
          ' aria-haspopup="true" aria-expanded="false" tabindex="-1">' +
          '<span class="v1-cell__ic"></span><span class="v1-cell__word"></span></button>';
      }).join('') +
        '<button type="button" class="v1-cell v1-cell--search" data-dim="search"' +
        ' aria-haspopup="true" aria-expanded="false" tabindex="-1"' +
        ' aria-label="Choose — search everything (Ctrl+K)">' +
        '<span class="v1-cell__ic">' + LAB.icon('search', 20) + '</span>' +
        '<span class="v1-cell__word">Choose</span></button>';

      root.innerHTML =
        '<div class="v1-top">' +
        '<div class="v1-brand"><span class="v1-logo"><img src="assets/lux-logo.svg" alt="LUX"></span></div>' +
        '<div class="v1-bar" role="toolbar" aria-label="Current selection — one cell per dimension">' + cellsHtml + '</div>' +
        '<div class="v1-panelbox" hidden></div>' +
        '<p class="v1-sent"></p>' +
        '</div>' +
        '<button type="button" class="v1-calc">' +
        '<span class="v1-calc__ic" aria-hidden="true">' + LAB.icon('play', 18) + '</span>' +
        '<span class="v1-calc__label">Calculate year</span>' +
        '<span class="v1-calc__note" aria-live="polite"></span></button>' +
        '<div class="v1-result"></div>';

      var barEl = root.querySelector('.v1-bar');
      var panelHost = root.querySelector('.v1-panelbox');
      var sentEl = root.querySelector('.v1-sent');
      var calcNoteEl = root.querySelector('.v1-calc__note');
      var resEl = root.querySelector('.v1-result');

      /* ------------------------------------------------------------ chrome -- */

      function setRoving(cell) {
        [].forEach.call(barEl.querySelectorAll('.v1-cell'), function (c) {
          c.tabIndex = c === cell ? 0 : -1;
        });
      }

      function syncBar(state) {
        DIM_ORDER.forEach(function (d) {
          var cell = barEl.querySelector('.v1-cell[data-dim="' + d + '"]');
          var o = optOf(d, state[d]);
          cell.querySelector('.v1-cell__ic').innerHTML = LAB.icon(o.icon, 20);
          cell.querySelector('.v1-cell__word').textContent = SHORT[o.label] || o.label;
          cell.setAttribute('aria-label', DIM[d].word + ': ' + o.label + ' — change');
          cell.setAttribute('aria-expanded', String(openDim === d));
          cell.classList.toggle('is-open', openDim === d);
          LAB.tip.attach(cell, DIM[d].word + ' — ' + o.label);
        });
        var sc = barEl.querySelector('.v1-cell[data-dim="search"]');
        sc.setAttribute('aria-expanded', String(openDim === 'search'));
        sc.classList.toggle('is-open', openDim === 'search');
      }

      function tokenBtn(dim, text) {
        return '<button type="button" class="v1-tok" data-token="' + dim + '" aria-haspopup="true"' +
          ' aria-label="Change ' + DIM[dim].word.toLowerCase() + ' — now ' + esc(text) + '">' +
          esc(text) + '</button>';
      }

      function syncSentence(state, previewing) {
        var periodText = state.win
          ? LAB.windowLabel(state.win).replace(/^over /, '')
          : PERIOD_TOKEN[state.period];
        sentEl.setAttribute('data-preview', previewing ? 'yes' : 'no');
        sentEl.innerHTML =
          '<b class="v1-sent__lead">' + (previewing ? 'Previewing:' : 'Showing:') + '</b> ' +
          tokenBtn('mode', LAB.mode(state.mode).label) +
          ' <span class="v1-sent__sep">—</span> ' +
          tokenBtn('chart', LAB.chart(state.chart).label) + ', over ' +
          tokenBtn('period', periodText) + ', for ' +
          tokenBtn('carrier', CARRIER_TOKEN[state.carrier]) + ', in ' +
          tokenBtn('resolution', RES_TOKEN[state.resolution]) + '.';
      }

      function syncCalc() {
        calcNoteEl.textContent = CALC_NOTE[calcNote];
        calcNoteEl.setAttribute('data-state', calcNote);
      }

      function sync() {
        var state = ctx.state;
        syncBar(state);
        syncSentence(state, !sameSel(state, committed));
        syncCalc();
      }

      /* ------------------------------------------------------ result card -- */

      function kfHtml(state) {
        var rows = (LAB.KPIS[state.mode] || LAB.KPIS.energy).map(function (k) {
          var v = k.scale ? k.base * LAB.factorOf(state) : k.base;
          var dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v1-kf__row">' +
            '<span class="v1-kf__label">' + esc(k.label) + '</span>' +
            '<span class="v1-kf__val">' + LAB.num(v, dec) +
            '<span class="v1-kf__unit">' + esc(k.unit) + '</span></span>' +
            '<span class="v1-kf__delta">' + esc(k.delta) + '</span></div>';
        }).join('');
        return '<div class="v1-kf"><h3 class="v1-kf__h">Key figures</h3>' + rows + '</div>';
      }

      function repaintResult(state) {
        LAB.paintResult(resEl, state);
        var chartBox = resEl.querySelector('.res__chart');
        if (chartBox) chartBox.setAttribute('data-main-chart', '');
        var head = resEl.querySelector('.res__head');
        var panel = resEl.querySelector('.res__panel');
        if (head) {
          var b = document.createElement('button');
          b.type = 'button';
          b.className = 'v1-info';
          b.setAttribute('aria-label', 'About this chart');
          b.setAttribute('aria-expanded', String(infoOpen));
          b.innerHTML = LAB.icon('info', 15);
          head.appendChild(b);
          LAB.tip.attach(b, 'About this chart');
          if (infoOpen) {
            var c = LAB.chart(state.chart);
            var pop = document.createElement('div');
            pop.className = 'v1-infopop';
            pop.innerHTML = '<b>' + esc(c.label) + '.</b> ' + esc(c.blurb) +
              ' <i>Stub — the full explanation ships with the app.</i>';
            head.insertAdjacentElement('afterend', pop);
          }
        }
        if (panel) panel.insertAdjacentHTML('beforeend', kfHtml(state));
      }

      /* ------------------------------------------------ commit and preview -- */

      function restoreCommitted() {
        if (sameSel(ctx.state, committed)) return;
        /* chart carries mode with it through reconcile; period clears any win. */
        ctx.set({
          chart: committed.chart, period: committed.period,
          carrier: committed.carrier, resolution: committed.resolution,
        });
      }

      function preview(dim, optId) {
        if (ctx.state[dim] === optId) return;
        var patch = {};
        patch[dim] = optId;
        ctx.set(patch);
      }

      function commitCurrent() {
        if (!sameSel(ctx.state, committed)) {
          clearTimeout(calcTimer);
          calcNote = 'stale';
        }
        committed = ctx.state;
        closePanel(true);
      }

      function commitOption(dim, optId) {
        if (ctx.state[dim] !== optId) {
          var patch = {};
          patch[dim] = optId;
          ctx.set(patch);
        }
        commitCurrent();
      }

      /* ------------------------------------------------------- the panels -- */

      function buildPanel(dim) {
        var info = DIM[dim];
        var opts = optionsOf(dim);
        var html = '<div class="v1-pane" data-kind="' + info.kind + '">' +
          '<h3 class="v1-pane__h">' + esc(info.panel) + '</h3>';
        if (info.kind === 'icons') {
          html += '<div class="v1-opts" role="listbox" aria-label="' + esc(info.panel) + '">' +
            opts.map(function (o) {
              var on = committed[dim] === o.id;
              return '<button type="button" class="v1-opt" role="option" data-opt="' + o.id + '"' +
                ' aria-selected="' + on + '" tabindex="-1">' +
                '<span class="v1-opt__ic">' + LAB.icon(o.icon, 20) + '</span>' +
                '<span class="v1-opt__w">' + esc(o.label) +
                (on ? '<span class="v1-opt__check">' + LAB.icon('check', 12) + '</span>' : '') +
                '</span></button>';
            }).join('') + '</div>';
        } else if (info.kind === 'list') {
          html += '<div class="v1-rows" role="listbox" aria-label="' + esc(info.panel) + '">' +
            opts.map(function (o) {
              var on = committed[dim] === o.id;
              return '<button type="button" class="v1-row" role="option" data-opt="' + o.id + '"' +
                ' aria-selected="' + on + '" tabindex="-1">' +
                '<span class="v1-row__w">' + esc(o.label) + '</span>' +
                (on ? '<span class="v1-opt__check">' + LAB.icon('check', 12) + '</span>' : '') +
                '</button>';
            }).join('') + '</div>';
        } else {
          html += '<div class="v1-seg">' +
            '<button type="button" class="v1-step v1-step--l" data-step="-1"' +
            ' aria-label="One step finer" tabindex="-1">' + LAB.icon('chevron', 16) + '</button>' +
            '<div class="v1-segrow" role="listbox" aria-label="' + esc(info.panel) + '">' +
            opts.map(function (o) {
              var on = committed[dim] === o.id;
              return '<button type="button" class="v1-segbtn" role="option" data-opt="' + o.id + '"' +
                ' aria-selected="' + on + '" tabindex="-1">' +
                LAB.icon(o.icon, 15) + '<span>' + esc(o.label) + '</span>' +
                (on ? '<span class="v1-opt__check">' + LAB.icon('check', 12) + '</span>' : '') +
                '</button>';
            }).join('') + '</div>' +
            '<button type="button" class="v1-step v1-step--r" data-step="1"' +
            ' aria-label="One step coarser" tabindex="-1">' + LAB.icon('chevron', 16) + '</button>' +
            '</div>';
        }
        var arrows = info.kind === 'list' ? '↑↓' : '←→';
        html += '<p class="v1-pane__hint"><kbd>' + arrows + '</kbd> preview <kbd>⏎</kbd> apply <kbd>esc</kbd> cancel</p></div>';
        panelHost.innerHTML = html;
        if (info.kind === 'seg') {
          LAB.tip.attach(panelHost.querySelector('.v1-step--l'), 'Finer');
          LAB.tip.attach(panelHost.querySelector('.v1-step--r'), 'Coarser');
        }
      }

      /* ------------------------------------------------------- the search -- */

      function buildSearchItems(q) {
        var state = ctx.state;
        var items = [];
        LAB.CHARTS.forEach(function (c) {
          items.push({ label: c.label, type: 'View', icon: c.icon, on: state.chart === c.id, act: { chart: c.id } });
        });
        LAB.MODES.forEach(function (m) {
          (LAB.KPIS[m.id] || []).forEach(function (k) {
            items.push({ label: k.label, type: 'Key figure', icon: m.icon, on: state.mode === m.id, act: { mode: m.id } });
          });
        });
        LAB.metrics(state).rows.forEach(function (r) {
          items.push({ label: r.name, type: 'Chart series', mark: { shape: r.shape, slot: r.slot }, on: true, act: null });
        });
        var needle = q.trim().toLowerCase();
        if (!needle) return items;
        return items.filter(function (it) { return it.label.toLowerCase().indexOf(needle) >= 0; });
      }

      function renderSearchRows() {
        var list = panelHost.querySelector('.v1-slist');
        if (!list) return;
        searchItems = buildSearchItems(searchQ);
        if (searchHi >= searchItems.length) searchHi = Math.max(0, searchItems.length - 1);
        if (!searchItems.length) {
          list.innerHTML = '<p class="v1-snone">No matches.</p>';
        } else {
          list.innerHTML = searchItems.map(function (it, i) {
            var ic = it.icon
              ? LAB.icon(it.icon, 16)
              : '<span class="res__legend-mark res__legend-mark--' + it.mark.shape +
                ' res__legend-mark--s' + it.mark.slot + '" aria-hidden="true"></span>';
            return '<div class="v1-srow" role="option" id="v1-sr-' + i + '" data-i="' + i + '"' +
              ' data-hi="' + (i === searchHi ? 'yes' : 'no') + '"' +
              ' data-committed="' + (it.on ? 'yes' : 'no') + '"' +
              ' aria-selected="' + (i === searchHi) + '">' +
              '<span class="v1-srow__ic">' + ic + '</span>' +
              '<span class="v1-srow__name">' + esc(it.label) + '</span>' +
              '<span class="v1-srow__type">' + it.type + '</span>' +
              '<span class="v1-srow__check">' + (it.on ? LAB.icon('check', 13) : '') + '</span>' +
              '</div>';
          }).join('');
        }
        var inp = panelHost.querySelector('.v1-input');
        if (inp) inp.setAttribute('aria-activedescendant', searchItems.length ? 'v1-sr-' + searchHi : '');
      }

      function moveSearchHi(d) {
        if (!searchItems.length) return;
        searchHi = (searchHi + d + searchItems.length) % searchItems.length;
        [].forEach.call(panelHost.querySelectorAll('.v1-srow'), function (r) {
          var on = Number(r.dataset.i) === searchHi;
          r.setAttribute('data-hi', on ? 'yes' : 'no');
          r.setAttribute('aria-selected', String(on));
          if (on && d !== 0 && r.scrollIntoView) r.scrollIntoView({ block: 'nearest' });
        });
        var inp = panelHost.querySelector('.v1-input');
        if (inp) inp.setAttribute('aria-activedescendant', 'v1-sr-' + searchHi);
      }

      function commitSearch(i) {
        var it = searchItems[i];
        if (!it) return;
        if (it.act) ctx.set(it.act);
        commitCurrent();
      }

      function buildSearch() {
        panelHost.innerHTML =
          '<div class="v1-pane" data-kind="search">' +
          '<h3 class="v1-pane__h">Choose — search everything</h3>' +
          '<div class="v1-field">' + LAB.icon('search', 16) +
          '<input class="v1-input" type="text" role="combobox" aria-expanded="true"' +
          ' aria-autocomplete="list" aria-controls="v1-slist"' +
          ' aria-label="Search views, key figures and chart series"' +
          ' placeholder="Type to filter…" autocomplete="off" spellcheck="false"></div>' +
          '<h4 class="v1-pane__sub">Results</h4>' +
          '<div class="v1-slist" id="v1-slist" role="listbox" aria-label="Results"></div>' +
          '<p class="v1-pane__hint"><kbd>↑↓</kbd> move <kbd>⏎</kbd> apply <kbd>esc</kbd> close</p></div>';
        renderSearchRows();
      }

      /* ----------------------------------------------------- open / close -- */

      function openPanel(dim, trg) {
        restoreCommitted();
        openDim = dim;
        trigger = trg;
        if (dim === 'search') {
          searchQ = '';
          searchHi = 0;
          buildSearch();
        } else {
          buildPanel(dim);
        }
        panelHost.hidden = false;
        sync();
        if (dim === 'search') {
          var inp = panelHost.querySelector('.v1-input');
          if (inp) inp.focus();
        } else {
          var sel = panelHost.querySelector('[data-opt][aria-selected="true"]') ||
            panelHost.querySelector('[data-opt]');
          if (sel) { sel.tabIndex = 0; sel.focus(); }
        }
      }

      function focusTrigger(t) {
        var el = null;
        if (t.kind === 'cell') el = barEl.querySelector('.v1-cell[data-dim="' + t.dim + '"]');
        else el = sentEl.querySelector('.v1-tok[data-token="' + t.dim + '"]');
        if (el) {
          if (t.kind === 'cell') setRoving(el);
          el.focus();
        }
      }

      function closePanel(refocus) {
        if (!openDim) return;
        openDim = null;
        panelHost.hidden = true;
        panelHost.innerHTML = '';
        var t = trigger;
        trigger = null;
        /* sync FIRST: it rebuilds the sentence, and the token focus must land
           on the fresh node, not on one the rebuild is about to destroy. */
        sync();
        if (refocus && t) focusTrigger(t);
      }

      function restoreAndClose(refocus) {
        restoreCommitted();
        closePanel(refocus);
      }

      /* ------------------------------------------------------------ events -- */

      function onCalc() {
        clearTimeout(calcTimer);
        calcNote = 'flash';
        syncCalc();
        calcTimer = setTimeout(function () { calcNote = 'rest'; syncCalc(); }, 1400);
      }

      function onRootClick(e) {
        var cell = e.target.closest && e.target.closest('.v1-cell');
        if (cell) {
          var d = cell.dataset.dim;
          if (openDim === d) { restoreAndClose(true); return; }
          openPanel(d, { kind: 'cell', dim: d });
          return;
        }
        var tok = e.target.closest && e.target.closest('.v1-tok');
        if (tok) {
          var td = tok.dataset.token;
          if (openDim === td) { restoreAndClose(true); return; }
          openPanel(td, { kind: 'token', dim: td });
          return;
        }
        var srow = e.target.closest && e.target.closest('.v1-srow');
        if (srow) { commitSearch(Number(srow.dataset.i)); return; }
        var step = e.target.closest && e.target.closest('.v1-step');
        if (step && openDim === 'resolution') {
          var opts = optionsOf('resolution');
          var ix = 0;
          for (var i = 0; i < opts.length; i++) if (opts[i].id === ctx.state.resolution) ix = i;
          var nx = Math.max(0, Math.min(opts.length - 1, ix + Number(step.dataset.step)));
          preview('resolution', opts[nx].id);
          return;
        }
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && openDim && openDim !== 'search') { commitOption(openDim, opt.dataset.opt); return; }
        if (e.target.closest && e.target.closest('.v1-calc')) { onCalc(); return; }
        var infoB = e.target.closest && e.target.closest('.v1-info');
        if (infoB) {
          infoOpen = !infoOpen;
          repaintResult(ctx.state);
          var again = resEl.querySelector('.v1-info');
          if (again) again.focus();
        }
      }

      function onRootKey(e) {
        if (e.key === 'Escape') {
          if (openDim) { e.preventDefault(); restoreAndClose(true); }
          return;
        }
        var cell = e.target.closest && e.target.closest('.v1-cell');
        if (cell) {
          var cells = [].slice.call(barEl.querySelectorAll('.v1-cell'));
          var i = cells.indexOf(cell);
          var n = null;
          if (e.key === 'ArrowRight') n = cells[(i + 1) % cells.length];
          else if (e.key === 'ArrowLeft') n = cells[(i + cells.length - 1) % cells.length];
          else if (e.key === 'Home') n = cells[0];
          else if (e.key === 'End') n = cells[cells.length - 1];
          if (n) { e.preventDefault(); setRoving(n); n.focus(); }
          return;
        }
        if (openDim && openDim !== 'search') {
          var cur = e.target.closest && e.target.closest('[data-opt], .v1-step');
          if (cur) {
            var list = [].slice.call(panelHost.querySelectorAll('[data-opt], .v1-step'));
            var j = list.indexOf(cur);
            var nx = null;
            if (e.key === 'ArrowRight' || e.key === 'ArrowDown') nx = list[(j + 1) % list.length];
            else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') nx = list[(j + list.length - 1) % list.length];
            else if (e.key === 'Home') nx = list[0];
            else if (e.key === 'End') nx = list[list.length - 1];
            if (nx) {
              e.preventDefault();
              [].forEach.call(list, function (f) { f.tabIndex = -1; });
              nx.tabIndex = 0;
              nx.focus();
            }
            return;
          }
        }
        if (openDim === 'search' && e.target.classList && e.target.classList.contains('v1-input')) {
          if (e.key === 'ArrowDown') { e.preventDefault(); moveSearchHi(1); }
          else if (e.key === 'ArrowUp') { e.preventDefault(); moveSearchHi(-1); }
          else if (e.key === 'Enter') { e.preventDefault(); commitSearch(searchHi); }
        }
      }

      function onRootFocusin(e) {
        var cell = e.target.closest && e.target.closest('.v1-cell');
        if (cell) { setRoving(cell); return; }
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && openDim && openDim !== 'search') preview(openDim, opt.dataset.opt);
      }

      function onRootOver(e) {
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && openDim && openDim !== 'search') { preview(openDim, opt.dataset.opt); return; }
        var srow = e.target.closest && e.target.closest('.v1-srow');
        if (srow && Number(srow.dataset.i) !== searchHi) {
          searchHi = Number(srow.dataset.i);
          moveSearchHi(0);
        }
      }

      function onRootInput(e) {
        if (e.target.classList && e.target.classList.contains('v1-input')) {
          searchQ = e.target.value;
          searchHi = 0;
          renderSearchRows();
        }
      }

      function onRootPointerdown(e) {
        /* keep the input focused while a result row is clicked */
        if (e.target.closest && e.target.closest('.v1-srow')) e.preventDefault();
      }

      function onDocKey(e) {
        if ((e.ctrlKey || e.metaKey) && !e.altKey && (e.key === 'k' || e.key === 'K')) {
          var mine = root.contains(document.activeElement);
          var single = document.querySelectorAll('.lab-card').length === 1;
          if (!mine && !single) return;   // in the side-by-side view, only steal ⌘K when focus is here
          e.preventDefault();
          if (openDim === 'search') {
            var inp = panelHost.querySelector('.v1-input');
            if (inp) inp.focus();
            return;
          }
          openPanel('search', { kind: 'cell', dim: 'search' });
        }
      }

      function onDocDown(e) {
        if (!openDim) return;
        if (root.contains(e.target) && e.target.closest && e.target.closest('.v1-top')) return;
        restoreAndClose(false);
      }

      root.addEventListener('click', onRootClick);
      root.addEventListener('keydown', onRootKey);
      root.addEventListener('focusin', onRootFocusin);
      root.addEventListener('mouseover', onRootOver);
      root.addEventListener('input', onRootInput);
      root.addEventListener('pointerdown', onRootPointerdown);
      document.addEventListener('keydown', onDocKey);
      document.addEventListener('pointerdown', onDocDown);

      var off = ctx.on(function (state) {
        repaintResult(state);
        sync();
      });

      setRoving(barEl.querySelector('.v1-cell'));
      LAB.tip.attach(barEl.querySelector('.v1-cell[data-dim="search"]'), 'Search everything — Ctrl+K');
      repaintResult(ctx.state);
      sync();

      return {
        destroy: function () {
          clearTimeout(calcTimer);
          if (off) off();
          root.removeEventListener('click', onRootClick);
          root.removeEventListener('keydown', onRootKey);
          root.removeEventListener('focusin', onRootFocusin);
          root.removeEventListener('mouseover', onRootOver);
          root.removeEventListener('input', onRootInput);
          root.removeEventListener('pointerdown', onRootPointerdown);
          document.removeEventListener('keydown', onDocKey);
          document.removeEventListener('pointerdown', onDocDown);
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v1'] = {
    num: '1',
    name: 'Hybrid',
    tagline: 'The external counter-reading’s own proposal, built faithfully: six value cells, scoped in-flow panels, a clickable sentence, one universal Choose search.',
    drive: 'Click any of the five value cells — or the dotted words in the Showing sentence — to open that dimension in place; everything below slides down, nothing overlaps. Hover or arrows preview (the sentence says Previewing), click or Enter commits, Escape puts the committed state back. The sixth cell, Choose (also Ctrl/Cmd+K), searches views, key figures and chart series by name.',
    period: 'Click the Year cell (or the period token in the sentence): a compact text list with the four named views — Year, Summer week, Winter week, Day. No zoom, no brush: the counter-reading treats the period as categories, not a scale, so the four bookmarks are the whole choice.',
    cost: { clicks: 6, keys: 15 },
    why: [
      'This is the counter-proposal from part 3 of the external design review (State 1, 2 and 3), transcribed as drawn rather than improved. Its bet: the top of the column should answer "what am I looking at" before "what can I change" — so the bar shows six current VALUES (icon above word), not six category names, and the open cell is marked by a teal underline across its width plus a weight step, never by hue alone.',
      'The second bet is the reviewer’s topology principle: do not choose one mechanism, give each dimension the control its structure asks for. Visual outcomes (view, mode, carrier) get an icon gallery; the period’s four named categories get a compact text list; the ordered resolution gets a segmented control with stepper arrows. All of them open IN THE FLOW between the bar and the sentence — no overlay, everything below slides down — under one contract: open, preview on hover or focus, commit on click or Enter, Escape restores. The Showing sentence is the same machine in prose: five dotted teal tokens, each opening only its own dimension.',
      'Three things had to be decided beyond their drawings. The lab has nine views, not the six they sketched, so the view gallery wraps to a second row. Search commits are typed: a View switches the chart, a Key figure switches to its mode, a Chart series is already on the chart, so its row just carries the check. And the calculate band’s words ("Calculate year" / "Inputs changed — last calculated result") come from the stale-state prescription in their part 1, because nothing here computes by itself.',
      'The declared cost is honest about the price of scoping: three dimensions mean three open-pick-close rounds — 6 clicks, or 15 keystrokes from a cold keyboard (Tab, arrow to the cell, Enter, two arrows to the option, Enter — times three). The counter-reading accepts that price to keep every panel small enough to read at a glance.',
    ],
    changed: [
      'The control block is gone: six equal value cells with thin separators (icon above the current value as a word) replace the mode tabs, the chart rows and the three radio rows; a 4 px teal underline plus a weight step marks the open cell.',
      'Every dimension opens a scoped panel in the flow between the bar and the sentence: icon gallery for mode/view/carrier, compact text list for the period, ordered segmented control with stepper arrows for the resolution. Hover/focus previews, click/Enter commits, Escape restores the committed state.',
      'The Showing sentence became a control surface: five teal dotted-underlined tokens open the same scoped panels; during a preview the sentence says "Previewing:".',
      'Choose (sixth cell, also Ctrl/Cmd+K) is a universal search over views, key figures and chart series, with type labels, a check on the committed option and a keyboard-hint bar; the chart and sentence stay committed while typing.',
      'The 3×2 KPI tiles became six thin KEY FIGURES rows (label, bold value + unit, delta) under the legend, and the grey compute banner became a teal band: "Calculate year — showing last calculated result".',
    ],
    source: 'het tegenvoorstel van de externe tegenlezing, deel 3 (4 augustus 2026)',
    link: { title: 'Nielsen Norman Group — command palettes', url: 'https://www.nngroup.com/articles/command-palette/' },
  };
})();
