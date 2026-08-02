/* ============================================================================
   MECHANISM O — "Matrix": one act sets two things.

   Every other chooser on this page, the shipped one included, is a stack of
   one-of-N pickers you visit in turn: pick a chart here, then pick a period
   there. This one is a timetable. The nine charts run down the left, the four
   periods run across the top, and the thing you click is a CELL — which sets
   the chart and the period in the same act.

   Consequences that are the point, not side effects:
     - all NINE charts stand open at rest. Nothing is behind a door. The
       six-plus-an-indented-three split the shipped screen inherited from its
       predecessor has nowhere to happen: nine rows fit down a 440 px column
       where nine words never fit across it.
     - where you are is legible on both axes at once. The live cell is filled,
       its whole row is washed, its whole column is washed, and the two headers
       at the ends of that cross are marked. You never have to read two
       separate controls to know what is on screen.
     - the two axes can still be moved one at a time: the row header sets only
       the chart, the column header sets only the period.

   The other two parameters — carrier and resolution — belong on neither axis,
   so they sit under the grid as a six-icon strip.

   Each cell carries a sparkline of the real series for that combination, taken
   from the same maths the result panel draws with (LAB.chartSvg, first line
   path, re-projected into the cell). It is true data, not decoration: the
   `Duration curve` row falls away monotonically because that chart really does
   sort its values, and the four columns really do have different shapes.

   Keyboard: one Tab stop for the whole grid. Arrows walk it in two dimensions,
   Home/End jump to the ends of a row, Enter or Space picks, Escape snaps the
   cursor back to the live cell without picking anything.

   Everything it draws lives under [data-mech="o"] and every rule in
   o-matrix.css is behind that same selector. It writes nothing outside these
   two files and adds no listener to `document` or `window`.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  const CHARTS = LAB.CHARTS;                        // nine, already in mode order
  const PERIODS = LAB.param('period').options;      // four
  const STRIPS = [LAB.param('carrier'), LAB.param('resolution')];

  const ROWS = CHARTS.length;                       // 9
  const COLS = PERIODS.length;                      // 4

  function clamp(v, lo, hi) { return v < lo ? lo : (v > hi ? hi : v); }
  function chartIx(id) { for (let i = 0; i < ROWS; i++) if (CHARTS[i].id === id) return i; return 0; }
  function periodIx(id) { for (let i = 0; i < COLS; i++) if (PERIODS[i].id === id) return i; return 0; }

  /* ------------------------------------------------------------- sparklines */
  /* The shared model is the only source of numbers here. chartSvg() already
     projects the series into a 400x150 box; we lift the first series' path out
     of it and re-project that same path into a cell-sized viewBox. Nothing is
     invented, and nothing can drift away from the panel underneath. */

  const LINE_RE = /class="res__line res__line--\d+" d="([^"]+)"/;

  function pathOf(chartId, periodId, carrier, resolution) {
    const svg = LAB.chartSvg({
      mode: 'energy', chart: chartId, period: periodId,
      carrier: carrier, resolution: resolution,
    });
    const m = LINE_RE.exec(svg);
    return m ? m[1] : '';
  }

  function sparkSvg(chartId, periodId, carrier, resolution) {
    const d = pathOf(chartId, periodId, carrier, resolution);
    if (!d) return '';
    /* The 6/4/388/132 window trims chartSvg's own padding and its tick row, so
       the curve fills the cell instead of floating in the middle of it. */
    return '<svg viewBox="6 4 388 132" preserveAspectRatio="none" aria-hidden="true" focusable="false">' +
      '<path d="' + d + '" fill="none" stroke="currentColor" stroke-width="1.4"' +
      ' stroke-linejoin="round" vector-effect="non-scaling-stroke"/></svg>';
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['o'] = {
    mount: function (root, ctx) {

      /* ----------------------------------------------------------- markup -- */

      let html = '<div class="o__grid" role="grid" aria-label="Chart by period" aria-readonly="true">';

      html += '<div class="o__row o__row--head" role="row">' +
        '<div class="o__cell o__cell--corner" role="columnheader"></div>';
      PERIODS.forEach(function (p, c) {
        html += '<div class="o__cell o__cell--ch" role="columnheader" data-r="0" data-c="' + (c + 1) + '"' +
          ' tabindex="-1" aria-selected="false" aria-label="' + LAB.esc(p.label) + '">' +
          LAB.icon(p.icon, 18) + '</div>';
      });
      html += '</div>';

      CHARTS.forEach(function (ch, r) {
        /* A hairline where the mode changes. Mode is not a control here: it is
           which band of the column your chart sits in. */
        const band = r > 0 && CHARTS[r - 1].mode !== ch.mode;
        html += '<div class="o__row' + (band ? ' is-band' : '') + '" role="row">' +
          '<div class="o__cell o__cell--rh" role="rowheader" data-r="' + (r + 1) + '" data-c="0"' +
          ' tabindex="-1" aria-selected="false" aria-label="' + LAB.esc(ch.label) + '">' +
          LAB.icon(ch.icon, 18) + '</div>';
        PERIODS.forEach(function (p, c) {
          html += '<div class="o__cell o__cell--data" role="gridcell" data-r="' + (r + 1) + '" data-c="' + (c + 1) + '"' +
            ' tabindex="-1" aria-selected="false" aria-label="' + LAB.esc(ch.label + ', ' + p.label) + '">' +
            '<span class="o__spark"></span></div>';
        });
        html += '</div>';
      });
      html += '</div>';

      html += '<div class="o__params">';
      STRIPS.forEach(function (p, i) {
        if (i) html += '<span class="o__sep" aria-hidden="true"></span>';
        html += '<div class="o__strip" role="radiogroup" data-param="' + p.id + '" aria-label="' + LAB.esc(p.label) + '">';
        p.options.forEach(function (o) {
          html += '<button type="button" class="o__opt" role="radio" data-opt="' + o.id + '"' +
            ' tabindex="-1" aria-checked="false" aria-label="' + LAB.esc(p.label + ': ' + o.label) + '">' +
            LAB.icon(o.icon, 18) + '</button>';
        });
        html += '</div>';
      });
      html += '</div>';

      root.innerHTML = html;

      const grid = root.querySelector('.o__grid');

      /* cells[r][c]; r = 0 is the period header row, c = 0 the chart header
         column, and (0,0) — the corner — is deliberately not a stop. */
      const cells = [];
      for (let r = 0; r <= ROWS; r++) {
        cells.push([]);
        for (let c = 0; c <= COLS; c++) {
          cells[r].push(r === 0 && c === 0
            ? null
            : grid.querySelector('[data-r="' + r + '"][data-c="' + c + '"]'));
        }
      }

      /* -------------------------------------------------------- the words -- */
      /* Every icon control gets the fast tooltip. A cell's word is the pair,
         because a cell is a pair. */

      PERIODS.forEach(function (p, c) { LAB.tip.attach(cells[0][c + 1], p.label); });
      CHARTS.forEach(function (ch, r) {
        LAB.tip.attach(cells[r + 1][0], ch.label);
        PERIODS.forEach(function (p, c) {
          LAB.tip.attach(cells[r + 1][c + 1], ch.label + ' · ' + p.label);
        });
      });
      STRIPS.forEach(function (p) {
        p.options.forEach(function (o) {
          LAB.tip.attach(root.querySelector('.o__strip[data-param="' + p.id + '"] .o__opt[data-opt="' + o.id + '"]'),
            p.label + ': ' + o.label);
        });
      });

      /* ------------------------------------------------------- sparklines -- */
      /* The curves depend on carrier, resolution, the column's period and — for
         the duration curve only — the row's chart. So they are rebuilt when
         carrier or resolution moves, and never otherwise. */

      let sparkKey = '';
      function refreshSparks(state) {
        const key = state.carrier + '|' + state.resolution;
        if (key === sparkKey) return;
        sparkKey = key;
        for (let r = 1; r <= ROWS; r++) {
          const chartId = CHARTS[r - 1].id;
          for (let c = 1; c <= COLS; c++) {
            const holder = cells[r][c].querySelector('.o__spark');
            holder.innerHTML = sparkSvg(chartId, PERIODS[c - 1].id, state.carrier, state.resolution);
          }
        }
      }

      /* ------------------------------------------------------------ focus -- */

      let pos = { r: 1, c: 1 };

      function applyTabIndex() {
        for (let r = 0; r <= ROWS; r++) {
          for (let c = 0; c <= COLS; c++) {
            const el = cells[r][c];
            if (el) el.tabIndex = (r === pos.r && c === pos.c) ? 0 : -1;
          }
        }
      }
      function focusTo(r, c) {
        pos = { r: r, c: c };
        applyTabIndex();
        const el = cells[r][c];
        if (el) el.focus();
      }
      function step(dr, dc) {
        let r = clamp(pos.r + dr, 0, ROWS);
        let c = clamp(pos.c + dc, 0, COLS);
        if (r === 0 && c === 0) { if (dr) r = 1; else c = 1; }
        focusTo(r, c);
      }

      /* ----------------------------------------------------------- picking -- */

      function pick(r, c) {
        if (r > 0 && c > 0) {
          /* The whole mechanism, in one line: two slots, one act. */
          ctx.set({ chart: CHARTS[r - 1].id, period: PERIODS[c - 1].id });
        } else if (r === 0 && c > 0) {
          ctx.set({ period: PERIODS[c - 1].id });
        } else if (c === 0 && r > 0) {
          ctx.set({ chart: CHARTS[r - 1].id });
        }
      }

      function onClick(e) {
        const opt = e.target.closest('.o__opt');
        if (opt) {
          const patch = {};
          patch[opt.closest('.o__strip').dataset.param] = opt.dataset.opt;
          ctx.set(patch);
          return;
        }
        const cell = e.target.closest('.o__cell[data-r]');
        if (!cell) return;
        const r = Number(cell.dataset.r), c = Number(cell.dataset.c);
        pos = { r: r, c: c };
        applyTabIndex();
        pick(r, c);
      }

      /* ---------------------------------------------------------- keyboard -- */

      function onKey(e) {
        if (e.metaKey || e.ctrlKey || e.altKey) return;

        const opt = e.target.closest('.o__opt');
        if (opt) {
          const strip = opt.closest('.o__strip');
          const list = [].slice.call(strip.querySelectorAll('.o__opt'));
          const i = list.indexOf(opt);
          let j = -1;
          if (e.key === 'ArrowRight' || e.key === 'ArrowDown') j = (i + 1) % list.length;
          if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') j = (i + list.length - 1) % list.length;
          if (e.key === 'Home') j = 0;
          if (e.key === 'End') j = list.length - 1;
          if (j >= 0) {
            const patch = {};
            patch[strip.dataset.param] = list[j].dataset.opt;
            list[j].focus();
            ctx.set(patch);
            e.preventDefault();
          }
          return;
        }

        const cell = e.target.closest('.o__cell[data-r]');
        if (!cell) return;
        const r = Number(cell.dataset.r), c = Number(cell.dataset.c);
        pos = { r: r, c: c };

        switch (e.key) {
          case 'ArrowRight': step(0, 1); e.preventDefault(); return;
          case 'ArrowLeft': step(0, -1); e.preventDefault(); return;
          case 'ArrowDown': step(1, 0); e.preventDefault(); return;
          case 'ArrowUp': step(-1, 0); e.preventDefault(); return;
          case 'Home': focusTo(r, r === 0 ? 1 : 0); e.preventDefault(); return;
          case 'End': focusTo(r, COLS); e.preventDefault(); return;
          case 'Enter':
          case ' ':
          case 'Spacebar':
            pick(r, c); e.preventDefault(); return;
          case 'Escape': {
            /* Roaming the cursor changes nothing; Escape puts it back where the
               selection actually is, so a walk you did not mean costs nothing. */
            const st = ctx.state;
            focusTo(chartIx(st.chart) + 1, periodIx(st.period) + 1);
            LAB.tip.hide();
            e.preventDefault();
            return;
          }
          default: return;
        }
      }

      /* Keep the roving stop honest when focus arrives by Tab or by click. */
      function onFocusIn(e) {
        const cell = e.target.closest ? e.target.closest('.o__cell[data-r]') : null;
        if (!cell) return;
        pos = { r: Number(cell.dataset.r), c: Number(cell.dataset.c) };
        applyTabIndex();
      }

      /* ------------------------------------------------------------ paint -- */

      function paint(state) {
        const lr = chartIx(state.chart) + 1;
        const lc = periodIx(state.period) + 1;

        for (let r = 0; r <= ROWS; r++) {
          for (let c = 0; c <= COLS; c++) {
            const el = cells[r][c];
            if (!el) continue;
            const live = r === lr && c === lc;
            const rowLive = r === lr && c > 0 && !live;
            const colLive = c === lc && r > 0 && !live;
            const headOn = (r === 0 && c === lc) || (c === 0 && r === lr);
            el.classList.toggle('is-live', live);
            el.classList.toggle('is-rowlive', rowLive);
            el.classList.toggle('is-collive', colLive);
            el.classList.toggle('is-on', headOn);
            el.setAttribute('aria-selected', String(live || headOn));
          }
        }

        STRIPS.forEach(function (p) {
          const strip = root.querySelector('.o__strip[data-param="' + p.id + '"]');
          [].forEach.call(strip.querySelectorAll('.o__opt'), function (b) {
            const on = b.dataset.opt === state[p.id];
            b.classList.toggle('is-on', on);
            b.setAttribute('aria-checked', String(on));
            b.tabIndex = on ? 0 : -1;
          });
        });

        refreshSparks(state);

        /* Only re-park the cursor when nobody is standing on the grid; moving
           focus out from under a keyboard user would be a bug, not a service. */
        if (!grid.contains(document.activeElement)) {
          pos = { r: lr, c: lc };
        }
        applyTabIndex();
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      root.addEventListener('focusin', onFocusIn);

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          root.removeEventListener('focusin', onFocusIn);
          if (off) off();
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['o'] = {
    letter: 'O',
    name: 'Matrix',
    tagline: 'A timetable: nine charts down, four periods across, and one cell sets both.',
    drive: 'Click a cell where a chart row meets a period column and both are set at once; click the icon at the head of a row or a column to move only that one axis. On the keyboard, Tab once into the grid, walk it with the arrow keys, Enter to pick, Escape to jump back to where the selection is. The six icons under the grid are carrier and resolution.',
    cost: { clicks: 2, keys: 17 },
    why: [
      'Every other chooser here treats the five slots as five separate questions and makes you answer them one at a time. But two of them are almost never asked separately: you want Storage in a winter week, or the duration curve over a year — the chart and the stretch of time arrive in your head as one thought. So they are put on two axes of one grid, and the cell where they cross is a single control. That is what takes the errand at the bottom of this page from three acts to two, and it is the only thing on the page that lowers the number of acts rather than the number of pixels.',
      'The second thing a grid buys is that nothing has to hide. The shipped screen splits the nine charts six-and-then-three because nine words will not fit across a 440 px column; the eight other icon mechanisms solve that by putting eight of the nine behind a door. Nine rows down a column need no door at all — all nine charts stand open here, with a live sparkline of their own data in every cell, and the sparkline is the same maths the panel underneath draws with rather than a picture of a curve.',
      'The price is ink and a slip. Forty-nine cells stand open where the shipped screen has twenty-two controls and mechanism T has six; the block is about 270 px tall, the tallest of the eleven, and 36 faint sparklines is a lot of texture for a column that also has to hold a chart and six key figures. (The numbers panel below reports 7 controls, not 49 — the grid is one composite widget with one Tab stop, which is what the count measures. Read 49.) And because one act sets two things, one misclick also sets two things: land a column off and you have silently changed the period as well as the chart, where on the shipped screen a slip costs you one wrong value.',
      'The third cost is a bias baked into the layout. Period got promoted to an axis and carrier and resolution did not, so the grid quietly says that period is the parameter that belongs with the chart — true for this data, and an assumption that would have to be re-tested if the app grew a fourth parameter people change just as often. Mode disappeared as a control entirely: it is now only the band of the column your chart sits in, which is a real loss for anyone who thinks in modes first and charts second.',
    ],
    changed: [
      'One act sets two slots. Clicking a cell writes chart and period together; every other mechanism here, the shipped one included, needs one act per slot.',
      'All nine charts are visible at rest, in nine rows — so the six-plus-an-indented-three split, which is a leftover row limit from the tool this screen replaces, has nowhere to happen and nothing is behind a door.',
      'Where you are is shown on both axes at once: the live cell is filled, its row and its column are washed, and the chart icon and period icon at the ends of that cross are marked. The shipped screen shows two unrelated highlighted buttons.',
      'Each of the 36 cells carries a sparkline of that combination\'s real series, taken from the same model the result panel draws with. Eight of the nine rows share one series in this stand-in model, so their sparklines repeat; the duration-curve row visibly falls away because that chart really does sort its values.',
      'The three mode tabs are gone. Mode follows the chart you land on, and is shown only as the band the row sits in — two hairlines split the nine rows 4/3/2.',
      'The keyboard walks in two dimensions from a single Tab stop, instead of tabbing between five one-dimensional rows: arrows move, Enter picks, Escape returns the cursor to the live cell without changing anything.',
    ],
    source: 'Crosstab and pivot pickers: selecting a range in a spreadsheet, the report grids in Google Analytics where a row dimension and a column dimension meet in one cell, and above all the airline fare matrix (ITA Matrix, Google Flights\' date grid), where the cell you click is a departure date and a return date at the same time and the numbers printed in the cells are what makes the grid scannable without opening anything.',
    link: {
      title: 'Wikipedia — Pivot table, the crosstab this grid is a two-axis picker version of',
      url: 'https://en.wikipedia.org/wiki/Pivot_table',
    },
  };
})();
