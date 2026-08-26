/* ============================================================================
   VARIANT 22 - "the picture, trimmed": variant 21 with the graphs held to three
   parts in four, the key figures cut back to what each picture cannot say for
   itself, and two colours that were the same colour told apart.

   Everything here answers the owner's review of variant 21 on 20 August 2026.
   Six changes, all of them subtraction:

   1. A GRAPH IS AT MOST THREE PARTS TALL TO FOUR WIDE. 21 let a graph run to
      one to one and the Sankey to two to one. One to one is already a frame
      that reads as a cliff rather than as a curve; H_CAP comes down to 300 on
      the 400-wide viewBox, and the Sankey - which does need the extra room for
      four sources and two sinks - comes down from two to one to ONE to one.

   2. THE KEY FIGURES ARE ABOUT THE PICTURE ABOVE THEM, or they are not there.
        Profiles / Live                 no key figures at all
        Profiles / Import-Export        the four grid numbers only
        Profiles / Consumption-Prod.    the four site numbers only
        Totals                          none - every bar already carries its
                                        total and every part its share
        Flows                           none - the same, on the ribbons
        Grid                            unchanged, but see 4
      What is left of the old eight-row block (LAB.KPIS plus the two peaks)
      belongs to the cost and CO2 charts, which draw the lab's stand-in and have
      nothing but their numbers - and which this variant cannot reach, because
      Financial and Sustainability are out of service.

   3. A CHART THAT CANNOT GROW DOES NOT CLAIM THE WINDOW. In 21 the target
      height was set before anything asked whether a graph could use it, so
      Totals - correctly not allowed to grow - stood as tall as the screen with
      a field of white under its bars. It now ends where its bars end.

   4. TIME OVER THE LIMIT IS COUNTED IN HOURS. A share needs a denominator, and
      under Grid's splits the denominator moves: 1 % of daytime is not 1 % of
      nighttime and neither is 1 % of the year.

   5. TWO COLOURS THAT WERE ONE COLOUR. On the heat carrier, Space heating and
      Hot water were both #0077bb, and Gas and the heat pump's electricity were
      both #33bbee - the palette has --dv-hp and --dv-cat-2 at the same hex, and
      --dv-ev and --dv-cat-3 at another. Hot water moves to --dv-cat-1 and Gas
      to --dv-cat-4. Fuel leaves --dv-cat-7, which is all but the dark theme's
      own muted text and so vanished against the Sankey's Consumption node.

   6. A LEGEND SQUARE IS THE COLOUR OF THE THING IT NAMES. The net panel's two
      translucent marks were called .v22-mark--import and --export and sat later
      in the file than the solid ones, so the Totals legend showed pale pink
      against a deep red bar and the Sankey legend did the same. They are now
      --netimport and --netexport, and belong to the net panel alone.

   7. THE SEARCH MAY ONLY OFFER WHAT THIS COLUMN CAN REACH. It was a hole
      straight through variant 21's own dead-mode guard: it listed the key
      figures of all three modes, and "CO2 emitted" carried a patch into the
      Sustainability mode, so one click drew the CO2 chart on the lab's
      stand-in while the Mode panel behind it still said Not available. The
      other six rows were no better - LAB.KPIS.energy is drawn by kfHtml, which
      change 2 leaves unreachable. The list is rebuilt out of what the column
      actually draws: the four charts, fourteen key figures each pointing at the
      picture that prints it, and the series of the legend on screen rather than
      the model's two stand-in names. See buildSearchItems.

   Everything else is variant 21: the real year under Profiles, Totals as
   stacked bar pairs, Flows as a Sankey, Grid as a load duration curve, the two
   dead modes, and the column that fills the window.

   Scope: everything lives under [data-var="v22"]; all CSS in v22.css behind the
   same selector, plus the one data file. Nothing outside them is touched.
   ============================================================================ */
(function () {
  'use strict';

  var LAB = window.LAB;
  var CS = window.LAB_CHARTSET;          // the 2026 catalogue, shared with 7 to 10

  /* the three dimensions the chart may bend: shown, limited, locked or gone */
  /* No resolution: it left the bar with the owner's change of 17 August.
     The state still carries one because the model draws with it. */
  var PARAMS = ['carrier', 'period'];

  /* `nchart` and not `chart`: the chosen chart is one of the catalogue's
     fifteen, which the model has never heard of. It rides on the state under a
     key the model's reconcile does not know (the same trick chartH uses), while
     `chart` keeps holding one of the model's nine — the base that draws the
     stand-in picture and keeps the model's own mode/chart invariant true.
     `view` rides along the same way, and is null for a chart that has none. */
  var SEL_KEYS = ['mode', 'nchart', 'view', 'carrier', 'nperiod', 'period', 'resolution'];
  /* THE ORDER, owner 17 August: Mode, Chart, (View), Carrier, Period,
     Resolution, and the search last. View sits directly behind the chart it
     belongs to. Every one of them is always in the row; `stateOf()` below says
     what each one IS for the chart currently showing. */
  var DIM_ORDER = ['mode', 'chart', 'view', 'carrier', 'period'];
  /* `word` is now what the CELL says as well as how the dimension is named in
     tooltips and aria-labels — one word per dimension, fixed. `panel` is the
     heading of the panel it opens (drawn uppercase by the stylesheet). */
  var DIM = {
    mode: { word: 'Mode', panel: 'Choose mode', kind: 'icons' },
    /* "View" became "Chart" in both places, owner 17 August. */
    chart: { word: 'Chart', panel: 'Choose chart', kind: 'icons' },
    /* ...and "View" came back on the same day, meaning something smaller: one
       of the two or three cuts of the chart you are already on. */
    view: { word: 'View', panel: 'Choose view', kind: 'icons' },
    carrier: { word: 'Carrier', panel: 'Choose carrier', kind: 'icons' },
    /* All the same kind now. The period lost its stacked text list in
       variant 2; the resolution lost its stepper strip in variant 3. */
    period: { word: 'Period', panel: 'Choose period', kind: 'icons' },
    resolution: { word: 'Resolution', panel: 'Choose resolution', kind: 'icons' },
  };

  /* THE BAR NEVER CHANGES SHAPE (owner, 17 August, correcting the first cut of
     this variant): all seven cells are always in the row, in the same places.
     What changes is what a cell IS:

       free    the cell opens its panel, as everywhere else
       locked  it shows the value it is fixed to — icon and all — and does not
               open (Grid is always electricity, Flows always all carriers)
       off     the dimension does not apply to this chart. The word stays, so
               the row keeps its shape and its rhythm, and THE ICON GOES: an
               empty cell says "nothing to show here" better than a greyed
               picture of something that does not apply. It does not open.

     Keeping the row stable is worth more than the pixels it costs: every cell
     is always in the same place, so the bar can be learned once — which is
     what variants 10 and 11's first cut gave away by letting cells vanish. */
  function stateOf(dim, state) {
    /* Totals hides the View cell on heat and on all carriers: those two have
       one pair of bars each and nothing to choose between. */
    if (dim === 'view') {
      if (isTotals(state)) return totHasViews(state) ? 'free' : 'off';
      return CS.hasViews(state.nchart) ? 'free' : 'off';
    }
    if (PARAMS.indexOf(dim) >= 0) {
      if (!CS.paramApplies(dim, state.nchart)) return 'off';
      if (CS.paramLock(dim, state.nchart)) return 'locked';
    }
    return 'free';
  }
  function lockOf(dim, state) {
    return PARAMS.indexOf(dim) >= 0 ? CS.paramLock(dim, state.nchart) : null;
  }
  function appliesIn(dim, state) { return stateOf(dim, state) !== 'off'; }

  /* The short forms for the last steps of the sentence fit, from the shared
     catalogue: the new chart names are long ("Conversation guideline
     companies" is 32 characters) and the sentence has to survive them. */
  var SHORT = CS.SHORT;

  /* CHANGE 2. Variant 1's sentence read "over a full year, for electricity, in
     hourly steps" and needed two lines at 13 px in a 440 px column. The
     connectives carry no information the tokens do not already carry, so they
     go; what is left is the same values in the same order.

     The period's own two tables are gone from here: with eleven options that
     depend on the view, its word comes out of the option itself (and out of
     CS.SHORT for the fit). */
  var CARRIER_TOKEN = { elec: 'electricity', heat: 'heat', all: 'all carriers' };
  /* the short forms the fit routine falls back to before it gives up */
  var CARRIER_SHORT = { elec: 'elec.', heat: 'heat', all: 'all' };

  /* TWO LINES ARE ALLOWED NOW (owner, 17 August). Since variant 2 this line
     was forbidden to wrap: it stepped 13 → 12.5 → 12 px and then started
     shortening words, all to stay on one line in a 440 px column. The owner
     has let that go, so the sentence wraps, and the whole table below is only
     reached when even TWO lines will not hold it.

     What that buys is worth having: at 13 px with every word in full, the
     reader gets "Highest peak week" and "Consumption/Production" as they are
     written everywhere else in the column, instead of "peak week" and
     "Cons/Prod". The first step now wins almost everywhere, and the shortening
     steps are the emergency they were always meant to be.

     12 px stays the floor of the house type scale (docs/huisstijl.md), and this
     table never goes under it: what gives way instead is the length of the
     words. `short: 'tail'` shortens period, carrier and resolution — the three
     with a natural short form — and leaves the two names the reader is actually
     looking for at full length; `short: true` shortens those two as well. */
  var FIT_STEPS = [
    { px: 13, short: false, dash: ' — ' },
    { px: 12.5, short: false, dash: ' — ' },
    { px: 12, short: false, dash: ' — ' },
    { px: 12, short: 'tail', dash: ' — ' },
    { px: 12, short: true, dash: ' — ' },
    { px: 12, short: true, dash: ' · ' },
  ];

  var CALC_NOTE = {
    rest: 'Showing last calculated result',
    stale: 'Inputs changed — last calculated result',
    flash: 'Calculated ✓',
  };

  /* Typing "co2" has to find "CO₂", and "CO₂ emitted" with it: the labels carry
     a subscript two, which no keyboard types. Both sides are folded to plain
     digits before they are compared. */
  var SUBS = { '₀': '0', '₁': '1', '₂': '2', '₃': '3', '₄': '4', '₅': '5', '₆': '6', '₇': '7', '₈': '8', '₉': '9' };
  function norm(s) {
    return String(s).toLowerCase().replace(/[₀₁₂₃₄₅₆₇₈₉]/g, function (c) { return SUBS[c]; });
  }

  /* Four icons this variant needs and the catalogue does not have. Same family
     as the rest: 24x24, 1.6 stroke, round caps, currentColor, one silhouette
     each. They sit here rather than in chartset.js because no other variant has
     a chart with modes. */
  var S15 = 'fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"';
  var ICONS15 = {
    /* read: the pointer, with the guide line it drops on the curve */
    read: '<path d="M6.4 3.4v13.2l3.2-3.1 2.1 4.9 2.6-1.1-2-4.7h4.4Z"/><path d="M20.2 3.6v16.8"/>',
    /* zoom: a magnifier with both directions in it */
    zoom: '<circle cx="10.6" cy="10.6" r="6.4"/><path d="m15.4 15.4 5.4 5.4"/>' +
      '<path d="M7.6 10.6h6"/><path d="M10.6 7.6v6"/>',
    /* pan: the year sliding under a fixed frame */
    pan: '<path d="M3.4 12h17.2"/><path d="m7.2 8.2-3.8 3.8 3.8 3.8"/><path d="m16.8 8.2 3.8 3.8-3.8 3.8"/>',
    /* night: the crescent, for the twelve hours the model's day does not cover */
    moon: '<path d="M20.2 14.8A8.6 8.6 0 0 1 9.2 3.8a8.6 8.6 0 1 0 11 11Z"/>',
    /* weekend: the week with its last two days picked out */
    weekend: '<rect x="3.4" y="5.4" width="17.2" height="15.2" rx="2"/>' +
      '<path d="M3.4 10.2h17.2"/><path d="M8 3.4v4"/><path d="M16 3.4v4"/>' +
      '<path d="M13.6 13.2h4.6v4.6h-4.6z"/>',
    /* export: out of the box, upwards */
    export: '<path d="M12 3.4v11.2"/><path d="m7.8 7.6 4.2-4.2 4.2 4.2"/>' +
      '<path d="M4.6 14.2v4.2a2 2 0 0 0 2 2h10.8a2 2 0 0 0 2-2v-4.2"/>',
  };
  function icon15(name, size) {
    var inner = ICONS15[name];
    if (!inner) return CS.icon(name, size);
    var px = size || 20;
    return '<svg class="lab-ic" viewBox="0 0 24 24" width="' + px + '" height="' + px + '" ' + S15 +
      ' aria-hidden="true" focusable="false">' + inner + '</svg>';
  }

  /* THE THREE THINGS THE POINTER CAN DO TO THE CHART. Read is what every
     variant has done since round 1; the other two are new here. Zoom is one
     mode and not two because the gesture carries the direction: right and down
     zooms in on what you dragged across, left and up puts it back. */
  var GMODES = [
    { id: 'read', icon: 'read', label: 'Read', tip: 'Read values off the chart' },
    { id: 'zoom', icon: 'zoom', label: 'Zoom', tip: 'Drag right to zoom in, left to zoom out. Double-click for the whole year' },
    { id: 'pan', icon: 'pan', label: 'Pan', tip: 'Drag the chart through the year' },
  ];

  /* ------------------------------------------------------------ the data -- */
  /* data/profile-2025.js, loaded before this file. If it is missing the variant
     draws the stand-in like every other column rather than an empty box. */
  var PRO = window.LAB_PROFILE || null;
  var PER_DAY = 96;                       /* quarter hours */

  /* the five that stack, then the one that is production */
  var SERIES = [
    { key: 'base', cls: 'base' },
    { key: 'cooking', cls: 'cooking' },
    { key: 'ev', cls: 'ev' },
    { key: 'heat', cls: 'heat' },
    { key: 'airco', cls: 'airco' },
  ];


  /* ==========================================================================
     TOTALS, as horizontal stacked bars (owner, 19 August). Profiles answers
     "how does it run through time"; Totals answers "how much, of what, in
     this period". Four pictures, chosen by carrier and - on electricity only -
     by view:

       Self consumption · electricity   what was used, split into locally made
                                        and taken from outside; what was made,
                                        split into used here and sent back
       Devices · electricity            the same six series Profiles draws
       (no view) · heat                 what the heat went into, and where it
                                        came from
       (no view) · all carriers         what came in, and what went out

     TWO BARS, ONE SCALE. The second bar is drawn against the same axis as the
     first, so "we made a third of what we used" is a length you can see rather
     than a percentage you have to read. That is the whole reason to put them
     one above the other instead of side by side.

     WHERE THE NUMBERS COME FROM. Everything electric is the real model run,
     summed over the window on screen from the raw quarter hours - the same
     source Profiles draws, so the two can never disagree. Gas, diesel and the
     heat breakdown are NOT in the workbook: they are filler, built out of the
     real series so that they at least move the way the real thing would (the
     seasonal ones follow the measured heat demand, the flat ones follow
     elapsed time). Every filler row says so, in the chart and in the legend.
     ========================================================================== */

  /* the invented constants, all in one place so they are easy to find and
     easy to replace when the real columns arrive. FILLER, every one. */
  var FILL = {
    cop: 3.7,            /* heat pump: 1 kWh electricity carries 3.7 kWh heat */
    gasPerHeatKwh: 2.6,  /* gas burnt per kWh of electric heat demand */
    lossShare: 0.05,     /* of the heat that enters the building, lost in the gas train */
    hotWaterPerH: 89.2,  /* kWh of hot water per hour, flat across the year */
    dieselPerH: 412.3,   /* kWh of diesel and petrol per hour, flat */
    gasOtherPerH: 60.0,  /* kWh of gas per hour for everything that is not heat */
  };

  /* THE PERIODS TOTALS OFFERS, and only these seven (owner, 19 August). Two of
     them - Night and Weekend - are not in the shared catalogue, so they are
     declared here rather than added to chartset.js, where they would appear in
     variants 7 to 17 as well.

     2025 opens on a Wednesday, so the first Saturday is day 3; the weekend is
     that Saturday and Sunday. The night is the one that follows the model's
     own single day, six in the evening to six in the morning. */
  var TOT_PERIODS = [
    { id: 'year', label: 'Year', icon: 'cal-year', preset: 'year' },
    { id: 'summer', label: 'Summer week', icon: 'sun', preset: 'summer' },
    { id: 'winter', label: 'Winter week', icon: 'snow', preset: 'winter' },
    { id: 'week', label: 'Week', icon: 'cal-week', win: { d0: 46, d1: 53 } },
    { id: 'weekend', label: 'Weekend', icon: 'weekend', win: { d0: 3, d1: 5 } },
    { id: 'day', label: 'Day', icon: 'sun-arc', preset: 'day' },
    { id: 'night', label: 'Night', icon: 'moon', win: { d0: 46.75, d1: 47.25 } },
  ];
  var TOT_PERIOD_BY = {};
  TOT_PERIODS.forEach(function (o) { TOT_PERIOD_BY[o.id] = o; });
  function isTotals(state) { return state.nchart === 'totals'; }

  /* THE WINDOW THE BARS ARE SUMMED OVER. Not LAB.winOf: the shared model floors
     every window at eighteen hours (MIN_SPAN), which would turn the twelve-hour
     night into something that is not a night. The bars are drawn by this
     variant out of the raw quarter hours, so they can use the true window; what
     is mirrored onto the model's own `win` stays the floored one, and the only
     visible consequence is that the time bar's band is a shade wide on Night. */
  function totWin(state) {
    var o = TOT_PERIOD_BY[state.nperiod];
    if (o && o.win) return o.win;
    return LAB.winOf(state);
  }

  /* VIEWS BELONG TO ELECTRICITY (owner, 19 August). Heat and all-carriers each
     have exactly one pair of bars, so there is nothing to choose between and
     the View cell is not drawn at all. */
  function totHasViews(state) { return isTotals(state) && state.carrier === 'elec'; }

  /* Which layout a state asks for: two panels for the views about what the site
     does, one net panel for Import/Export, and nothing at all for the charts
     that keep the stand-in. */
  /* THREE VIEWS, THREE PICTURES.
       imexp  'net'    the net load alone, as it was before the merge
       live   'full'   consumption and production, and the net load under the
                       legend - the one view that carries all three
       else   'split'  consumption and production
     PANEL_H is the height budget that follows from that. Only Live pays for
     three panels, so only Live is compressed; the other two views get the
     heights they had before any of this. The column is capped at 720 px and
     Live is the state that comes closest to it. */
  function proLayout(state) {
    if (!PRO || state.nchart !== 'profiles') return null;
    if (state.view === 'imexp') return 'net';
    return state.view === 'live' ? 'full' : 'split';
  }
  var PANEL_H = {
    split: { dem: 118, sol: 92 },
    full: { dem: 90, sol: 64, net: 74 },
    net: { net: 170 },
  };

  /* THE WINDOW, IN QUARTER HOURS. The state's window is in day-of-year floats;
     the data is one value per quarter hour from 1 January. Everything below
     works on that slice and on nothing else - no caching, because a window
     changes on every frame of a drag and a stale cache would be worse than the
     arithmetic it saves. */
  function proSlice(state, points) {
    var w = LAB.winOf(state);
    var i0 = Math.max(0, Math.round(w.d0 * PER_DAY));
    var i1 = Math.min(PRO.n, Math.max(i0 + 2, Math.round(w.d1 * PER_DAY)));
    var count = i1 - i0;
    var n = Math.max(2, Math.min(points, count));
    var step = count / n;
    var out = { n: n, i0: i0, i1: i1, d0: w.d0, d1: w.d1, series: {} };
    /* THE NET SERIES KEEPS ITS EXTREMES. A year is 35 040 quarter hours drawn
       across 200 pixel columns: each column is nearly two days, and the mean of
       two days is almost always an import even when half the daylight hours
       were an export. Averaging would erase the one thing the Import/Export
       view exists to show, so that series carries a floor and a ceiling per
       bucket as well - the envelope - and the panel draws all three. */
    var lo = new Array(n), hi = new Array(n);
    for (var b = 0; b < n; b++) {
      var a0 = i0 + Math.floor(b * step);
      var b1 = Math.max(a0 + 1, i0 + Math.floor((b + 1) * step));
      var mn = Infinity, mx = -Infinity;
      for (var q = a0; q < b1 && q < PRO.n; q++) {
        var v = PRO.series.net[q];
        if (v < mn) mn = v;
        if (v > mx) mx = v;
      }
      lo[b] = mn === Infinity ? 0 : mn;
      hi[b] = mx === -Infinity ? 0 : mx;
    }
    out.netLo = lo;
    out.netHi = hi;
    var names = ['base', 'cooking', 'ev', 'heat', 'airco', 'solar', 'net'];
    names.forEach(function (name) {
      var src = PRO.series[name];
      var dst = new Array(n);
      for (var k = 0; k < n; k++) {
        var a = i0 + Math.floor(k * step);
        var b = Math.max(a + 1, i0 + Math.floor((k + 1) * step));
        var sum = 0;
        for (var i = a; i < b && i < PRO.n; i++) sum += src[i];
        dst[k] = sum / Math.max(1, Math.min(b, PRO.n) - a);
      }
      out.series[name] = dst;
    });
    return out;
  }
  /* the moment at bucket k, as a day-of-year float */
  function proDayAt(sl, k) {
    return sl.d0 + (k / Math.max(1, sl.n - 1)) * (sl.d1 - sl.d0);
  }

  /* ---------------------------------------------------------- the drawing -- */
  /* The same box the model uses - 400 wide, 6 px of padding at each end - so a
     day is in the same place on these panels as on the stand-in, and the zoom
     and pan of variant 15 need no special case for them. */
  /* THE LEFT PADDING IS THE Y AXIS (owner, 19 August). It was 6 units, which
     was all the room a chart with no y labels needs. A scale needs a gutter,
     and "2,000" at 9 px in a 400-wide viewBox is about 24 units wide, so the
     plot now starts at 30.

     That number is not local: the pointer maps a screen x onto a day through
     this same padding, so zoom, pan and the read guide all have to be told.
     They are - see padOf() - and the stand-in charts, which the model still
     draws on its own 6-unit padding, keep theirs. */
  var PW = 400, PPL = 30, PPR = 6, PPT = 8, PPB = 15;
  var STANDIN_PL = 6, STANDIN_PR = 6;      /* the model's own chartGeom */

  /* ROUND NUMBERS ON THE AXIS, not quarters of whatever the maximum happens to
     be. The scale is padded by 6 % so the peak clears the frame, which makes
     the top of it a number like 1 987 - useless as a label and useless as a
     grid line. This picks the 1/2/5 x 10^n step nearest to `target` divisions
     and the chart draws its grid AT those values, so every line on the picture
     is a number a reader can hold. */
  function niceStep(range, target) {
    var raw = Math.abs(range) / Math.max(1, target);
    if (!(raw > 0)) return 1;
    var mag = Math.pow(10, Math.floor(Math.log(raw) / Math.LN10));
    var norm = raw / mag;
    return (norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 5 ? 5 : 10) * mag;
  }
  function niceTicks(lo, hi, target) {
    var step = niceStep(hi - lo, target);
    var out = [];
    var v = Math.ceil(lo / step) * step;
    for (; v <= hi + step * 0.001 && out.length < 12; v += step) {
      out.push(Math.abs(v) < step * 0.001 ? 0 : v);
    }
    return out;
  }
  /* one y label, right-aligned into the gutter, plus its grid line */
  function yAxisHtml(vals, y, opts) {
    var pl = opts.pl === undefined ? PPL : opts.pl;
    var pr = opts.pr === undefined ? PPR : opts.pr;
    var skipZero = opts.skipZero;
    return vals.map(function (v) {
      var yy = Number(y(v));
      if (!isFinite(yy) || yy < PPT - 1 || yy > opts.h - PPB + 1) return '';
      var g = (skipZero && v === 0) ? ''
        : '<line class="v22-grid" x1="' + pl + '" x2="' + (PW - pr) +
          '" y1="' + yy.toFixed(1) + '" y2="' + yy.toFixed(1) + '"/>';
      return g + '<text class="v22-ylabel" x="' + (pl - 4) + '" y="' + (yy + 3).toFixed(1) +
        '" text-anchor="end">' + LAB.num(v, 0) + '</text>';
    }).join('') +
      '<line class="v22-yaxis" x1="' + pl + '" x2="' + pl +
      '" y1="' + PPT + '" y2="' + (opts.h - PPB) + '"/>';
  }

  function px(f) { return (PPL + f * (PW - PPL - PPR)).toFixed(1); }

  /* x labels: months for a long window, days for a few, hours for one. Written
     here rather than borrowed from the model, which keeps its ticks to itself. */
  var MONTH_ABBR = 'JFMAMJJASOND';
  var MONTH_LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  function proTicks(sl) {
    var span = sl.d1 - sl.d0, out = [], i, acc, mid;
    if (span > 45) {
      acc = 0;
      for (i = 0; i < 12; i++) {
        mid = acc + MONTH_LEN[i] / 2;
        acc += MONTH_LEN[i];
        if (mid >= sl.d0 && mid <= sl.d1) out.push({ f: (mid - sl.d0) / span, t: MONTH_ABBR.charAt(i) });
      }
      return out;
    }
    if (span > 2.5) {
      for (i = Math.ceil(sl.d0); i <= Math.floor(sl.d1); i++) {
        if (out.length < 9) out.push({ f: (i - sl.d0) / span, t: String(dayOfMonth(i)) });
      }
      return out;
    }
    for (i = 0; i <= 6; i++) {
      var d = sl.d0 + (i / 6) * span;
      out.push({ f: i / 6, t: hhOf(d) });
    }
    return out;
  }
  function dayOfMonth(doy) {
    var d = Math.max(0, Math.min(364, Math.floor(doy))), m = 0;
    while (d >= MONTH_LEN[m]) { d -= MONTH_LEN[m]; m++; }
    return d + 1;
  }
  function monthOf(doy) {
    var d = Math.max(0, Math.min(364, Math.floor(doy))), m = 0;
    while (d >= MONTH_LEN[m]) { d -= MONTH_LEN[m]; m++; }
    return m;
  }
  function hhOf(doy) {
    var h = Math.floor((doy % 1) * 24);
    return (h < 10 ? '0' : '') + h + ':00';
  }
  var MONTH_NAME = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  function whenWords(doy, span) {
    var day = dayOfMonth(doy) + ' ' + MONTH_NAME[monthOf(doy)];
    return span > 2.5 ? day : day + ' ' + hhOf(doy);
  }

  /* ONE PANEL. `stack` draws the series on top of each other, which is what a
     stacked line graph is: each line is the running total, and the band under
     it is that series' own share of the moment. */
  function panelSvg(sl, keys, opts) {
    var h = opts.h, max = opts.max || 1;
    var y = function (v) { return (h - PPB - (v / max) * (h - PPT - PPB)).toFixed(1); };
    var n = sl.n, i, k;
    /* the grid is the axis now: same values, drawn once, labelled once */
    var grid = yAxisHtml(niceTicks(0, max, h > 90 ? 3 : 2), y, { h: h, skipZero: true });
    var cum = new Array(n);
    for (i = 0; i < n; i++) cum[i] = 0;
    var bands = '', lines = '';
    keys.forEach(function (s) {
      var vals = sl.series[s.key];
      var top = new Array(n), bot = new Array(n);
      for (i = 0; i < n; i++) { bot[i] = cum[i]; cum[i] = cum[i] + vals[i]; top[i] = cum[i]; }
      var up = [], down = [];
      for (i = 0; i < n; i++) up.push((i ? 'L' : 'M') + px(i / (n - 1)) + ' ' + y(top[i]));
      for (i = n - 1; i >= 0; i--) down.push('L' + px(i / (n - 1)) + ' ' + y(bot[i]));
      bands += '<path class="v22-band v22-band--' + s.cls + '" d="' + up.join(' ') + ' ' + down.join(' ') + ' Z"/>';
      lines += '<path class="v22-line v22-line--' + s.cls + '" d="' + up.join(' ') + '"/>';
    });
    var ticks = proTicks(sl).map(function (t) {
      return '<text class="v22-tick" x="' + px(t.f) + '" y="' + (h - 3) + '" text-anchor="middle">' + t.t + '</text>';
    }).join('');
    return '<svg class="res__svg v22-svg" viewBox="0 0 ' + PW + ' ' + h + '" preserveAspectRatio="none"' +
      ' role="img" aria-label="' + esc22(opts.title) + '">' + grid + bands + lines +
      '<line class="v22-axis" x1="' + PPL + '" x2="' + (PW - PPR) + '" y1="' + y(0) + '" y2="' + y(0) + '"/>' +
      ticks + '</svg>';
  }

  /* THE NET PANEL. One series, one zero line, and the two sides of it filled
     differently: above is what the site takes from the grid, below is what it
     gives back. The zero line is the reading of this view, so it is drawn as an
     axis rather than as one more grid line. */
  function netSvg(sl, opts) {
    var h = opts.h, hi = opts.hi, lo = opts.lo;
    var span = (hi - lo) || 1;
    var y = function (v) { return (h - PPB - ((v - lo) / span) * (h - PPT - PPB)).toFixed(1); };
    var vals = sl.series.net, n = sl.n, i;
    var hiv = sl.netHi || vals, lov = sl.netLo || vals;
    var zero = y(0);
    /* zero is drawn separately below, as an axis rather than a grid line, so
       the axis helper is told to label it but not to rule it */
    var grid = yAxisHtml(niceTicks(lo, hi, 3), y, { h: h, skipZero: true });
    var up = [], imp = [], exp = [];
    for (i = 0; i < n; i++) up.push((i ? 'L' : 'M') + px(i / (n - 1)) + ' ' + y(vals[i]));
    for (i = 0; i < n; i++) imp.push((i ? 'L' : 'M') + px(i / (n - 1)) + ' ' + y(Math.max(0, hiv[i])));
    for (i = n - 1; i >= 0; i--) imp.push('L' + px(i / (n - 1)) + ' ' + zero);
    for (i = 0; i < n; i++) exp.push((i ? 'L' : 'M') + px(i / (n - 1)) + ' ' + y(Math.min(0, lov[i])));
    for (i = n - 1; i >= 0; i--) exp.push('L' + px(i / (n - 1)) + ' ' + zero);
    var ticks = proTicks(sl).map(function (t) {
      return '<text class="v22-tick" x="' + px(t.f) + '" y="' + (h - 3) + '" text-anchor="middle">' + t.t + '</text>';
    }).join('');
    return '<svg class="res__svg v22-svg" viewBox="0 0 ' + PW + ' ' + h + '" preserveAspectRatio="none"' +
      ' role="img" aria-label="Net load: import above the line, export below it">' + grid +
      '<path class="v22-fill v22-fill--import" d="' + imp.join(' ') + ' Z"/>' +
      '<path class="v22-fill v22-fill--export" d="' + exp.join(' ') + ' Z"/>' +
      '<path class="v22-line v22-line--net" d="' + up.join(' ') + '"/>' +
      '<line class="v22-zero" x1="' + PPL + '" x2="' + (PW - PPR) + '" y1="' + zero + '" y2="' + zero + '"/>' +
      '<text class="v22-zerolabel" x="' + (PPL + 3) + '" y="' + (Number(zero) - 3).toFixed(1) + '">import</text>' +
      '<text class="v22-zerolabel" x="' + (PPL + 3) + '" y="' + (Number(zero) + 9).toFixed(1) + '">export</text>' +
      ticks + '</svg>';
  }


  /* ------------------------------------------------------ the sums --------- */

  /* Everything below is in kWh. The raw series are kW at a quarter hour, so a
     sample is a quarter of an hour of that power: sum, divide by four. */
  function totSums(state, win) {
    var w = win || totWin(state);
    var i0 = Math.max(0, Math.round(w.d0 * PER_DAY));
    var i1 = Math.min(PRO.n, Math.max(i0 + 1, Math.round(w.d1 * PER_DAY)));
    var t = { base: 0, cooking: 0, ev: 0, heat: 0, airco: 0, solar: 0, imp: 0, exp: 0 };
    for (var i = i0; i < i1; i++) {
      t.base += PRO.series.base[i]; t.cooking += PRO.series.cooking[i];
      t.ev += PRO.series.ev[i]; t.heat += PRO.series.heat[i];
      t.airco += PRO.series.airco[i]; t.solar += PRO.series.solar[i];
      var n = PRO.series.net[i];
      if (n >= 0) t.imp += n; else t.exp += -n;
    }
    for (var k in t) t[k] = t[k] / 4;
    t.demand = t.base + t.cooking + t.ev + t.heat + t.airco;
    /* SELF IS DERIVED, NOT COUNTED SEPARATELY. Made here and not sent away is
       exactly what was used here, and taking it as solar minus export makes the
       two bars add up to demand and to production by construction - a legend
       that adds to 99 % is worse than no legend. */
    t.self = Math.max(0, t.solar - t.exp);
    t.hours = (i1 - i0) / 4;
    return t;
  }

  /* the filler layer, built on top of the real sums so it moves with them */
  function totFill(t) {
    var f = {};
    f.elecHeat = t.heat;                              /* real */
    f.ambient = t.heat * (FILL.cop - 1);
    f.gasHeat = t.heat * FILL.gasPerHeatKwh;
    f.source = t.heat * FILL.cop + f.gasHeat;         /* everything entering the building */
    f.losses = f.source * FILL.lossShare;
    f.hotWater = Math.min(FILL.hotWaterPerH * t.hours, Math.max(0, f.source - f.losses));
    f.spaceHeat = Math.max(0, f.source - f.losses - f.hotWater);
    f.gasImport = f.gasHeat + FILL.gasOtherPerH * t.hours;
    f.diesel = FILL.dieselPerH * t.hours;
    return f;
  }

  /* ------------------------------------------------ the four pictures ------ */
  /* A picture is two bars; a bar is a title and a list of parts. `fill: true`
     on a part means the number is invented, which the legend prints and the
     note under the chart repeats. */
  function totSpec(state) {
    var t = totSums(state);
    var f = totFill(t);
    if (state.carrier === 'heat') {
      return { note: 'Heat is filler: the workbook carries the electricity for the heat pump and nothing else about heat.',
        bars: [
          { title: 'Consumption', parts: [
            { cls: 'heat', label: 'Space heating', v: f.spaceHeat, fill: true },
            { cls: 'water', label: 'Hot water', v: f.hotWater, fill: true },
            { cls: 'loss', label: 'Gas losses', v: f.losses, fill: true },
          ] },
          { title: 'Source', parts: [
            { cls: 'gas', label: 'Gas', v: f.gasHeat, fill: true },
            { cls: 'ev', label: 'Electricity for heat pump', v: f.elecHeat },
            { cls: 'ambient', label: 'Ambient heat', v: f.ambient, fill: true },
          ] },
        ] };
    }
    if (state.carrier === 'all') {
      return { note: 'Gas and fuel are filler: the workbook is an electricity model. Only the two electricity rows are measured.',
        bars: [
          { title: 'Import', parts: [
            { cls: 'import', label: 'Electricity import', v: t.imp },
            { cls: 'gas', label: 'Gas import', v: f.gasImport, fill: true },
            { cls: 'fuel', label: 'Diesel & petrol import', v: f.diesel, fill: true },
          ] },
          { title: 'Export', parts: [
            { cls: 'export', label: 'Electricity export', v: t.exp },
          ] },
        ] };
    }
    if (state.view === 'devices') {
      return { bars: [
        { title: 'Consumption', parts: SERIES.map(function (x) {
          return { cls: x.cls, label: PRO.labels[x.key], v: t[x.key] };
        }) },
        { title: 'Production', parts: [
          { cls: 'solar', label: PRO.labels.solar, v: t.solar },
        ] },
      ] };
    }
    return { bars: [
      { title: 'Consumption', parts: [
        { cls: 'solar', label: 'Locally generated', v: t.self },
        { cls: 'import', label: 'External sources', v: t.imp },
      ] },
      { title: 'Production', parts: [
        { cls: 'solar', label: 'Locally used', v: t.self },
        { cls: 'export', label: 'Returned to the grid', v: t.exp },
      ] },
    ] };
  }

  /* ------------------------------------------------------ the unit --------- */
  /* kWh, MWh or GWh, chosen from the bigger of the two bars so both are read on
     one scale. The heading takes that unit; the legend takes the step below it,
     because a year of parts printed in GWh is four zeros and no information. */
  var UNIT_STEPS = [{ u: 'kWh', d: 1 }, { u: 'MWh', d: 1e3 }, { u: 'GWh', d: 1e6 }];
  function unitFor(v) {
    var i = 0;
    while (i < UNIT_STEPS.length - 1 && Math.abs(v) >= UNIT_STEPS[i + 1].d) i++;
    return UNIT_STEPS[i];
  }
  function totUnits(max) {
    var head = unitFor(max);
    var idx = UNIT_STEPS.indexOf(head);
    return { head: head, leg: UNIT_STEPS[Math.max(0, idx - 1)] };
  }


  /* ==========================================================================
     FLOWS, as a Sankey (owner, 19 August). Totals says how much of each thing
     there was; Flows says where it CAME FROM and where it WENT, which is the
     one question a stacked bar cannot answer - a bar has no other end.

     Four sources on the left, two sinks on the right, and the ribbon between
     them carries its width all the way across. Own generation is the only
     source that splits: most of it is used here and the rest is exported, and
     that thin strand crossing the whole picture downwards is the single most
     informative shape in the chart.

     IT IS ALWAYS THE WHOLE YEAR. The catalogue gives Flows no period at all
     (PARAM_RULES: period null), so there is no cell to choose one with and the
     Sankey sums the entire run. That is the catalogue's rule, not a shortcut -
     if the owner wants Flows over a week, the period rule is what changes.

     THE ENERGY BALANCES BY CONSTRUCTION. The sinks are built out of the same
     four sources, so the two columns are the same height and no ribbon is
     dropped or invented on the way across:
       sources  own generation + electricity import + gas + fuel
       sinks    consumption (everything not exported) + electricity export
     ========================================================================== */

  var FLOW_WIN = { d0: 0, d1: 365 };

  function isFlows(state) { return state.nchart === 'flows'; }

  function flowSpec(state) {
    var t = totSums(state, FLOW_WIN);
    var f = totFill(t);
    var use = t.self + t.imp + f.gasImport + f.diesel;
    var src = [
      { id: 'own', label: 'Own generation', v: t.solar, cls: 'solar' },
      { id: 'ie', label: 'Electricity import', v: t.imp, cls: 'import' },
      { id: 'gas', label: 'Gas import', v: f.gasImport, cls: 'gas', fill: true },
      { id: 'fuel', label: 'Fuel import', v: f.diesel, cls: 'fuel', fill: true },
    ];
    var dst = [
      { id: 'use', label: 'Consumption', v: use, cls: 'use' },
      { id: 'ee', label: 'Electricity export', v: t.exp, cls: 'export' },
    ];
    /* Ordered source-first, then by target: that keeps every ribbon but one
       from crossing, and leaves the export strand as the only crossing in the
       picture - which is exactly the thing worth noticing. */
    var links = [
      { from: 'own', to: 'use', v: t.self, cls: 'solar' },
      { from: 'own', to: 'ee', v: t.exp, cls: 'solar' },
      { from: 'ie', to: 'use', v: t.imp, cls: 'import' },
      { from: 'gas', to: 'use', v: f.gasImport, cls: 'gas', fill: true },
      { from: 'fuel', to: 'use', v: f.diesel, cls: 'fuel', fill: true },
    ];
    return { src: src, dst: dst, links: links, total: t.solar + t.imp + f.gasImport + f.diesel };
  }

  /* ---- the layout ---------------------------------------------------------
     Two columns of nodes, stacked in the order given, with a fixed gap between
     them. Everything is in the same 400-wide viewBox the rest of the column
     uses, so the Sankey sits on the same grid as every other picture here. */
  var SK = { w: 400, nodeW: 7, gap: 9, padT: 4, padB: 4 };

  function flowLayout(spec, h) {
    var nSrcGaps = (spec.src.length - 1) * SK.gap;
    var nDstGaps = (spec.dst.length - 1) * SK.gap;
    var usable = h - SK.padT - SK.padB;
    /* one scale for both columns, taken from the side that has the most gaps to
       pay for - otherwise the two columns would not be the same height and the
       balance the chart exists to show would be a lie of a few pixels */
    var scale = (usable - Math.max(nSrcGaps, nDstGaps)) / Math.max(1, spec.total);
    var place = function (list, x) {
      var gaps = (list.length - 1) * SK.gap;
      var used = spec.total * scale + gaps;
      var y = SK.padT + (usable - used) / 2;
      var by = {};
      list.forEach(function (n) {
        var nh = Math.max(1, n.v * scale);
        by[n.id] = { x: x, y: y, h: nh, node: n, offIn: 0, offOut: 0 };
        y += nh + SK.gap;
      });
      return by;
    };
    return {
      scale: scale,
      left: place(spec.src, 0),
      right: place(spec.dst, SK.w - SK.nodeW),
    };
  }

  /* one ribbon: two horizontal edges joined by a pair of mirrored cubics */
  function ribbon(x0, y0, x1, y1, th0, th1) {
    var xm = (x0 + x1) / 2;
    return 'M' + x0.toFixed(2) + ',' + y0.toFixed(2) +
      'C' + xm.toFixed(2) + ',' + y0.toFixed(2) + ' ' + xm.toFixed(2) + ',' + y1.toFixed(2) +
      ' ' + x1.toFixed(2) + ',' + y1.toFixed(2) +
      'L' + x1.toFixed(2) + ',' + (y1 + th1).toFixed(2) +
      'C' + xm.toFixed(2) + ',' + (y1 + th1).toFixed(2) + ' ' + xm.toFixed(2) + ',' + (y0 + th0).toFixed(2) +
      ' ' + x0.toFixed(2) + ',' + (y0 + th0).toFixed(2) + 'Z';
  }


  /* ==========================================================================
     GRID, as a load duration curve (owner, 19 August). Profiles says WHEN the
     net load was what it was; the duration curve throws the clock away and
     sorts every quarter hour from the heaviest import to the heaviest export.
     What that buys is the one question a connection is sized by: not "how high
     did it get" but "how LONG was it high" - and the answer is a shape you can
     read against the two lines the connection actually imposes.

     The x axis is the share of the period, not time. A curve that clings to the
     import line for the first few per cent and then falls away is a site that
     is near its limit for a handful of hours a year; the same peak with a flat
     shoulder is a site that needs a bigger connection.

     THE TWO LIMITS ARE FILLER, and they are the only invented numbers here.
     The workbook carries no contracted capacity, so they are constants - and
     they are deliberately set just BELOW the measured peaks (import 1 875 kW,
     export 579 kW) rather than just above. Above them, the curve never touches
     either line, "time over the limit" is 0,00 % in every period, and the two
     lines are decoration. Below them, the chart does the job it exists for:
     you see the curve poke over the line, and you see for how long. The moment
     a real contracted capacity arrives these two numbers are the only thing
     that has to change.

     They are CONSTANTS on purpose: a connection is a contract, not a
     measurement, so they do not move when the period does - which is what
     makes a summer week visibly far from the limit and a winter morning not.
     ========================================================================== */

  var GRID_LIMIT = { imp: 1750, exp: 500 };     /* kW, FILLER - see above */

  function isGrid(state) { return state.nchart === 'grid'; }

  /* ---- THE TWO MODES THAT HAVE NOTHING TO SHOW YET (owner, 19 August) -------
     Financial and Sustainability have no charts drawn for them: every one of
     their entries would fall through to the model's stand-in, which in a
     variant whose whole point is real data would be a lie by omission.

     They stay in the panel rather than leaving it. A mode that vanishes is a
     mode a reader stops looking for, and these two are coming; a mode that is
     visible and says "Not available" is a promise with a date missing. The
     tile takes the disabled state the cells already use elsewhere in this
     column - dimmed, not focusable as a choice, and carrying its reason. */
  var MODE_OFF = { money: 1, green: 1 };
  function modeAvailable(id) { return !MODE_OFF[id]; }

  /* ---- THE COLUMN FILLS THE WINDOW (owner, 19 August) ----------------------
     Until now every graph in this lab had a height baked into its viewBox, and
     the column ended wherever the content ended. Here the panel is as tall as
     the window and the GRAPHS take up the slack, so a bigger screen buys a
     bigger picture rather than more white space under it.

     Only the charts that are a picture of something continuous grow: Profiles,
     Flows and Grid. Totals is a pair of bars whose length carries the reading
     and whose height carries nothing - stretching it would say something that
     is not true.

     `growUnits` is extra viewBox height, in the 400-wide units the drawings are
     built in, distributed across whatever graphs the current chart has in
     proportion to the heights they would otherwise have had. One number, so the
     ratio between the consumption panel and the production panel under it is
     the one the design chose, at any window size. */
  var growUnits = 0;
  function growable(state) {
    return !!PRO && (isFlows(state) || isGrid(state) || !!proLayout(state));
  }
  function baseHeights(state) {
    if (!PRO) return null;
    if (isFlows(state)) return { flow: 250 };
    if (isGrid(state)) return { grid: 210 };
    var lay = proLayout(state);
    if (!lay) return null;
    if (lay === 'net') return { net: PANEL_H.net.net };
    if (lay === 'full') return { dem: PANEL_H.full.dem, sol: PANEL_H.full.sol, net: PANEL_H.full.net };
    return { dem: PANEL_H.split.dem, sol: PANEL_H.split.sol };
  }
  /* HOW TALL A GRAPH MAY GET (owner, 20 August, tightening the caps of 21).
     Every drawing here is built on a 400-wide viewBox, so a viewBox height of
     400 would be one to one. Variant 21 allowed exactly that, and one to one
     is already too tall: a curve read across a square frame stops being a
     curve and starts being a cliff, and the eye reads the steepness rather
     than the shape. THREE TO FOUR is the ceiling now - 300 on a 400-wide
     frame. The Sankey keeps an exception, but it comes down from two to one
     to ONE TO ONE: its ribbons stack vertically and it does need more room
     than a curve, but at two to one the picture was a strip rather than a
     diagram.

     When every graph on a chart has hit its cap there is nothing left to give
     the slack to, so the column stops claiming the whole window and ends where
     its content ends instead. See the trim at the foot of fitCharts. */
  var H_CAP = { dem: 300, sol: 300, net: 300, grid: 300, flow: 400 };

  function heightsFor(state) {
    var b = baseHeights(state);
    if (!b) return null;
    var total = 0, k;
    for (k in b) total += b[k];
    var f = Math.max(1, (total + growUnits) / Math.max(1, total));
    var out = {}, capped = true;
    for (k in b) {
      var want = Math.max(40, Math.round(b[k] * f));
      var cap = H_CAP[k] || 400;
      out[k] = Math.min(cap, want);
      if (out[k] < cap) capped = false;
    }
    out.__capped = capped;
    return out;
  }
  /* THE POINT BEYOND WHICH GROWING CHANGES NOTHING. Without this the loop can
     wind growUnits up to any number while the caps quietly swallow it, and then
     it cannot come back down: a window too short for the capped picture would
     have the loop shaving 70 units a pass off a value in the thousands and
     never reaching the cap again. Bounded, one pass shrinks what one pass
     grew. */
  function maxGrowFor(state) {
    var b = baseHeights(state);
    if (!b) return 0;
    var total = 0, fmax = 1, k;
    for (k in b) {
      total += b[k];
      fmax = Math.max(fmax, (H_CAP[k] || 400) / Math.max(1, b[k]));
    }
    return Math.max(0, total * (fmax - 1));
  }
  /* the mounted instance registers its reset here, so a period change from the
     panel can clear a share zoom that belongs to a curve about to be replaced */
  var resetGridZoom = function () {};

  /* ---- GRID'S PERIODS ARE FILTERS, NOT WINDOWS (owner, 19 August) ----------
     Everywhere else in this lab a period is a slice of the year: a start day
     and an end day. Grid's three are not. Two of them CUT the year in two and
     draw both halves against each other, which is a thing a duration curve can
     do and a profile cannot - the curves have no time axis to disagree about,
     so two of them share one frame honestly.

       Year                one curve, all 35 040 quarter hours
       Daytime/Nighttime   two curves, split at 07:00 and 23:00
       Week/Weekend        two curves, Monday-Friday against Saturday-Sunday

     The two boundaries are the Dutch dual-tariff ones, which is why they are
     these and not some other pair: the normal tariff runs 07:00-23:00 on
     weekdays and the low tariff covers the nights and the whole weekend. The
     two splits are therefore the two halves of one real question.

     Both halves always cover the WHOLE year, so the model's own period stays
     on 'year' underneath and nothing downstream has to learn a new kind of
     value. */
  var GRID_PERIODS = [
    { id: 'year', label: 'Year', icon: 'cal-year' },
    { id: 'daynight', label: 'Daytime/Nighttime', icon: 'sun-arc' },
    { id: 'weekweekend', label: 'Week/Weekend', icon: 'weekend' },
  ];
  var GRID_PERIOD_BY = {};
  GRID_PERIODS.forEach(function (o) { GRID_PERIOD_BY[o.id] = o; });
  function gridPeriodPatch(optId) {
    return { nperiod: GRID_PERIOD_BY[optId] ? optId : 'year', period: 'year' };
  }

  /* 1 January 2025 is a Wednesday, so Monday is 0 at (day + 2) % 7 */
  function dowOf(day) { return (day + 2) % 7; }

  /* THE SORTED SERIES, CACHED. A curve is 35 040 quarter hours sorted, and the
     sort depends on nothing but which half of the year it is - not on the zoom,
     not on the pointer. Sorting it again on every repaint of a drag would be
     the one genuinely slow thing in this column, so each curve is built once
     and kept. */
  var gridCache = {};
  function sortedNet(key, keep) {
    if (gridCache[key]) return gridCache[key];
    var out = [];
    for (var i = 0; i < PRO.n; i++) {
      if (keep(Math.floor(i / PER_DAY), (i % PER_DAY) / 4)) out.push(PRO.series.net[i]);
    }
    out.sort(function (a, b) { return b - a; });
    gridCache[key] = out;
    return out;
  }
  function gridCurves(state) {
    var id = GRID_PERIOD_BY[state.nperiod] ? state.nperiod : 'year';
    if (id === 'daynight') {
      return [
        { id: 'day', label: 'Daytime', cls: 'a',
          vals: sortedNet('day', function (d, h) { return h >= 7 && h < 23; }) },
        { id: 'night', label: 'Nighttime', cls: 'b',
          vals: sortedNet('night', function (d, h) { return h < 7 || h >= 23; }) },
      ];
    }
    if (id === 'weekweekend') {
      return [
        { id: 'week', label: 'Week', cls: 'a',
          vals: sortedNet('week', function (d) { return dowOf(d) <= 4; }) },
        { id: 'weekend', label: 'Weekend', cls: 'b',
          vals: sortedNet('weekend', function (d) { return dowOf(d) >= 5; }) },
      ];
    }
    return [{ id: 'year', label: 'Whole year', cls: 'solo',
      vals: sortedNet('year', function () { return true; }) }];
  }
  function curvePeaks(vals) {
    return { imp: Math.max(0, vals[0]), exp: Math.max(0, -vals[vals.length - 1]) };
  }
  /* THE X AXIS IS HOURS (owner, 19 August). A share reads the same for a curve
     of 5 840 hours and one of 2 920, which is exactly the thing the split is
     asking about - so the axis counts hours and the shorter curve simply STOPS
     earlier. That the nighttime curve ends a third of the way across is not a
     drawing artefact; it is the answer to "how much of the year is night". */
  function curveHours(c) { return c.vals.length / 4; }
  function curvesMaxHours(curves) {
    return Math.max.apply(null, curves.map(curveHours));
  }
  /* the value of a curve at an hour, or null once the curve has run out */
  function curveAtHour(vals, h) {
    var i = Math.round(h * 4);
    if (i < 0 || i > vals.length - 1) return null;
    return vals[i];
  }

  /* THE TWO PEAKS, EVERYWHERE (owner, 19 August). They started as Grid's own
     key figures; the owner wants them on every chart that shows key figures at
     all, so they are computed here rather than inside the duration curve.

     A single O(n) pass and no sort: this runs on every repaint of every chart
     now, and ordering 35 040 quarter hours to read two numbers off the ends
     would be work for nothing. */
  function peaksIn(win) {
    var i0 = Math.max(0, Math.round(win.d0 * PER_DAY));
    var i1 = Math.min(PRO.n, Math.max(i0 + 1, Math.round(win.d1 * PER_DAY)));
    var mx = 0, mn = 0;
    for (var i = i0; i < i1; i++) {
      var v = PRO.series.net[i];
      if (v > mx) mx = v;
      if (v < mn) mn = v;
    }
    return { imp: mx, exp: -mn };
  }
  /* WHICH WINDOW A CHART'S KEY FIGURES ARE ABOUT. Flows has no period at all,
     so its peaks are the year's; everything else follows the period cell,
     through the same helper the Totals bars use. */
  function kfWin(state) { return isFlows(state) ? FLOW_WIN : totWin(state); }


  function esc22(t) { return LAB.esc(String(t == null ? '' : t)); }

  /* THE SIX CHARTS THIS VARIANT DROPS (owner, 17 August). Dropped here rather
     than in variants/chartset.js: 7 to 14 are the record of what was proposed
     and have to keep showing it. Nine charts are left. */
  var DROPPED = {
    storage: 1, gta: 1, guideline: 1, 'guideline-co': 1, simultaneity: 1, summary: 1,
  };

  /* THE THREE VIEWS ARE BACK (owner, 19 August, reversing the merge of the
     morning). Import/Export is a view of its own again, and Consumption/
     Production keeps its own name. What survives the reversal is the net-load
     panel under Live: that was a separate request and was not asked back. */
  function viewsIn(chartId) { return CS.viewsFor(chartId); }
  function viewIn(chartId, id) { return CS.viewById(chartId, id); }
  function chartsIn(mode) {
    return CS.chartsFor(mode).filter(function (c) { return !DROPPED[c.id]; });
  }
  function firstChartIn(mode) {
    var list = chartsIn(mode);
    return list.length ? list[0].id : CS.firstFor(mode);
  }

  /* which key on the state a dimension reads and writes. Two of them are the
     variant's own — `nchart` out of the catalogue's fifteen, `nperiod` out of
     the eleven period options — because the model knows nine charts and four
     periods and would reset anything else. */
  function keyOf(dim) {
    if (dim === 'chart') return 'nchart';
    if (dim === 'period') return 'nperiod';
    return dim;
  }

  /* THE CHART PANEL OF VARIANT 10 is variant 7's: what this mode has, and
     nothing else. What variant 7's footnote used to say — that there are more
     charts elsewhere — is now said by the gallery at the top of Search, which
     shows every one of them. The View panel offers the views of the chart you
     are on, and is never opened for a chart without any. */
  function optionsOf(dim, state) {
    if (dim === 'mode') return CS.MODES;
    if (dim === 'chart') return chartsIn(state.mode);
    if (dim === 'view') return viewsIn(state.nchart);
    /* THE PERIOD IS THE VIEW'S: Live has a week and a day, Import/Export and
       Consumption/Production have nine, everything else has the model's four. */
    if (isGrid(state) && dim === 'period') return GRID_PERIODS;
    if (isTotals(state) && dim === 'period') return TOT_PERIODS;
    if (dim === 'period') return CS.periodOptions(state.nchart, state.view);
    /* the other two: everything this chart allows — the whole list, a subset
       (Storage: electricity and heat), or the single value it is locked to */
    return CS.paramOptions(dim, state.nchart, LAB.param(dim).options);
  }
  function optOf(dim, id, state) {
    if (dim === 'chart') return CS.byId(id) || CS.byId(CS.firstFor(state.mode));
    if (dim === 'mode') return CS.modeById(id);
    if (dim === 'view') return viewIn(state.nchart, id);
    if (dim === 'period') {
      /* Totals stands on its own seven; `nperiod` is this variant's key and
         survives reconcile, so the option is read straight off it. */
      if (isGrid(state)) return GRID_PERIOD_BY[state.nperiod] || GRID_PERIOD_BY.year;
      if (isTotals(state) && TOT_PERIOD_BY[state.nperiod]) return TOT_PERIOD_BY[state.nperiod];
      /* the option the state is standing on — or, for a window the reader
         dragged out themselves, a stand-in that says exactly that */
      var pid = CS.periodIdOf(state, state.nchart, state.view);
      if (pid) return CS.periodById(pid);
      /* not one of the options: a range the reader dragged out themselves, or
         the whole year seen from a view that has no year (Live) */
      return {
        id: 'custom', icon: 'cal-year',
        label: LAB.windowLabel(state.win || LAB.winOf(state)).replace(/^over /, ''),
      };
    }
    var list = LAB.param(dim).options;
    for (var i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return list[0];
  }
  /* The patch a chosen option turns into. Mode, chart, view and now the three
     parameters move together, so none of them is ever written on its own:
       - a chart brings the base that keeps the model's mode/chart agreeing,
         the view it should be left on, and whatever its rules do to the
         carrier, the period and the resolution;
       - a mode keeps the chart when the new mode also has it and otherwise
         takes that mode's first — and then the same follows.

     A parameter the new chart does not show is NOT written. It keeps whatever
     it held, out of sight, and is still there when a chart that shows it comes
     back. Only what the reader can see is allowed to move. */
  /* The period that survives a chart or a view change: the same option if the
     new set has it, otherwise that set's first. Leaving Live for Import/Export
     turns "Week" into "Year", because Live's week is not one of the nine. */
  /* the same shape as CS.periodPatch, on this variant's own seven */
  function totPeriodPatch(optId) {
    var o = TOT_PERIOD_BY[optId] || TOT_PERIOD_BY.year;
    if (o.preset) return { nperiod: o.id, period: o.preset };
    return { nperiod: o.id, win: { d0: o.win.d0, d1: o.win.d1 } };
  }
  function withPeriod(patch, state) {
    if (!CS.paramApplies('period', patch.nchart)) return patch;
    /* ARRIVING ON TOTALS, or leaving it: the two lists are not the same, so a
       period that does not exist on the other side falls back to the year
       rather than being carried across as a value nothing can name. */
    if (patch.nchart === 'grid') {
      return Object.assign(patch, gridPeriodPatch(
        GRID_PERIOD_BY[state.nperiod] ? state.nperiod : 'year'));
    }
    if (state.nchart === 'grid' && !CS.periodById(state.nperiod)) {
      return Object.assign(patch, CS.periodPatch('year'));
    }
    if (patch.nchart === 'totals') {
      return Object.assign(patch, totPeriodPatch(TOT_PERIOD_BY[state.nperiod] ? state.nperiod : 'year'));
    }
    if (state.nchart === 'totals' && !CS.periodById(state.nperiod)) {
      return Object.assign(patch, CS.periodPatch('year'));
    }
    var set = CS.periodSetFor(patch.nchart, patch.view);
    var cur = CS.periodIdOf(state, state.nchart, state.view);
    var want = cur && set.indexOf(cur) >= 0 ? cur : set[0];
    return Object.assign(patch, CS.periodPatch(want));
  }
  function withDeps(patch, state) {
    patch.view = CS.viewFor(patch.nchart, state.view);
    ['carrier'].forEach(function (d) {
      var v = CS.paramValueFor(d, patch.nchart, state[d]);
      if (v !== null && v !== state[d]) patch[d] = v;
    });
    return withPeriod(patch, state);
  }
  function patchOf(dim, optId, state) {
    if (dim === 'chart') return withDeps(CS.patchFor(optId, state.mode), state);
    if (dim === 'mode') {
      /* nothing can put the state on a mode with nothing to show, by any path */
      if (!modeAvailable(optId)) return {};
      /* CS.patchForMode would keep the chart when the new mode has it and
         otherwise take that mode's first - which could be one of the six this
         variant dropped. Resolved here instead. */
      var keep = state.nchart && CS.allowed(state.nchart, optId) && !DROPPED[state.nchart];
      return withDeps(CS.patchFor(keep ? state.nchart : firstChartIn(optId), optId), state);
    }
    /* a view can change which periods exist, so it never travels alone either */
    if (dim === 'view') return withPeriod({ nchart: state.nchart, view: optId }, state);
    if (dim === 'period' && isGrid(state)) { resetGridZoom(); return gridPeriodPatch(optId); }
    if (dim === 'period' && isTotals(state)) return totPeriodPatch(optId);
    if (dim === 'period') return CS.periodPatch(optId);
    var p = {};
    p[dim] = optId;
    return p;
  }
  function sameSel(a, b) {
    for (var i = 0; i < SEL_KEYS.length; i++) if (a[SEL_KEYS[i]] !== b[SEL_KEYS[i]]) return false;
    /* the window is an object, so it is compared by what it says, not by which
       object it is — a dragged range must not read as a change for ever */
    var aw = a.win, bw = b.win;
    if (!aw !== !bw) return false;
    if (aw && bw && (Math.abs(aw.d0 - bw.d0) > 1e-6 || Math.abs(aw.d1 - bw.d1) > 1e-6)) return false;
    return true;
  }

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v22'] = {
    mount: function (root, ctx) {
      var esc = LAB.esc;

      /* Presentation field, set before anything subscribes: the counter-
         proposal gives the chart the tall half of the card (about 45 of 100
         panel-width units — 200 on a 400 viewBox is that ratio).

         The same first write puts a catalogue chart on the state. The lab's
         default (`profiles`) happens to be a catalogue id too, but a card that
         was left on a chart of another mode — or on nothing at all, the first
         time — has to land somewhere legal, so it is resolved here rather than
         assumed. */
      var startChart = CS.byId(ctx.state.nchart) && CS.allowed(ctx.state.nchart, ctx.state.mode) &&
        !DROPPED[ctx.state.nchart]
        ? ctx.state.nchart
        : firstChartIn(ctx.state.mode);
      ctx.set(Object.assign({ chartH: 200 },
        withDeps(CS.patchFor(startChart, ctx.state.mode), ctx.state)));

      var committed = ctx.state;   // the last COMMITTED selection (a copy)
      var openDim = null;          // 'mode'|'chart'|'period'|'carrier'|'resolution'|'search'|null
      var trigger = null;          // {kind:'cell'|'token', dim} — where focus returns
      var infoOpen = false;
      var gmode = 'read';            // 'read' | 'zoom' | 'pan' - what the reader picked

      /* WHAT THE POINTER MAY DO, and where. Zoom and pan both move a window
         through the model year; Live's periods are a week and a day and there
         is no year behind them, so on Live there is nothing for either gesture
         to move and the two buttons are not drawn. This is the same test the
         time bar already uses - "wherever a year exists" - so the bar and the
         two tools appear and disappear together, which is one rule to hold
         rather than two. Read is always there.

         `gmode` is what the reader last chose and is kept across views on
         purpose: leaving Live puts your zoom back. `curMode()` is what is
         actually in force now, and every test below asks that one. */
      /* Totals is not a picture you can move through: it is a period summed
         into two bars, and the seven periods are the only windows it offers.
         So no zoom, no pan, and no time bar either - dragging one would make a
         range none of the seven can name. */
      /* GRID ZOOMS AND PANS ITS OWN AXIS. Everywhere else the two gestures move
         a window through the year, which is what showNav tests for. On the
         duration curve they move a window through the SHARE - a different axis
         and a different piece of state - so Grid answers yes on its own terms. */
      function canZoomPan(state) { return isGrid(state) || (!isTotals(state) && showNav(state)); }
      function gmodesIn(state) {
        return canZoomPan(state) ? GMODES : GMODES.filter(function (m) { return m.id === 'read'; });
      }
      function curMode() {
        if (!canDrive(ctx.state)) return 'read';
        return canZoomPan(ctx.state) ? gmode : 'read';
      }
      var exportOpen = false;        // the export menu, on Profiles only
      var exportDone = '';           // which stub was pressed, for the note
      var calcNote = 'rest';       // 'rest' | 'stale' | 'flash'
      var calcTimer = 0;
      var searchQ = '';
      var searchHi = 0;
      var searchItems = [];
      var fitFrom = 0;             // the fit step that worked last time

      /* ------------------------------------------------------------ shell -- */

      /* Built once and never rebuilt: the row is the same seven cells whatever
         chart is showing. Only what is inside them changes. */
      function cellsHtml(dims) {
        return dims.map(function (d) {
          return '<button type="button" class="v22-cell" data-dim="' + d + '"' +
            ' aria-haspopup="true" aria-expanded="false" tabindex="-1">' +
            '<span class="v22-cell__ic"></span><span class="v22-cell__word"></span></button>';
        }).join('') +
          '<button type="button" class="v22-cell v22-cell--search" data-dim="search"' +
          ' aria-haspopup="true" aria-expanded="false" tabindex="-1"' +
          ' aria-label="Search everything (Ctrl+K)">' +
          '<span class="v22-cell__ic">' + LAB.icon('search', 20) + '</span>' +
          '<span class="v22-cell__word">Search</span></button>';
      }

      /* CHANGE 1: no .v?-brand block here — the column opens on the bar. */
      root.innerHTML =
        '<div class="v22-top">' +
        '<div class="v22-bar" role="toolbar" aria-label="Current selection — one cell per dimension">' +
        cellsHtml(DIM_ORDER) + '</div>' +
        '<div class="v22-panelbox" hidden></div>' +
        '<p class="v22-sent"></p>' +
        '</div>' +
        '<button type="button" class="v22-calc">' +
        '<span class="v22-calc__ic" aria-hidden="true">' + LAB.icon('play', 18) + '</span>' +
        '<span class="v22-calc__label">Calculate year</span>' +
        '<span class="v22-calc__note" aria-live="polite"></span></button>' +
        '<div class="v22-result"></div>';

      var barEl = root.querySelector('.v22-bar');
      var panelHost = root.querySelector('.v22-panelbox');
      var sentEl = root.querySelector('.v22-sent');
      var calcNoteEl = root.querySelector('.v22-calc__note');
      var resEl = root.querySelector('.v22-result');

      /* ------------------------------------------------------------ chrome -- */

      function setRoving(cell) {
        [].forEach.call(barEl.querySelectorAll('.v22-cell'), function (c) {
          c.tabIndex = c === cell ? 0 : -1;
        });
      }

      function syncBar(state) {
        var chartLabel = optOf('chart', state.nchart, state).label;
        DIM_ORDER.forEach(function (d) {
          var cell = barEl.querySelector('.v22-cell[data-dim="' + d + '"]');
          var how = stateOf(d, state);
          var o = how === 'off' ? null : optOf(d, state[keyOf(d)], state);
          /* THE CHANGE OF VARIANT 6: the icon follows the value, the word does
             not. It is written on every sync rather than at build time so that
             a cell rebuilt on a theme switch still gets it. */
          cell.querySelector('.v22-cell__word').textContent = DIM[d].word;
          cell.dataset.how = how;
          cell.setAttribute('aria-expanded', String(openDim === d));
          cell.classList.toggle('is-open', openDim === d);

          if (how === 'off') {
            /* NO ICON. The word holds the place so the row keeps its shape;
               there is no value to draw, so nothing is drawn. */
            cell.querySelector('.v22-cell__ic').innerHTML = '';
            cell.setAttribute('aria-disabled', 'true');
            cell.removeAttribute('aria-haspopup');
            cell.setAttribute('aria-label', DIM[d].word + ': does not apply to ' + chartLabel);
            LAB.tip.attach(cell, DIM[d].word + ' — does not apply to ' + chartLabel);
            return;
          }

          cell.querySelector('.v22-cell__ic').innerHTML = icon15(o.icon, 20);
          /* THE LOCK. A locked cell still reports its value and still takes
             focus — what it does not do is open. Both the label and the tooltip
             name the chart that fixed it, because "you cannot change this" is
             only half an answer without "because of what". */
          if (how === 'locked') {
            cell.setAttribute('aria-disabled', 'true');
            cell.removeAttribute('aria-haspopup');
            cell.setAttribute('aria-label', DIM[d].word + ': ' + o.label +
              ' — fixed for ' + chartLabel + ', cannot be changed');
            LAB.tip.attach(cell, DIM[d].word + ' — ' + o.label + ', fixed for ' + chartLabel);
          } else {
            cell.removeAttribute('aria-disabled');
            cell.setAttribute('aria-haspopup', 'true');
            cell.setAttribute('aria-label', DIM[d].word + ': ' + o.label + ' — change');
            LAB.tip.attach(cell, DIM[d].word + ' — ' + o.label);
          }
        });
        var sc = barEl.querySelector('.v22-cell[data-dim="search"]');
        sc.setAttribute('aria-expanded', String(openDim === 'search'));
        sc.classList.toggle('is-open', openDim === 'search');
        /* attached here rather than once at mount: the bar is rebuilt whenever
           the View cell comes or goes, and a rebuilt node has no tooltip */
        LAB.tip.attach(sc, 'Every chart, plus key figures and series — Ctrl+K');
      }

      /* A locked dimension is still reported in the sentence — it is part of
         what you are looking at — but it is not a button there either. Same
         rule as the cell: the word stands, the door is closed. */
      function tokenBtn(dim, text, locked) {
        if (locked) {
          return '<span class="v22-tok v22-tok--locked" data-locked="yes">' + esc(text) + '</span>';
        }
        return '<button type="button" class="v22-tok" data-token="' + dim + '" aria-haspopup="true"' +
          ' aria-label="Change ' + DIM[dim].word.toLowerCase() + ' — now ' + esc(text) + '">' +
          esc(text) + '</button>';
      }

      /* the five values as words. `short` is false, 'tail' or true — see
         FIT_STEPS: 'tail' shortens the three parameters, true also shortens
         the two names. */
      function sentenceWords(state, short) {
        var tail = short === 'tail' || short === true;
        var names = short === true;
        /* the period reads out of its option now, and out of the window itself
           when the reader dragged one that is not an option */
        var pOpt = optOf('period', state.nperiod, state);
        /* a named option is lowercased into the sentence ("summer week"); a
           range the reader dragged is a date phrase and keeps its capitals */
        var periodText = pOpt.id === 'custom'
          ? pOpt.label
          : (tail ? (SHORT[pOpt.label] || pOpt.label.toLowerCase()) : pOpt.label.toLowerCase());
        var modeLabel = CS.modeById(state.mode).label;
        var chartLabel = optOf('chart', state.nchart, state).label;
        /* the view is part of the selection, so it is part of the sentence —
           and absent from it entirely for a chart that has none */
        var viewOpt = CS.hasViews(state.nchart) ? viewIn(state.nchart, state.view) : null;
        var viewLabel = viewOpt ? viewOpt.label : null;
        /* A parameter this chart does not have is null here, and a null word is
           left out of the sentence entirely — the sentence says what you are
           looking at, and "for electricity" would be a claim about a Summary
           that nobody made. */
        var has = {};
        PARAMS.forEach(function (d) { has[d] = appliesIn(d, state); });
        return {
          mode: names ? (SHORT[modeLabel] || modeLabel) : modeLabel,
          chart: names ? (SHORT[chartLabel] || chartLabel) : chartLabel,
          view: viewLabel && names ? (SHORT[viewLabel] || viewLabel) : viewLabel,
          period: has.period ? periodText : null,
          carrier: has.carrier ? (tail ? CARRIER_SHORT : CARRIER_TOKEN)[state.carrier] : null,
        };
      }

      /* the full sentence in plain text — the tooltip and the aria-label keep
         it whole even when the printed line has been shortened */
      function sentenceTitle(state, previewing) {
        var w = sentenceWords(state, false);
        var tail = PARAMS.filter(function (d) { return w[d]; }).map(function (d) { return w[d]; });
        return (previewing ? 'Previewing: ' : 'Showing: ') +
          w.mode + ' — ' + w.chart + (w.view ? ' · ' + w.view : '') +
          (tail.length ? ', ' + tail.join(', ') : '') + '.';
      }

      function paintSentence(state, previewing, step) {
        var w = sentenceWords(state, step.short);
        /* carrier before period, the same order as the cells above — and only
           the ones this chart has. A Summary reads "Energy — Summary." */
        var tail = PARAMS.filter(function (d) { return w[d]; })
          .map(function (d) { return tokenBtn(d, w[d], lockOf(d, state)); }).join(', ');
        sentEl.style.fontSize = step.px + 'px';
        sentEl.innerHTML =
          '<b class="v22-sent__lead">' + (previewing ? 'Previewing:' : 'Showing:') + '</b> ' +
          tokenBtn('mode', w.mode) +
          '<span class="v22-sent__sep">' + step.dash + '</span>' +
          /* the view, when there is one, hangs off its chart with a middot */
          tokenBtn('chart', w.chart) +
          (w.view ? '<span class="v22-sent__sep"> · </span>' + tokenBtn('view', w.view) : '') +
          (tail ? ', ' + tail : '') + '.';
      }

      /* Step down until the sentence fits in TWO lines. The test is height, not
         width: the line wraps now, so what has to be checked is how many lines
         it took. Two is the owner's allowance; a third would push the chart
         down, and that is what the whole round has been buying back. */
      function fitsInTwoLines() {
        var cs = getComputedStyle(sentEl);
        var lh = parseFloat(cs.lineHeight);
        if (!lh || Number.isNaN(lh)) lh = parseFloat(cs.fontSize) * 1.5;
        /* A line box here is not the paragraph's line-height: the tokens are
           inline-blocks 24 px tall (the hit-target floor), and they set the
           height of any line they land on. Measuring against the CSS value
           alone made every wrapped sentence look like an overflow, which is
           what kept shortening words that had room to breathe. */
        var tok = sentEl.querySelector('.v22-tok');
        if (tok) lh = Math.max(lh, tok.getBoundingClientRect().height);
        var pad = (parseFloat(cs.paddingTop) || 0) + (parseFloat(cs.paddingBottom) || 0);
        return sentEl.scrollHeight - pad <= lh * 2 + 1;
      }
      function syncSentence(state, previewing) {
        sentEl.setAttribute('data-preview', previewing ? 'yes' : 'no');
        sentEl.setAttribute('title', sentenceTitle(state, previewing));
        sentEl.setAttribute('aria-label', sentenceTitle(state, previewing));
        var i = 0;
        for (; i < FIT_STEPS.length; i++) {
          paintSentence(state, previewing, FIT_STEPS[i]);
          if (fitsInTwoLines()) break;
        }
        fitFrom = Math.min(i, FIT_STEPS.length - 1);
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
          return '<div class="v22-kf__row">' +
            '<span class="v22-kf__label">' + esc(k.label) + '</span>' +
            '<span class="v22-kf__val">' + LAB.num(v, dec) +
            '<span class="v22-kf__unit">' + esc(k.unit) + '</span></span>' +
            '<span class="v22-kf__delta">' + esc(k.delta) + '</span></div>';
        }).join('');
        /* THE TWO REAL ONES, UNDER THE STAND-IN ONES. Everything above this
           point is the lab's invented constant with an invented delta beside
           it; these two are read off the model run over the window this chart
           is showing. Mixing a measured number into a column of stubs without
           saying so would be the one dishonesty this lab does not allow, so
           they are separated by a rule and the note says which is which. */
        var pk = PRO ? peaksIn(kfWin(state)) : null;
        var real = pk ? '<div class="v22-kf__row v22-kf__row--real">' +
            '<span class="v22-kf__label">Peak import</span>' +
            '<span class="v22-kf__val">' + LAB.num(pk.imp, 0) +
            '<span class="v22-kf__unit">kW</span></span></div>' +
          '<div class="v22-kf__row v22-kf__row--real">' +
            '<span class="v22-kf__label">Peak export</span>' +
            '<span class="v22-kf__val">' + LAB.num(pk.exp, 0) +
            '<span class="v22-kf__unit">kW</span></span></div>' +
          '<p class="v22-kfnote">The two peaks are measured off the model run, ' +
            esc(winWords(kfWin(state))) + '. The rows above are the lab’s stand-in constants.</p>'
          : '';
        return '<div class="v22-kf"><h3 class="v22-kf__h">Key figures</h3>' + rows + real + '</div>';
      }

      /* ---- WHICH CHARTS CARRY KEY FIGURES AT ALL (owner, 20 August) --------
         Variant 21 put a block of numbers under every chart, including three
         that already say their numbers inside the picture:

           TOTALS  every bar carries its total at the head and every part its
                   value and its share in the legend underneath. A key figure
                   block under it is the same arithmetic printed twice, and the
                   second printing is the one nobody checks against the bars.
           FLOWS   the same: every ribbon's value is in the legend, and the
                   diagram balances by construction, so a total under it adds
                   nothing that is not already drawn.
           LIVE    three panels and two legends deep already. The numbers move
                   to the two Profiles views that have room for them.

         What is left: Grid, which is a curve of one series and needs its
         figures said in words, the two Profiles views that draw only half of
         the reading, and the five cost and CO2 charts, which are still on the
         lab's stand-in and have nothing but their key figures. */
      function kfFor(state) {
        if (!PRO) return kfHtml(state);
        if (isTotals(state) || isFlows(state)) return '';
        if (isGrid(state)) return gridKfHtml(state);
        if (proLayout(state)) return proKfHtml(state);   /* '' on Live */
        return kfHtml(state);
      }

      function repaintResult(state) {
        /* The model draws `state.chart` — the base — and titles the surface
           with it. The title, the sub-line and the mark then say what was
           actually chosen out of the catalogue. The picture underneath is the
           base's, and that is the stand-in this whole lab has always drawn;
           what is real here is the catalogue and the rules. */
        LAB.paintResult(resEl, state);
        var ch = optOf('chart', state.nchart, state);
        var vw = CS.hasViews(state.nchart) ? viewIn(state.nchart, state.view) : null;
        var titleEl = resEl.querySelector('.res__title');
        var subEl = resEl.querySelector('.res__sub');
        var markEl = resEl.querySelector('.res__mark');
        /* The view is named in the result header too — it is a cut of this
           chart, so it belongs beside the mode rather than in the title. The
           PICTURE does not change with it: the stand-in draws one curve per
           carrier and knows nothing about views. */
        if (titleEl) titleEl.textContent = ch.label;
        if (subEl) {
          subEl.textContent = CS.modeById(state.mode).label +
            (vw ? ' · ' + vw.label : '') + ' · ' + ch.blurb;
        }
        if (markEl) markEl.innerHTML = CS.icon(ch.icon, 22);
        var chartBox = resEl.querySelector('.res__chart');
        if (chartBox) {
          chartBox.setAttribute('data-main-chart', '');
          /* THE REAL YEAR, on Profiles only. The model has already drawn its
             stand-in into this box; here it is thrown away and the owner's data
             drawn in its place - two panels for Live and Consumption/Production,
             one net panel for Import/Export. The legend goes with it, or the
             numbers beside the picture would be about a different year. */
          /* TOTALS DRAWS ITS OWN PICTURE TOO. The model has already put its
             stand-in line chart in the box; for Totals it is thrown away the
             same way Profiles throws it away, and the surface legend is
             emptied because every bar carries its own. */
          /* FLOWS DRAWS THE SANKEY, on the same terms as Totals draws its
             bars: the model's stand-in goes in the bin and the surface legend
             is rewritten from the same numbers the picture is built from. */
          /* GRID DRAWS THE DURATION CURVE, on the same terms as Flows draws
             its sankey: the model's stand-in goes in the bin and the surface
             legend is rewritten from the same numbers the picture is built on. */
          if (PRO && isGrid(state)) {
            chartBox.innerHTML = gridSvgHtml(state, (heightsFor(state) || { grid: 210 }).grid);
            var gleg = resEl.querySelector('.res__legend');
            if (gleg) gleg.innerHTML = gridLegendHtml(state);
          }
          if (PRO && isFlows(state)) {
            chartBox.innerHTML = flowSvgHtml(state, (heightsFor(state) || { flow: 250 }).flow);
            var fleg = resEl.querySelector('.res__legend');
            if (fleg) fleg.innerHTML = flowLegendHtml(state);
            chartBox.querySelectorAll('[data-tip]').forEach(function (el) {
              LAB.tip.attach(el, el.getAttribute('data-tip'));
            });
          }
          if (PRO && isTotals(state)) {
            chartBox.innerHTML = totBarsHtml(state);
            var tleg = resEl.querySelector('.res__legend');
            if (tleg) tleg.innerHTML = '';
            /* the shared tooltip, never the native title attribute: a segment
               is a coloured block and its name lives in the legend, which is a
               long way to look for the part your pointer is on */
            chartBox.querySelectorAll('[data-tip]').forEach(function (el) {
              LAB.tip.attach(el, el.getAttribute('data-tip'));
            });
          }
          var lay = proLayout(state);
          if (lay) {
            var sl = proSlice(state, 200);
            chartBox.innerHTML = proChartHtml(sl, lay, { H: heightsFor(state) }) + proReadoutHtml();
            var legend = resEl.querySelector('.res__legend');
            if (legend) {
              legend.innerHTML = proLegendHtml(sl, lay);
              /* THE NET PANEL GOES UNDER THE LEGEND, where the owner put it,
                 on the one view that has all three. That is outside
                 .res__chart, so it needs its own guide line - the readout box
                 stays in the chart box, because two of those would be two
                 answers to one pointer. */
              if (lay === 'full') {
                legend.insertAdjacentHTML('afterend',
                  '<div class="v22-extra">' + proNetHtml(sl, (heightsFor(state) || PANEL_H.full).net, true) +
                  '<span class="v22-guide" hidden aria-hidden="true"></span></div>');
              }
            }
          }
          /* THE TIME BAR (owner, 17 August). The whole model year, small, with
             the window drawn on it as a band — the model has drawn this since
             round 3 and left the wiring to whoever mounts it. It is here when
             the chart has a period and the reader is looking at the year or at
             a range they made themselves; the named weeks and days do not need
             it, and it would only invite dragging away from a preset you just
             chose deliberately. */
          if (showNav(state)) {
            /* BELOW ALL THE GRAPHS AND ALL THE LEGENDS (owner, 19 August). It
               used to be inserted straight after the chart box, which put it
               between the picture and the legend that reads it - and, once the
               net panel arrived under that legend, in the middle of the
               picture rather than under it. It is a ruler for the whole
               column, so it goes last: after the extra panel when there is
               one, after the legend otherwise, and always before the key
               figures, which are numbers rather than graphs. */
            var afterEl = resEl.querySelector('.v22-extra') ||
              resEl.querySelector('.res__legend') || chartBox;
            afterEl.insertAdjacentHTML('afterend', navHtml(state));
            var strip = resEl.querySelector('.v22-nav__strip');
            if (strip) {
              LAB.tip.attach(strip, 'Drag either end to trim the range, or the middle to move it. Home for the whole year');
              /* THE RANGE IS DRAWN BEHIND THE LINES, not over them. The model
                 paints its band last, which is right for a translucent tint and
                 wrong for the opaque ground this variant wants: an opaque band
                 on top would bury the very curve you are choosing. Moved to the
                 front, it becomes the paper the year is drawn on — white inside
                 the range, the strip's own grey outside it. The two edge lines
                 stay where they are, on top. */
              var svgEl = strip.querySelector('svg');
              var bandEl = svgEl && svgEl.querySelector('.nav__band');
              if (bandEl) svgEl.insertBefore(bandEl, svgEl.firstChild);
            }
          }
        }
        var head = resEl.querySelector('.res__head');
        var panel = resEl.querySelector('.res__panel');
        if (head) {
          /* THE TOOL ROW at the top right of the chart's header: the three
             chart modes, then Export (Profiles only), then the information
             icon that has been there since variant 1. */
          var tools = document.createElement('div');
          tools.className = 'v22-tools';
          var modesHtml = canDrive(state) && !isTotals(state) && !isFlows(state)
            ? '<div class="v22-modes" role="group" aria-label="What the pointer does on the chart">' +
              gmodesIn(state).map(function (m) {
                var on = curMode() === m.id;
                return '<button type="button" class="v22-mode" data-gmode="' + m.id + '"' +
                  ' aria-pressed="' + on + '" aria-label="' + esc(m.label) + ' — ' + esc(m.tip) + '">' +
                  icon15(m.icon, 15) + '</button>';
              }).join('') + '</div>'
            : '';
          /* Export is on Profiles and nowhere else, as asked. */
          var exportHtml = state.nchart === 'profiles'
            ? '<button type="button" class="v22-exp" aria-haspopup="true" aria-expanded="' + exportOpen +
              '" aria-label="Export this chart">' + icon15('export', 15) + '</button>'
            : '';
          tools.innerHTML = modesHtml + exportHtml +
            '<button type="button" class="v22-info" aria-expanded="' + infoOpen +
            '" aria-label="About this chart">' + LAB.icon('info', 15) + '</button>';
          head.appendChild(tools);
          [].forEach.call(tools.querySelectorAll('.v22-mode'), function (btn) {
            var m = GMODES.filter(function (g) { return g.id === btn.dataset.gmode; })[0];
            if (m) LAB.tip.attach(btn, m.label + ' — ' + m.tip);
          });
          var expBtn = tools.querySelector('.v22-exp');
          if (expBtn) LAB.tip.attach(expBtn, 'Export this chart');
          LAB.tip.attach(tools.querySelector('.v22-info'), 'About this chart');

          if (exportOpen) {
            var menu = document.createElement('div');
            menu.className = 'v22-pop v22-pop--menu';
            menu.setAttribute('role', 'menu');
            menu.innerHTML = exportDone
              ? '<p class="v22-pop__note"><b>' + esc(exportDone) + '.</b> ' +
                'Stub — the app writes the file here.</p>'
              : '<button type="button" class="v22-popitem" role="menuitem" data-export="data">' +
                'Export as data <span>CSV of what is drawn</span></button>' +
                '<button type="button" class="v22-popitem" role="menuitem" data-export="image">' +
                'Export as image <span>PNG of the chart as it stands</span></button>';
            head.insertAdjacentElement('afterend', menu);
          }
          if (infoOpen) {
            var c = ch;
            var pop = document.createElement('div');
            pop.className = 'v22-infopop';
            pop.innerHTML = '<b>' + esc(c.label) + '.</b> ' + esc(c.blurb) +
              ' <i>Stub — the full explanation ships with the app.</i>';
            head.insertAdjacentElement('afterend', pop);
          }
        }
        /* the chart says which mode it is in, for the cursor and for the guide
           line the model draws only in read mode */
        root.dataset.gmode = canDrive(state) ? (canZoomPan(state) ? gmode : 'read') : 'read';
        if (panel) {
          var kfBlock = kfFor(state);
          if (kfBlock) panel.insertAdjacentHTML('beforeend', kfBlock);
        }
        /* The strip is thrown away and redrawn on every window change, so the
           keyboard has to be handed back what it was holding. */
        if (navFocus) {
          var strip = root.querySelector('.v22-nav__strip');
          if (strip) strip.focus();
          else navFocus = false;
        }
      }

      /* ------------------------------------------------- the real chart -- */

      /* THE NET PANEL. Under Import/Export it is the picture and sits in the
         chart box at its old height; under Live it is the third panel, under
         the legend where the owner asked for it, at a height Live's column can
         afford. Being outside .res__chart is what makes it carry its own guide
         line, and what makes the drag handlers below know two containers.

         WHEN IT IS THE EXTRA PANEL IT CARRIES ITS OWN LEGEND. The surface's
         legend belongs to the two panels above it and names the six series;
         nothing there says which side of the zero line is import and which is
         export, so the panel says it itself, right under the picture it
         explains. Under Import/Export the surface legend IS the net panel's
         legend, so there is no second one. */
      function proNetHtml(sl, h, withLegend) {
        var hi = 0, lo = 0;
        for (var i = 0; i < sl.n; i++) {
          var vh = (sl.netHi || sl.series.net)[i], vl = (sl.netLo || sl.series.net)[i];
          if (vh > hi) hi = vh;
          if (vl < lo) lo = vl;
        }
        hi = hi * 1.06 || 1; lo = lo * 1.06;
        return '<div class="v22-panel v22-panel--net">' +
          '<p class="v22-panel__h">Net load <span>' + esc22(PRO.unit) + '</span></p>' +
          netSvg(sl, { h: h, hi: hi, lo: lo }) + '</div>' +
          (withLegend ? '<div class="v22-netleg">' + netRowsHtml() + '</div>' : '');
      }

      /* the two rows the net panel is read by, in the same shape as the
         surface's own legend rows so the column has one legend grammar */
      function netRowsHtml() {
        var t = proStats(ctx.state);
        /* A TRANSLUCENT MARK FOR A TRANSLUCENT AREA (owner, 20 August). These
           two rows read the net panel, whose two sides are filled at 40 and 45
           per cent - so their marks are filled to match, and they are the only
           marks in the column that are. Until now they shared the class names
           'import' and 'export' with the SOLID segments of the Totals bars and
           the SOLID nodes of the Sankey, and the paler rule, being later in the
           file, won everywhere: a reader on Totals matched a pale pink square
           against a deep red bar. Two names, two pictures. */
        var rows = [
          { cls: 'netimport', label: 'Imported', v: t.imp / Math.max(1, t.n) },
          { cls: 'netexport', label: 'Exported', v: t.exp / Math.max(1, t.n) },
        ];
        var total = rows.reduce(function (a, r) { return a + Math.abs(r.v); }, 0) || 1;
        return rows.map(function (r) {
          return '<div class="res__legend-row">' +
            '<span class="v22-mark v22-mark--' + r.cls + '" aria-hidden="true"></span>' +
            '<span class="res__legend-name">' + esc22(r.label) + '</span>' +
            '<span class="res__legend-val">' + LAB.num(r.v, 0) + ' kW</span>' +
            '<span class="res__legend-share">' + LAB.num((Math.abs(r.v) / total) * 100, 0) + ' %</span></div>';
        }).join('');
      }

      function proChartHtml(sl, lay, opts) {
        var i, k, tot, max;
        if (lay === 'net') return proNetHtml(sl, (opts && opts.H ? opts.H.net : PANEL_H.net.net), false);
        var H = opts && opts.H ? opts.H : (PANEL_H[lay] || PANEL_H.split);
        /* The two panels share nothing but the x axis. A production a fifth of
           the demand would be a flat line at the bottom of a shared y scale,
           and the whole point of the pair is to read one against the other. */
        max = 0;
        for (i = 0; i < sl.n; i++) {
          tot = 0;
          for (k = 0; k < SERIES.length; k++) tot += sl.series[SERIES[k].key][i];
          if (tot > max) max = tot;
        }
        var pmax = 0;
        for (i = 0; i < sl.n; i++) if (sl.series.solar[i] > pmax) pmax = sl.series.solar[i];
        return '<div class="v22-panel">' +
          '<p class="v22-panel__h">Consumption <span>' + esc22(PRO.unit) + '</span></p>' +
          panelSvg(sl, SERIES, { h: H.dem, max: max * 1.06 || 1, title: 'Consumption, stacked by source' }) +
          '</div>' +
          '<div class="v22-panel">' +
          '<p class="v22-panel__h">Production <span>' + esc22(PRO.unit) + '</span></p>' +
          panelSvg(sl, [{ key: 'solar', cls: 'solar' }], { h: H.sol, max: pmax * 1.06 || 1, title: 'Solar production' }) +
          '</div>';
      }

      /* ------------------------------------- read mode on the curve ----- */
      /* The duration curve has no clock, so the readout says the SHARE and what
         every drawn curve was at it - which under a split is the whole point:
         "the worst 1 % of daytime is 1 700 kW and of nighttime 900". */
      function gridReadAt(clientX) {
        var box = chartBoxEl();
        var svg = box && box.querySelector('svg.res__svg');
        if (!box || !svg) return;
        var guide = box.querySelector('.v22-gguide');
        var read = box.querySelector('.v22-gread');
        if (!guide || !read) return;
        var curves = gridCurves(ctx.state);
        var w = gzWindow(curves);
        var hspan = Math.max(1e-6, w.h1 - w.h0);
        var hour = gzAt(svg, clientX, w);
        var t = (hour - w.h0) / hspan;
        var pct = ((PPL + t * (400 - PPL - PPR)) / 400) * 100;
        guide.style.left = pct + '%';
        guide.hidden = false;
        /* what an hour on a duration curve MEANS: the load was at least this
           for that many hours. Not "of the year" - under a split the axis
           counts hours of that half, and 573 h of daytime is not 573 h of the
           year. */
        read.innerHTML = '<span class="v22-gread__when">' + esc22(gzHours(hour, hspan)) +
          ' h at or above</span>' +
          curves.map(function (c) {
            var v = curveAtHour(c.vals, hour);
            var val = v === null
              ? '<span class="v22-gread__val v22-gread__val--none">past its end</span>'
              : '<span class="v22-gread__val">' + LAB.num(Math.abs(v), 0) + ' kW ' +
                (v >= 0 ? 'import' : 'export') + '</span>';
            return '<span class="v22-gread__row">' +
              '<span class="v22-mark v22-mark--curve' + c.cls + '"></span>' +
              '<span class="v22-gread__name">' + esc22(c.label) + '</span>' + val + '</span>';
          }).join('');
        read.hidden = false;
        read.dataset.side = pct > 55 ? 'left' : 'right';
        read.style.left = pct > 55 ? 'auto' : (pct + 2) + '%';
        read.style.right = pct > 55 ? (100 - pct + 2) + '%' : 'auto';
      }
      function gridReadOff() {
        var box = chartBoxEl();
        if (!box) return;
        var guide = box.querySelector('.v22-gguide');
        var read = box.querySelector('.v22-gread');
        if (guide) guide.hidden = true;
        if (read) read.hidden = true;
      }
      /* the chart alone, without the surface around it: a share zoom changes
         nothing on the state, so nothing else has to be rebuilt */
      function repaintGrid() {
        var box = chartBoxEl();
        if (!box) return;
        box.innerHTML = gridSvgHtml(ctx.state, (heightsFor(ctx.state) || { grid: 210 }).grid);
      }
      /* where the pointer is across the PLOT, 0 to 1 - what the rubber band
         needs, as against gzAt which answers in full-curve share */
      function gFrac(svg, clientX) {
        var r = svg.getBoundingClientRect();
        var fx = ((clientX - r.left) / Math.max(1, r.width)) * 400;
        return Math.max(0, Math.min(1, (fx - PPL) / (400 - PPL - PPR)));
      }
      function gFrac0(d) { return (d.f0 - d.w.f0) / Math.max(1e-9, d.w.f1 - d.w.f0); }

      /* ------------------------------------------- the Totals bars ------ */
      /* One block per bar: the name and the total on the left, the stacked bar
         on the right, the parts listed underneath. Both bars in a picture are
         drawn against `max`, the bigger of the two totals, so their lengths can
         be compared directly.

         The bar is HTML and not SVG on purpose: the parts have to carry a
         tooltip and a readable label, and a flex row of divs does that with the
         type scale the rest of the column already uses. A part narrower than a
         hairline still gets 1 px, so a segment can never vanish entirely - an
         export of a third of a percent is a sliver you can find, not nothing. */
      function totBarsHtml(state) {
        var spec = totSpec(state);
        var totals = spec.bars.map(function (b) {
          return b.parts.reduce(function (a, p) { return a + Math.max(0, p.v); }, 0);
        });
        var max = Math.max.apply(null, totals.concat([1]));
        var U = totUnits(max);
        var anyFill = spec.bars.some(function (b) {
          return b.parts.some(function (p) { return p.fill; });
        });
        var html = spec.bars.map(function (bar, bi) {
          var total = totals[bi];
          var segs = bar.parts.map(function (p) {
            var v = Math.max(0, p.v);
            /* A ZERO DRAWS NOTHING. The minimum width below keeps a small part
               findable, and that is right for a third of a percent - but a
               series that was flat at zero all period (the sun, at night) would
               get the same sliver and claim to be there. It keeps its legend
               row, which says 0, and gives up its segment. */
            if (v <= 0) return '';
            var pct = (v / max) * 100;
            return '<span class="v22-seg v22-seg--' + p.cls + '"' +
              ' style="width:' + pct.toFixed(3) + '%"' +
              ' data-tip="' + esc22(p.label + ' — ' + LAB.num(v / U.leg.d, 2) + ' ' + U.leg.u) +
              '" aria-hidden="true"></span>';
          }).join('');
          var rows = bar.parts.map(function (p) {
            var v = Math.max(0, p.v);
            var share = total > 0 ? (v / total) * 100 : 0;
            return '<div class="res__legend-row">' +
              '<span class="v22-mark v22-mark--' + p.cls + '" aria-hidden="true"></span>' +
              '<span class="res__legend-name">' + esc22(p.label) +
              (p.fill ? '<span class="v22-fillmark" data-tip="Not in the workbook: an invented number">*</span>' : '') +
              '</span>' +
              '<span class="res__legend-val">' + LAB.num(v / U.leg.d, 2) + ' ' + U.leg.u + '</span>' +
              '<span class="res__legend-share">' + LAB.num(share, 0) + ' %</span></div>';
          }).join('');
          return '<div class="v22-tbar">' +
            '<div class="v22-tbar__top">' +
            '<span class="v22-tbar__name">' + esc22(bar.title) + '</span>' +
            '<span class="v22-tbar__tot">' + LAB.num(total / U.head.d, total / U.head.d < 10 ? 2 : 1) +
            ' ' + U.head.u + '</span>' +
            '</div>' +
            '<div class="v22-tbar__track" role="img" aria-label="' + esc22(bar.title) + ': ' +
            esc22(bar.parts.map(function (p) {
              return p.label + ' ' + LAB.num(Math.max(0, p.v) / U.leg.d, 2) + ' ' + U.leg.u;
            }).join(', ')) + '">' + segs + '</div>' +
            '<div class="v22-tbar__leg">' + rows + '</div>' +
            '</div>';
        }).join('');
        var note = (spec.note && anyFill)
          ? '<p class="v22-note"><span aria-hidden="true">*</span> ' + esc22(spec.note) + '</p>'
          : '';
        return '<div class="v22-tbars">' + html + note + '</div>';
      }

      /* --------------------------------------------- the Flows Sankey ---- */
      /* The ribbons are drawn FIRST and the node bars on top, so a node always
         reads as a solid edge whatever crosses behind it. A label is only drawn
         when its node is tall enough to hold one; the legend under the chart
         carries every value in any case, so a thin node loses nothing but its
         caption. */
      function flowSvgHtml(state, h) {
        var spec = flowSpec(state);
        var lay = flowLayout(spec, h);
        var U = unitFor(spec.total);
        var side = function (m, id) { return m[id]; };
        var paths = spec.links.map(function (L) {
          var a = side(lay.left, L.from), b = side(lay.right, L.to);
          if (!a || !b) return '';
          var th0 = Math.max(0.6, L.v * lay.scale);
          var th1 = th0;
          var y0 = a.y + a.offOut, y1 = b.y + b.offIn;
          a.offOut += th0; b.offIn += th1;
          /* the shared tooltip, not an SVG <title>: a <title> child paints the
             browser's own native tip, which is the one thing the house style
             never uses. The whole picture is still named for a screen reader by
             the aria-label on the svg. */
          return '<path class="v22-rib v22-rib--' + L.cls + '" d="' +
            ribbon(SK.nodeW, y0, SK.w - SK.nodeW, y1, th0, th1) + '" data-tip="' +
            esc22(nodeLabel(spec, L.from) + ' → ' + nodeLabel(spec, L.to) +
            ': ' + LAB.num(L.v / U.d, 2) + ' ' + U.u + (L.fill ? ' (filler)' : '')) +
            '"></path>';
        }).join('');
        /* A LABEL IS ABOUT ITS NEIGHBOURS, NOT ITS OWN SIZE. The first cut
           only labelled a node taller than the text, which silently dropped
           the caption off the export node - the thinnest node in the picture
           and the one worth reading. What actually forces a label out is
           another label too close to it, so that is what is measured: the last
           label's centre in this column, and a floor of 11 units between them.
           A thin node next to a tall one therefore keeps its name. */
        var nodesOf = function (map, anchor, tx) {
          var out = '', lastY = -99;
          for (var id in map) {
            var n = map[id];
            out += '<rect class="v22-node v22-node--' + n.node.cls + '" x="' + n.x +
              '" y="' + n.y.toFixed(2) + '" width="' + SK.nodeW + '" height="' + n.h.toFixed(2) + '"/>';
            var cy = n.y + n.h / 2;
            if (cy - lastY >= 11) {
              out += '<text class="v22-nlabel" x="' + tx + '" y="' + cy.toFixed(2) +
                '" text-anchor="' + anchor + '" dominant-baseline="middle">' +
                esc22(n.node.label) + '</text>';
              lastY = cy;
            }
          }
          return out;
        };
        return '<svg class="res__svg v22-sksvg" viewBox="0 0 ' + SK.w + ' ' + h + '"' +
          ' preserveAspectRatio="none" role="img" aria-label="' + esc22(flowAria(spec, U)) + '">' +
          paths + nodesOf(lay.left, 'start', SK.nodeW + 5) +
          nodesOf(lay.right, 'end', SK.w - SK.nodeW - 5) + '</svg>';
      }
      function nodeLabel(spec, id) {
        var all = spec.src.concat(spec.dst);
        for (var i = 0; i < all.length; i++) if (all[i].id === id) return all[i].label;
        return id;
      }
      function flowAria(spec, U) {
        return 'Energy flows over the whole year. ' +
          spec.links.map(function (L) {
            return nodeLabel(spec, L.from) + ' to ' + nodeLabel(spec, L.to) + ' ' +
              LAB.num(L.v / U.d, 2) + ' ' + U.u;
          }).join('; ') + '.';
      }

      /* the legend under it: the four sources, then the two sinks, each with
         its share of the total that crossed the picture */
      function flowLegendHtml(state) {
        var spec = flowSpec(state);
        var U = unitFor(spec.total);
        var rows = spec.src.concat(spec.dst);
        return rows.map(function (r) {
          return '<div class="res__legend-row">' +
            '<span class="v22-mark v22-mark--' + r.cls + '" aria-hidden="true"></span>' +
            '<span class="res__legend-name">' + esc22(r.label) +
            (r.fill ? '<span class="v22-fillmark" data-tip="Not in the workbook: an invented number">*</span>' : '') +
            '</span>' +
            '<span class="res__legend-val">' + LAB.num(r.v / U.d, 2) + ' ' + U.u + '</span>' +
            '<span class="res__legend-share">' +
            LAB.num((r.v / Math.max(1, spec.total)) * 100, 0) + ' %</span></div>';
        }).join('') +
        '<p class="v22-note"><span aria-hidden="true">*</span> Gas and fuel are filler: the ' +
        'workbook is an electricity model. The whole year, always - Flows has no period.</p>';
      }

      /* ------------------------------------------ filling the window ---- */
      /* HOW MUCH ROOM IS LEFT. Not scrollHeight: a panel stretched taller than
         its content reports scrollHeight === clientHeight, so the slack would
         always read zero. The children are added up instead, with their gaps
         and their margins, which is the only honest measure of "how tall is
         what is actually in here". */
      function contentHeight(panel) {
        var cs = getComputedStyle(panel);
        var h = (parseFloat(cs.paddingTop) || 0) + (parseFloat(cs.paddingBottom) || 0);
        var gap = parseFloat(cs.rowGap) || 0;
        var n = 0;
        [].forEach.call(panel.children, function (c) {
          var r = c.getBoundingClientRect();
          if (r.height <= 0) return;
          var ms = getComputedStyle(c);
          h += r.height + (parseFloat(ms.marginTop) || 0) + (parseFloat(ms.marginBottom) || 0);
          n++;
        });
        if (n > 1) h += gap * (n - 1);
        return h;
      }

      /* THE COLUMN IS AS TALL AS WHAT IS LEFT OF THE WINDOW. Not 100vh: the lab
         puts its own chrome above this card, so a hundred viewport heights here
         would push the page into a scrollbar and still not fill the screen. The
         top of the root is measured and the rest of the window is claimed. */
      function fitColumn() {
        /* ONLY WHEN THIS COLUMN IS THE ONLY ONE ON THE STAGE. In the
           side-by-side view the cards wrap down the page, so "the rest of the
           window below me" depends on where this card happened to land and on
           how far the page was scrolled when it mounted - which would make the
           height of the picture an accident. Filling the window is what the
           real right-hand rail does, and the real rail is never one of
           twenty-two. Beside others, the column keeps its drawn size. */
        var alone = document.querySelectorAll('.lab-card').length <= 1;
        if (!alone) { root.style.removeProperty('--v22-fill'); growUnits = 0; return; }
        var top = root.getBoundingClientRect().top;
        var h = Math.max(420, Math.round(window.innerHeight - top - 8));
        root.style.setProperty('--v22-fill', h + 'px');
      }

      /* Grow the graphs into whatever is left, then check the sum again: the
         conversion from pixels to viewBox units is exact only if the box width
         has not changed underneath, and a grown chart can push a wrapped legend
         onto another line. Three passes is more than convergence has ever
         needed; the 3 px deadband stops it oscillating on a rounding error. */
      var fitting = false;
      /* WHAT IS LEFT OF THE COLUMN FOR THE RESULT. Measured against the TARGET
         height and not against the panel's current one, which was the first
         cut and ran away: the result grows with its content, so an oversized
         chart made the panel taller, slack read zero, the loop stopped happy
         and the column stood 111 px past the bottom of the window. Asking
         "how much of --v22-fill is left once everything above has taken its
         share" cannot run away, because nothing in the answer depends on the
         size of the thing being fitted. */
      function availForResult() {
        var fill = parseFloat(root.style.getPropertyValue('--v22-fill')) || 0;
        if (!fill) return 0;
        var cs = getComputedStyle(root);
        var gap = parseFloat(cs.rowGap) || 0;
        var used = 0, n = 0;
        [].forEach.call(root.children, function (c) {
          var r = c.getBoundingClientRect();
          if (r.height > 0) n++;
          if (c === resEl || r.height <= 0) return;
          var ms = getComputedStyle(c);
          used += r.height + (parseFloat(ms.marginTop) || 0) + (parseFloat(ms.marginBottom) || 0);
        });
        return fill - used - gap * Math.max(0, n - 1);
      }

      function fitCharts() {
        if (fitting || !alive) return;
        /* ALWAYS FROM A FRESH TARGET. The trim at the foot of this function
           shortens the column when the graphs cannot use the whole window, and
           without re-deriving the target first that shortening would stick -
           closing a panel would never give the room back. */
        fitColumn();
        /* A CHART THAT CANNOT GROW DOES NOT CLAIM THE WINDOW EITHER (owner,
           20 August). Variant 21 set the target height first and only then
           asked whether anything could use it, so Totals - which is not
           allowed to grow, and rightly - kept a column as tall as the screen
           with a field of white under its bars. The rule is the same one the
           trim at the foot of this function applies to the growing charts:
           when there is nothing to hand the slack to, the column ends where
           its content ends. Same for the five cost and CO2 charts, which are
           still on the lab's stand-in. */
        if (!growable(ctx.state)) {
          root.style.removeProperty('--v22-fill');
          growUnits = 0;
          return;
        }
        /* no target height means this column is not filling anything - beside
           other cards it keeps the size the design drew */
        if (!parseFloat(root.style.getPropertyValue('--v22-fill'))) { growUnits = 0; return; }
        if (!resEl.querySelector('.res__panel') || !resEl.querySelector('.res__chart')) return;
        fitting = true;
        /* NEVER HOLD THESE ACROSS A PASS. repaintResult replaces the whole
           result surface, so a panel captured before the loop is a detached
           node from the second pass on - it measures zero, the slack reads
           zero, and the loop congratulates itself on a fit it never made. That
           is exactly how this first went wrong. */
        var slackNow = function () {
          var pn = resEl.querySelector('.res__panel');
          if (!pn) return 0;
          var chrome = resEl.getBoundingClientRect().height - pn.getBoundingClientRect().height;
          return availForResult() - chrome - contentHeight(pn);
        };
        /* Three passes: the pixels-to-viewBox conversion is exact only while
           the box width holds still, and a grown chart can push a wrapped
           legend onto another line. The 3 px deadband stops it hunting on a
           rounding error. */
        for (var pass = 0; pass < 3; pass++) {
          var slack = slackNow();
          if (Math.abs(slack) < 3) break;
          var bx = resEl.querySelector('.res__chart');
          var w = (bx && bx.clientWidth) || 400;
          growUnits = Math.min(maxGrowFor(ctx.state),
            Math.max(0, growUnits + slack * 400 / Math.max(1, w)));
          repaintResult(ctx.state);
        }
        /* WHAT COULD NOT BE FILLED IS GIVEN BACK. Once every graph is at its
           aspect cap there is nothing left to hand the slack to, so the column
           stops claiming the whole window and ends where its content ends -
           which is the owner's rule: the picture stays a picture, and the
           background is allowed to be shorter than the screen. */
        var left = slackNow();
        if (left > 3) {
          var fill = parseFloat(root.style.getPropertyValue('--v22-fill')) || 0;
          root.style.setProperty('--v22-fill', Math.max(0, Math.round(fill - left)) + 'px');
        }
        fitting = false;
      }

      /* ------------------------------------------- the duration curve --- */
      /* The y scale is set by the LIMITS and not by the data, so the headroom
         is always visible: a week that never comes near the connection should
         LOOK like a week that never comes near the connection, not like a week
         that fills the frame. The zero line is an axis rather than a grid line,
         because which side of it you are on is the reading. */
      /* GZOOM IS A WINDOW ON THE HOUR AXIS, not on the year. Zooming a
         duration curve means looking harder at the first few hundred hours -
         the ones that size the connection - and that is a range of HOURS, which
         no period can express. So it lives here rather than on the state, it
         repaints nothing but the picture, and the x labels announce it: an axis
         reading 0 to 400 h says where it is. Reset by the period changing (the
         curves are replaced, and so is their length) or by a double-click. */
      var gzoom = null;                 /* {h0, h1} in hours, null = the whole */
      function gzWindow(curves) {
        var max = curvesMaxHours(curves);
        if (!gzoom) return { h0: 0, h1: max };
        return { h0: Math.max(0, gzoom.h0), h1: Math.min(max, gzoom.h1) };
      }
      function gzReset() { gzoom = null; }
      resetGridZoom = gzReset;
      function gzSet(h0, h1, max) {
        var a = Math.max(0, Math.min(max, h0)), b = Math.max(0, Math.min(max, h1));
        if (b - a < max / 4000) return;          /* never narrower than a hair */
        gzoom = { h0: a, h1: b };
      }
      /* where the pointer is across the PLOT, 0 to 1 */
      function gFrac(svg, clientX) {
        var r = svg.getBoundingClientRect();
        var fx = ((clientX - r.left) / Math.max(1, r.width)) * 400;
        return Math.max(0, Math.min(1, (fx - PPL) / (400 - PPL - PPR)));
      }
      function gFrac0(d) {
        return (d.h0 - d.w.h0) / Math.max(1e-9, d.w.h1 - d.w.h0);
      }
      /* the hour the pointer is over */
      function gzAt(svg, clientX, w) {
        return w.h0 + gFrac(svg, clientX) * (w.h1 - w.h0);
      }
      /* an hour count, with only as many decimals as the zoom needs */
      function gzHours(v, span) {
        return LAB.num(v, span > 40 ? 0 : span > 4 ? 1 : 2);
      }

      function gridSvgHtml(state, h) {
        var curves = gridCurves(state);
        var PL = PPL, PR = PPR, PT = PPT, PB = PPB;
        var peaks = curves.map(function (c) { return curvePeaks(c.vals); });
        var pkImp = Math.max.apply(null, peaks.map(function (p) { return p.imp; }));
        var pkExp = Math.max.apply(null, peaks.map(function (p) { return p.exp; }));
        var hi = Math.max(GRID_LIMIT.imp, pkImp) * 1.08;
        var lo = -Math.max(GRID_LIMIT.exp, pkExp) * 1.08;
        var w = gzWindow(curves);
        var hspan = Math.max(1e-6, w.h1 - w.h0);
        var x = function (hour) { return PL + ((hour - w.h0) / hspan) * (400 - PL - PR); };
        var y = function (v) { return PT + (hi - v) / (hi - lo) * (h - PT - PB); };
        var zeroY = y(0);
        var COLS = 200;
        var body = curves.map(function (c) {
          var hours = curveHours(c);
          var pts = [], last = null;
          for (var k = 0; k < COLS; k++) {
            var hour = w.h0 + (k / (COLS - 1)) * hspan;
            var v = curveAtHour(c.vals, hour);
            if (v === null) break;                 /* this curve has run out */
            pts.push((pts.length ? 'L' : 'M') + x(hour).toFixed(2) + ',' + y(v).toFixed(2));
            last = hour;
          }
          if (!pts.length) return '';
          var line = pts.join(' ');
          /* only a single curve is filled: two translucent fills over each
             other read as a third quantity that does not exist */
          var fill = '';
          if (curves.length === 1) {
            var area = line + ' L' + x(last).toFixed(2) + ',' + zeroY.toFixed(2) +
              ' L' + x(w.h0).toFixed(2) + ',' + zeroY.toFixed(2) + ' Z';
            fill = '<path class="v22-ldcfill" d="' + area + '" clip-path="url(#v22clipimp)"/>' +
              '<path class="v22-ldcfill v22-ldcfill--exp" d="' + area + '" clip-path="url(#v22clipexp)"/>';
          }
          return fill + '<path class="v22-ldcline v22-ldcline--' + c.cls + '" d="' + line + '"/>';
        }).join('');
        var lim = function (v, cls, label) {
          var yy = y(v);
          if (yy < PT || yy > h - PB) return '';
          return '<line class="v22-lim v22-lim--' + cls + '" x1="' + x(w.h0).toFixed(2) +
            '" x2="' + x(w.h1).toFixed(2) + '" y1="' + yy.toFixed(2) + '" y2="' + yy.toFixed(2) + '"/>' +
            '<text class="v22-limlabel" x="' + (x(w.h1) - 2).toFixed(2) + '" y="' + (yy - 3).toFixed(2) +
            '" text-anchor="end">' + esc22(label) + '</text>';
        };
        /* round hour marks, and the unit on the last one so the axis says what
           it counts without a caption of its own */
        /* six divisions and not four: an hour range like 8 760 rounds up to a
           5 000 step at four, which leaves an axis reading 0 and 5 000 and
           nothing in between. Six asks for a smaller step and gets 2 000. */
        var hticks = niceTicks(w.h0, w.h1, 6);
        var ticks = hticks.map(function (t, i) {
          var xx = x(t);
          if (xx < PL - 1 || xx > 400 - PR + 1) return '';
          return '<text class="v22-tick" x="' + xx.toFixed(2) + '" y="' + (h - 4).toFixed(2) +
            '" text-anchor="' + (i === 0 ? 'start' : i === hticks.length - 1 ? 'end' : 'middle') + '">' +
            esc22(gzHours(t, hspan) + (i === hticks.length - 1 ? ' h' : '')) + '</text>';
        }).join('');
        return '<svg class="res__svg v22-ldc" viewBox="0 0 400 ' + h + '"' +
          ' preserveAspectRatio="none" role="img" aria-label="' + esc22(gridAria(state, curves)) + '">' +
          '<defs><clipPath id="v22clipimp"><rect x="0" y="0" width="400" height="' +
          Math.max(0, zeroY).toFixed(2) + '"/></clipPath>' +
          '<clipPath id="v22clipexp"><rect x="0" y="' + zeroY.toFixed(2) +
          '" width="400" height="' + h + '"/></clipPath></defs>' +
          yAxisHtml(niceTicks(lo, hi, 4), y, { h: h, skipZero: true }) +
          body +
          lim(GRID_LIMIT.imp, 'imp', 'import limit ' + LAB.num(GRID_LIMIT.imp, 0) + ' kW *') +
          lim(-GRID_LIMIT.exp, 'exp', 'export limit ' + LAB.num(GRID_LIMIT.exp, 0) + ' kW *') +
          '<line class="v22-zero" x1="' + x(w.h0).toFixed(2) + '" x2="' + x(w.h1).toFixed(2) +
          '" y1="' + zeroY.toFixed(2) + '" y2="' + zeroY.toFixed(2) + '"/>' +
          ticks + '</svg>' +
          '<span class="v22-gguide" hidden aria-hidden="true"></span>' +
          '<div class="v22-gread" hidden aria-hidden="true"></div>';
      }

      function gridAria(state, curves) {
        return 'Load duration curve of the net load, sorted from the heaviest import to the ' +
          'heaviest export. ' + curves.map(function (c) {
            var p = curvePeaks(c.vals);
            return c.label + ': peak import ' + LAB.num(p.imp, 0) +
              ' kilowatt, peak export ' + LAB.num(p.exp, 0) + ' kilowatt';
          }).join('; ') + '.';
      }

      /* how much of a curve sits over a line, and the two peaks of it */
      function curveStats(vals) {
        var over = 0, under = 0;
        for (var i = 0; i < vals.length; i++) {
          if (vals[i] > GRID_LIMIT.imp) over++;
          if (-vals[i] > GRID_LIMIT.exp) under++;
        }
        var p = curvePeaks(vals);
        /* IN HOURS, NOT AS A SHARE (owner, 20 August). Every value here is a
           quarter hour, so a count divided by four IS the number of hours. */
        return { imp: p.imp, exp: p.exp, n: vals.length,
          overImpH: over / 4, overExpH: under / 4 };
      }

      function gridLegendHtml(state) {
        var curves = gridCurves(state);
        var rows = curves.map(function (c) {
          var st = curveStats(c.vals);
          return '<div class="res__legend-row">' +
            '<span class="v22-mark v22-mark--curve' + c.cls + '" aria-hidden="true"></span>' +
            '<span class="res__legend-name">' + esc22(c.label) + '</span>' +
            '<span class="res__legend-val">' + LAB.num(st.imp, 0) + ' kW</span>' +
            '<span class="res__legend-share">' + LAB.num(curveHours(c), 0) + ' h</span></div>';
        }).join('') +
        '<div class="res__legend-row">' +
          '<span class="v22-mark v22-mark--limimp" aria-hidden="true"></span>' +
          '<span class="res__legend-name">Import limit *</span>' +
          '<span class="res__legend-val">' + LAB.num(GRID_LIMIT.imp, 0) + ' kW</span>' +
          '<span class="res__legend-share"></span></div>' +
        '<div class="res__legend-row">' +
          '<span class="v22-mark v22-mark--limexp" aria-hidden="true"></span>' +
          '<span class="res__legend-name">Export limit *</span>' +
          '<span class="res__legend-val">' + LAB.num(GRID_LIMIT.exp, 0) + ' kW</span>' +
          '<span class="res__legend-share"></span></div>';
        return rows +
          '<p class="v22-note"><span aria-hidden="true">*</span> The two connection limits are ' +
          'filler: the workbook carries no contracted capacity. Everything else is measured, ' +
          'over the whole year.</p>';
      }

      /* THE KEY FIGURES. The two peaks the owner wants on every chart are the
         union of whatever curves are drawn; under a split each curve then gets
         its own pair, because comparing the two halves IS the reason to split. */
      function gridKfHtml(state) {
        var curves = gridCurves(state);
        var stats = curves.map(function (c) { return curveStats(c.vals); });
        var imp = Math.max.apply(null, stats.map(function (t) { return t.imp; }));
        var exp = Math.max.apply(null, stats.map(function (t) { return t.exp; }));
        var rows = [
          ['Peak import', imp, 'kW', 0],
          ['Peak export', exp, 'kW', 0]
        ];
        if (curves.length > 1) {
          curves.forEach(function (c, i) {
            rows.push([c.label + ' — peak import', stats[i].imp, 'kW', 0]);
            rows.push([c.label + ' — peak export', stats[i].exp, 'kW', 0]);
          });
        }
        rows.push(['Import limit *', GRID_LIMIT.imp, 'kW', 0]);
        rows.push(['Export limit *', GRID_LIMIT.exp, 'kW', 0]);
        rows.push(['Import limit used', (imp / GRID_LIMIT.imp) * 100, '%', 1]);
        rows.push(['Export limit used', (exp / GRID_LIMIT.exp) * 100, '%', 1]);
        /* HOURS, NOT PER CENT (owner, 20 August). A share needs a denominator
           to mean anything, and under a split the denominator moves: 1 % of
           daytime is not 1 % of nighttime and neither is 1 % of the year, so
           the three readings could not be compared with each other. An hour is
           the same hour on whichever curve it was measured, which is also what
           lets the two halves be ADDED here - the peaks two rows up take a
           maximum instead, because the peak of a whole is the larger of its
           halves while the time is the sum of them. */
        var overImpH = stats.reduce(function (a, t) { return a + t.overImpH; }, 0);
        var overExpH = stats.reduce(function (a, t) { return a + t.overExpH; }, 0);
        var hDec = function (v) { return v >= 10 ? 0 : v > 0 ? 1 : 0; };
        rows.push(['Time over import limit', overImpH, 'h', hDec(overImpH)]);
        rows.push(['Time over export limit', overExpH, 'h', hDec(overExpH)]);
        return '<div class="v22-kf"><h3 class="v22-kf__h">Key figures <span>' +
          esc22(GRID_PERIOD_BY[state.nperiod] ? GRID_PERIOD_BY[state.nperiod].label.toLowerCase() : 'year') +
          '</span></h3>' +
          rows.map(function (r) {
            return '<div class="v22-kf__row"><span class="v22-kf__label">' + esc22(r[0]) + '</span>' +
              '<span class="v22-kf__val">' + LAB.num(r[1], r[3]) +
              '<span class="v22-kf__unit">' + esc22(r[2]) + '</span></span></div>';
          }).join('') + '</div>';
      }

      /* read mode draws into these two, and they are empty until it does */
      function proReadoutHtml() {
        return '<span class="v22-guide" hidden aria-hidden="true"></span>' +
          '<div class="v22-read" hidden aria-hidden="true"></div>';
      }

      function proLegendHtml(sl, lay) {
        var i, rows;
        var mean = function (key) {
          var t = 0;
          for (i = 0; i < sl.n; i++) t += sl.series[key][i];
          return t / sl.n;
        };
        /* under Import/Export the picture IS the net panel, so the surface's
           own legend is the one that names its two sides */
        if (lay === 'net') return netRowsHtml();
        rows = SERIES.map(function (x) {
          return { cls: x.cls, label: PRO.labels[x.key], v: mean(x.key) };
        }).concat([{ cls: 'solar', label: PRO.labels.solar, v: mean('solar') }]);
        var total = rows.reduce(function (a, r) { return a + Math.abs(r.v); }, 0) || 1;
        return rows.map(function (r) {
          return '<div class="res__legend-row">' +
            '<span class="v22-mark v22-mark--' + r.cls + '" aria-hidden="true"></span>' +
            '<span class="res__legend-name">' + esc22(r.label) + '</span>' +
            '<span class="res__legend-val">' + LAB.num(r.v, 0) + ' kW</span>' +
            '<span class="res__legend-share">' + LAB.num((Math.abs(r.v) / total) * 100, 0) + ' %</span></div>';
        }).join('');
      }

      /* KEY FIGURES OFF THE SAME SLICE. Arithmetic on the window you are looking
         at and nothing else: no scaling factor, no invented deltas, which is
         what LAB.KPIS gives every other column. */
      /* THE NUMBERS ARE READ OFF THE RAW QUARTER HOURS, never off the buckets
         the picture is drawn from: a mean of two days has no peak in it and no
         export either. A year is 35 040 additions, which costs nothing. */
      function proStats(state) {
        var w = LAB.winOf(state);
        var i0 = Math.max(0, Math.round(w.d0 * PER_DAY));
        var i1 = Math.min(PRO.n, Math.max(i0 + 1, Math.round(w.d1 * PER_DAY)));
        var t = { dem: 0, sol: 0, imp: 0, exp: 0, peak: 0, trough: 0, self: 0, n: i1 - i0 };
        for (var i = i0; i < i1; i++) {
          var d = 0;
          for (var k = 0; k < SERIES.length; k++) d += PRO.series[SERIES[k].key][i];
          var pv = PRO.series.solar[i], nv = PRO.series.net[i];
          t.dem += d; t.sol += pv; t.self += Math.min(d, pv);
          if (nv > 0) t.imp += nv; else t.exp -= nv;
          if (nv > t.peak) t.peak = nv;
          if (nv < t.trough) t.trough = nv;
        }
        return t;
      }
      /* WHICH FIGURES BELONG TO WHICH VIEW (owner, 20 August). Variant 21 put
         the same eight numbers under all three Profiles views, which made the
         block a table of contents rather than a reading of the picture. A key
         figure now has to be ABOUT the graph above it:

           Import/Export   the net load alone - so the four grid numbers, and
                           nothing about consumption or production, which that
                           picture does not draw.
           Cons./Prod.     the two panels - so the four site numbers, and
                           nothing about the connection, which that picture
                           does not draw.
           Live            nothing at all. Live carries three panels and two
                           legends already; it is the view you watch, and a
                           column of numbers under it is the one thing it has
                           no room for. The other two views are where the
                           numbers live. */
      var PRO_KF = {
        net: { imported: 1, exported: 1, peakimp: 1, peakexp: 1 },
        split: { consumption: 1, production: 1, selfcons: 1, selfsuff: 1 },
      };
      function proKfHtml(state) {
        var keep = PRO_KF[proLayout(state)];
        if (!keep) return '';
        var t = proStats(state);
        var dem = t.dem, sol = t.sol, imp = t.imp, exp = t.exp,
          peak = t.peak, trough = t.trough, self = t.self;
        /* every value is a quarter hour, so kW * 0.25 = kWh */
        var mwh = function (total) { return total * 0.25 / 1000; };
        var rows = [
          ['consumption', 'Consumption', mwh(dem), 'MWh', 1],
          ['production', 'Production', mwh(sol), 'MWh', 1],
          ['imported', 'Imported', mwh(imp), 'MWh', 1],
          ['exported', 'Exported', mwh(exp), 'MWh', 1],
          ['peakimp', 'Peak import', peak, 'kW', 0],
          ['peakexp', 'Peak export', -trough, 'kW', 0],
          ['selfcons', 'Self-consumption', sol ? (self / sol) * 100 : 0, '%', 1],
          ['selfsuff', 'Self-sufficiency', dem ? (self / dem) * 100 : 0, '%', 1]
        ].filter(function (r) { return keep[r[0]]; }).map(function (r) { return r.slice(1); });
        return '<div class="v22-kf"><h3 class="v22-kf__h">Key figures <span>' +
          esc22(windowWords(state)) + '</span></h3>' +
          rows.map(function (r) {
            return '<div class="v22-kf__row"><span class="v22-kf__label">' + esc22(r[0]) + '</span>' +
              '<span class="v22-kf__val">' + LAB.num(r[1], r[3]) +
              '<span class="v22-kf__unit">' + esc22(r[2]) + '</span></span></div>';
          }).join('') + '</div>';
      }

      /* --------------------------------------------- the chart as a control */
      /* The x axis of the main chart is the window, drawn across a 400-wide
         viewBox with 6 px of padding at each end (model.js, chartGeom). That is
         all it takes to turn a pointer position into a day, and a day is all
         these three gestures need. */
      var CH_W = 400;
      /* WHICH PADDING THIS SVG WAS DRAWN ON. The real panels carry a 30-unit
         gutter for their y axis; the model's stand-in charts still have 6. A
         gesture is measured against the picture it started on, so the answer
         comes off the element rather than out of a constant. */
      function padOf(svg) {
        if (!svg || !svg.classList) return { l: STANDIN_PL, r: STANDIN_PR };
        /* the profile panels and the duration curve are both drawn on this
           variant's own gutter; only the model's stand-in still has 6 */
        return (svg.classList.contains('v22-svg') || svg.classList.contains('v22-ldc'))
          ? { l: PPL, r: PPR } : { l: STANDIN_PL, r: STANDIN_PR };
      }

      /* WHERE THE THREE MODES BELONG: wherever the chart has a period at all,
         which is everywhere except Flows. Not the same test as the time bar,
         which also wants a year behind it (Live has none, and a year is what a
         time bar draws) - but zoom and pan work on whatever window is current,
         week or year, and refusing them on Live would hide the whole feature
         behind a view change on the variant's own opening screen. */
      function canDrive(state) { return appliesIn('period', state); }

      /* THE NODES ARE NOT KEPT. Every change of window repaints the result
         surface, which replaces the chart's <svg> and its box - so a drag that
         held a reference to either would, from its second frame on, be
         measuring a detached node whose rectangle is all zeros. Both are
         re-queried on every move instead. */
      function chartSvgEl() { return resEl.querySelector('.res__chart svg.res__svg'); }
      function chartBoxEl() { return resEl.querySelector('.res__chart'); }
      function extraGuideEl() { return resEl.querySelector('.v22-extra .v22-guide'); }
      /* THE PICTURE IS IN TWO BOXES since the net panel moved under the legend.
         Both are drawn on the same 400-wide viewBox with the same padding, so a
         day is in the same place in either, and a gesture started in one is
         measured the same way as one started in the other. Everything below
         keeps the SELECTOR rather than the node: the surface is repainted on
         every window change and a held reference goes stale mid-drag. */
      var PIC_SEL = '.res__chart, .v22-extra';
      function picSelOf(target) {
        var el = target && target.closest && target.closest(PIC_SEL);
        if (!el) return null;
        return el.classList.contains('v22-extra') ? '.v22-extra' : '.res__chart';
      }
      function picBoxEl(sel) { return resEl.querySelector(sel); }
      function picSvgEl(sel) { return resEl.querySelector(sel + ' svg.res__svg'); }

      function chartDayAt(svg, clientX) {
        var r = svg.getBoundingClientRect();
        var fx = ((clientX - r.left) / Math.max(1, r.width)) * CH_W;
        var pad = padOf(svg);
        var f = (fx - pad.l) / (CH_W - pad.l - pad.r);
        var w = LAB.winOf(ctx.state);
        return w.d0 + Math.max(0, Math.min(1, f)) * (w.d1 - w.d0);
      }
      function chartFractionAt(svg, clientX) {
        var r = svg.getBoundingClientRect();
        var fx = ((clientX - r.left) / Math.max(1, r.width)) * CH_W;
        var pad = padOf(svg);
        return Math.max(0, Math.min(1, (fx - pad.l) / (CH_W - pad.l - pad.r)));
      }

      var gdrag = null;              // {mode, x0, f0, day0, w} while a gesture runs

      /* READ MODE ON THE REAL PANELS. The model's own hover belongs to the
         model's own markup, which is gone here, so this variant draws its own:
         one guide line across both panels and one box listing the moment. Same
         shape as the model's, on this variant's own classes. */
      function proReadAt(clientX) {
        var box = chartBoxEl();
        var svg = chartSvgEl();
        if (!box || !svg) return;
        var lay = proLayout(ctx.state);
        if (!lay) return;
        var guide = box.querySelector('.v22-guide');
        var read = box.querySelector('.v22-read');
        var guide2 = extraGuideEl();
        if (!guide || !read) return;
        var f = chartFractionAt(svg, clientX);
        var sl = proSlice(ctx.state, 200);
        var k = Math.max(0, Math.min(sl.n - 1, Math.round(f * (sl.n - 1))));
        var day = proDayAt(sl, k);
        var pct = ((PPL + (k / Math.max(1, sl.n - 1)) * (PW - PPL - PPR)) / PW) * 100;
        guide.style.left = pct + '%';
        guide.hidden = false;
        /* the same moment, marked on the panel below the legend too */
        if (guide2) { guide2.style.left = pct + '%'; guide2.hidden = false; }
        /* the six series, and then the net - the panel is on screen now, so
           the moment is not read out fully without it. Import and export are
           the one place in this variant where the sign IS the reading, so the
           row is named for the direction rather than printed as a minus. */
        var nv = sl.series.net[k];
        var rows = SERIES.map(function (x) { return { cls: x.cls, label: PRO.labels[x.key], v: sl.series[x.key][k] }; })
          .concat([
            { cls: 'solar', label: PRO.labels.solar, v: sl.series.solar[k] },
            { cls: nv >= 0 ? 'import' : 'export', label: nv >= 0 ? 'Import' : 'Export', v: Math.abs(nv) },
          ]);
        read.innerHTML = '<span class="v22-read__when">' + esc22(whenWords(day, sl.d1 - sl.d0)) + '</span>' +
          rows.map(function (r) {
            return '<span class="v22-read__row"><span class="v22-mark v22-mark--' + r.cls + '"></span>' +
              '<span class="v22-read__name">' + esc22(r.label) + '</span>' +
              '<span class="v22-read__val">' + LAB.num(r.v, 0) + ' kW</span></span>';
          }).join('');
        read.hidden = false;
        /* keep the box inside the column: it flips to the left half when the
           pointer is past the middle */
        read.dataset.side = pct > 55 ? 'left' : 'right';
        read.style.left = pct > 55 ? 'auto' : (pct + 2) + '%';
        read.style.right = pct > 55 ? (100 - pct + 2) + '%' : 'auto';
      }
      function proReadOff() {
        var box = chartBoxEl();
        var guide2 = extraGuideEl();
        if (guide2) guide2.hidden = true;
        if (!box) return;
        var guide = box.querySelector('.v22-guide');
        var read = box.querySelector('.v22-read');
        if (guide) guide.hidden = true;
        if (read) read.hidden = true;
      }

      function onChartDown(e) {
        var mode = curMode();
        if (mode === 'read') return;
        /* GRID DRAGS ITS OWN AXIS. The same two gestures on a different
           quantity: the window being moved is a range of SHARE, not of days, so
           it never touches the state and repaints nothing but the chart. */
        if (isGrid(ctx.state)) {
          var gbox = e.target.closest && e.target.closest('.res__chart');
          var gsvg = gbox && gbox.querySelector('svg.res__svg');
          if (!gbox || !gsvg) return;
          e.preventDefault();
          var gw = gzWindow(gridCurves(ctx.state));
          gdrag = { grid: true, mode: mode, h0: gzAt(gsvg, e.clientX, gw), w: gw,
            max: curvesMaxHours(gridCurves(ctx.state)) };
          if (mode === 'zoom') {
            var t = gFrac(gsvg, e.clientX);
            showBand(gbox, gsvg, t, t);
          }
          document.addEventListener('pointermove', onChartMove);
          document.addEventListener('pointerup', onChartUp);
          return;
        }
        var sel = picSelOf(e.target);
        if (!sel || !canDrive(ctx.state)) return;
        var svg = picSvgEl(sel);
        if (!svg) return;
        e.preventDefault();
        gdrag = {
          mode: mode, x0: e.clientX,
          f0: chartFractionAt(svg, e.clientX),
          day0: chartDayAt(svg, e.clientX),
          w: LAB.winOf(ctx.state),
          sel: sel,
        };
        /* the band is drawn in the box the drag started in, so it stays under
           the pointer whichever panel that was */
        if (mode === 'zoom') showBand(picBoxEl(sel), svg, gdrag.f0, gdrag.f0);
        document.addEventListener('pointermove', onChartMove);
        document.addEventListener('pointerup', onChartUp);
      }

      /* the rubber band, so a zoom drag shows what it is about to take.
         NOT `.v22-band`: this variant's own stacked areas are paths on that
         class, so the lookup used to find `v22-band--base` inside the chart,
         style a path that ignores left/width, and then delete it on the way
         out. The overlay owns a name nothing else answers to, and the lookup
         is scoped to the box's own children on top of that. */
      function showBand(box, svg, fa, fb) {
        var el = box.querySelector(':scope > .v22-zoomband');
        if (!el) {
          el = document.createElement('span');
          el.className = 'v22-zoomband';
          el.setAttribute('aria-hidden', 'true');
          box.appendChild(el);
        }
        var lo = Math.min(fa, fb), hi = Math.max(fa, fb);
        var pad = padOf(svg);
        var pl = pad.l / CH_W * 100, pw = (CH_W - pad.l - pad.r) / CH_W * 100;
        el.style.left = (pl + lo * pw) + '%';
        el.style.width = ((hi - lo) * pw) + '%';
        el.dataset.dir = fb < fa ? 'out' : 'in';
      }
      function hideBand() {
        var els = root.querySelectorAll('.v22-zoomband');
        for (var i = 0; i < els.length; i++) els[i].remove();
      }

      /* THE YEAR SLIDES UNDER THE FRAME. Grab a day and it stays under the
         pointer: on every move the window is shifted so that the day picked up
         at the start is where the pointer is now. Written that way and not as
         "shift by the distance dragged" because the chart is redrawn between
         moves - after the first one, a distance measured against the original
         window is a distance against a picture that is no longer there. This
         form corrects itself from whatever is on screen at the time, and it is
         also what a hand on paper does. */
      function panTo(clientX, force) {
        var svg = gdrag ? (picSvgEl(gdrag.sel) || chartSvgEl()) : null;
        if (!svg || !gdrag) return;
        var w = LAB.winOf(ctx.state);
        var span = w.d1 - w.d0;
        var under = w.d0 + chartFractionAt(svg, clientX) * span;
        var shift = gdrag.day0 - under;
        var d0 = w.d0 + shift, d1 = w.d1 + shift;
        if (d0 < 0) { d0 = 0; d1 = span; }
        if (d1 > 365) { d1 = 365; d0 = 365 - span; }
        setWindow(d0, d1, force);
      }
      function onChartMove(e) {
        if (!gdrag) return;
        if (gdrag.grid) {
          var gbox = chartBoxEl();
          var gsvg = gbox && gbox.querySelector('svg.res__svg');
          if (!gbox || !gsvg) return;
          if (gdrag.mode === 'pan') {
            /* the hour under the finger stays under the finger */
            var now = gzWindow(gridCurves(ctx.state));
            var pspan = gdrag.w.h1 - gdrag.w.h0;
            var under = gzAt(gsvg, e.clientX, now);
            var a = now.h0 + (gdrag.h0 - under);
            if (a < 0) a = 0;
            if (a + pspan > gdrag.max) a = gdrag.max - pspan;
            gzSet(a, a + pspan, gdrag.max);
            repaintGrid();
            return;
          }
          showBand(gbox, gsvg, gFrac0(gdrag), gFrac(gsvg, e.clientX));
          return;
        }
        if (gdrag.mode === 'pan') { panTo(e.clientX); return; }
        var svg = picSvgEl(gdrag.sel);
        var box = picBoxEl(gdrag.sel);
        if (svg && box) showBand(box, svg, gdrag.f0, chartFractionAt(svg, e.clientX));
      }

      function onChartUp(e) {
        document.removeEventListener('pointermove', onChartMove);
        document.removeEventListener('pointerup', onChartUp);
        if (!gdrag) return;
        if (gdrag.grid) {
          var gd = gdrag;
          gdrag = null;
          hideBand();
          var gbox = chartBoxEl();
          var gsvg = gbox && gbox.querySelector('svg.res__svg');
          if (!gsvg || gd.mode === 'pan') return;
          var t0 = gFrac0(gd), t1 = gFrac(gsvg, e.clientX);
          if (Math.abs(t1 - t0) < 0.02) return;          /* a press, not a drag */
          var wspan = gd.w.h1 - gd.w.h0;
          if (t1 > t0) {
            gzSet(gd.w.h0 + Math.min(t0, t1) * wspan, gd.w.h0 + Math.max(t0, t1) * wspan, gd.max);
          } else {
            /* the exact inverse, as on the profile: what is on screen now
               shrinks into the box you dragged back across */
            var frac = Math.max(0.04, Math.abs(t1 - t0));
            var span2 = wspan / frac;
            var a = gd.w.h0 - Math.min(t0, t1) * span2;
            if (a < 0) a = 0;
            if (a + span2 > gd.max) a = Math.max(0, gd.max - span2);
            gzSet(a, Math.min(gd.max, a + span2), gd.max);
          }
          repaintGrid();
          return;
        }
        var d = gdrag;
        gdrag = null;
        hideBand();
        if (d.mode === 'pan') {
          /* The last position always lands: setWindow drops frames while a drag
             is running (it repaints the whole result surface), and without this
             the pan would stop wherever the last frame happened to be. */
          gdrag = d;
          panTo(e.clientX, true);
          gdrag = null;
          commitWindow();
          return;
        }

        var upSvg = picSvgEl(d.sel) || chartSvgEl();
        if (!upSvg) return;
        var f1 = chartFractionAt(upSvg, e.clientX);
        var span = d.w.d1 - d.w.d0;
        var da = d.w.d0 + Math.min(d.f0, f1) * span;
        var db = d.w.d0 + Math.max(d.f0, f1) * span;
        if (Math.abs(f1 - d.f0) < 0.02) return;      /* a press, not a drag */

        if (f1 > d.f0) {
          /* RIGHT AND DOWN: what you dragged across becomes the whole width */
          setWindow(da, db, true);
        } else {
          /* LEFT AND UP: the exact inverse. What is on screen now shrinks into
             the box you dragged, so dragging back across the same distance
             undoes the zoom that made it. */
          var fa = Math.min(d.f0, f1), fb = Math.max(d.f0, f1);
          var frac = Math.max(0.04, fb - fa);
          var span2 = span / frac;
          var d0 = d.w.d0 - fa * span2;
          var d1 = d0 + span2;
          if (d0 < 0) { d0 = 0; d1 = Math.min(365, span2); }
          if (d1 > 365) { d1 = 365; d0 = Math.max(0, 365 - span2); }
          setWindow(d0, d1, true);
        }
        commitWindow();
      }

      /* DOUBLE-CLICK IN ZOOM MODE PUTS THE WHOLE YEAR BACK. Zoom is the one
         mode that can strand you: drag in far enough and the way out is
         several drags back, or a trip to the Period panel. The gesture is free
         here - the two presses of a double-click are each a zero-distance drag
         and onChartUp already discards those as "a press, not a drag" - so
         nothing had to be taken away to make room for it.

         It writes the PERIOD and not a 0-365 window on purpose. A window that
         happens to span the year is not the same state as the Year period:
         periodIdOf only matches options that carry an explicit window, so a
         dragged 0-365 would leave the Period cell reading a date phrase. This
         way the cell reads "Year" - which is what "reset the period" means.
         On Live, whose periods are a week and a day, there is no Year to land
         on and the cell falls back to naming the range; that case was already
         in optOf and is left as it is. */
      function onChartDbl(e) {
        if (isGrid(ctx.state)) {
          if (curMode() !== 'zoom') return;
          if (!e.target.closest || !e.target.closest('.res__chart')) return;
          e.preventDefault();
          gdrag = null;
          hideBand();
          if (!gzoom) return;
          gzReset();
          repaintGrid();
          return;
        }
        if (curMode() !== 'zoom') return;
        if (!picSelOf(e.target)) return;
        if (!canDrive(ctx.state)) return;
        e.preventDefault();
        /* the second press left a drag half-open in some orders of events */
        gdrag = null;
        hideBand();
        if (ctx.state.nperiod === 'year') return;    /* already there */
        ctx.set(CS.periodPatch('year'));
        commitWindow();
      }

      /* --------------------------------------------------- the time bar -- */

      /* WHERE THE TIME BAR BELONGS: wherever the year is one of the periods
         you could be looking at. The owner asked for it "in the year graph",
         and the first cut read that as "only while the year is showing" — but
         then Summer day had a bar and Summer week did not, which is a rule no
         reader can hold. Reading it as "wherever a year exists" gives one line
         that holds: every period in the base set and in the detail set is a
         window on the model year, and the strip is that year drawn out.

         Live is the exception, and it should be: its two periods are a week
         and a day, there is no year behind them, and a range dragged out of one
         would be a range Live cannot name. */
      function showNav(state) {
        /* THE X AXIS IS NOT TIME on a duration curve - it is the share of the
           period - so a time bar under it would be a ruler for an axis that is
           not there. The period still applies; it is chosen in its own cell. */
        if (isTotals(state) || isGrid(state)) return false;
        return appliesIn('period', state) &&
          CS.periodSetFor(state.nchart, state.view).indexOf('year') >= 0;
      }
      function windowWords(state) {
        return winWords(LAB.winOf(state));
      }
      function winWords(w) {
        return LAB.windowLabel(w).replace(/^over /, '');
      }
      /* where a day sits across the strip, as a percentage — the same geometry
         the model's own drawing uses (a 400-wide viewBox with 6 px of padding
         at each end, stretched to whatever width the column gives it) */
      function navPct(day) {
        return ((6 + (day / 365) * 388) / 400 * 100).toFixed(3) + '%';
      }

      function navHtml(state) {
        var words = windowWords(state);
        var w = LAB.winOf(state);
        return '<div class="v22-nav">' +
          '<div class="v22-nav__strip" tabindex="0" role="group"' +
          ' aria-label="Time range: ' + esc(words) +
          '. Drag either end to trim the range, or the middle to move it through the year.' +
          ' Arrow keys move it by a day, Page Up and Page Down by a week, plus and minus zoom,' +
          ' Home shows the whole year.">' +
          LAB.navSvg(state, { h: 34, ticks: true }) +
          /* EVERYTHING OUTSIDE THE RANGE IS DIMMED. A ground colour alone could
             not carry this — white against the strip's grey measured 1.13:1,
             and in the dark theme 1.11:1, which is no difference at all. So the
             months you are NOT looking at are covered by the house backdrop,
             the same scrim a modal puts over the page, and what is left bright
             is the range. Inside and outside now sit about two to one apart in
             either theme, and the lines outside stay readable through it. */
          '<span class="v22-nav__mask" style="left:0;width:' + navPct(w.d0) + '" aria-hidden="true"></span>' +
          '<span class="v22-nav__mask" style="left:' + navPct(w.d1) + ';right:0" aria-hidden="true"></span>' +
          /* the two ends, drawn as things you can take hold of. They are only a
             picture: the hit test is done on the pointer's day, so a grip that
             is 3 px wide still has 10 px of reach on either side. */
          '<span class="v22-nav__grip" style="left:' + navPct(w.d0) + '" aria-hidden="true"></span>' +
          '<span class="v22-nav__grip" style="left:' + navPct(w.d1) + '" aria-hidden="true"></span>' +
          '</div></div>';
        /* Nothing else in this row. There was a line of dates under the strip
           and then a button beside it; both are gone.

           The dates were a third copy of what the Showing sentence and the
           Period cell already say. The button — "show the whole year" — was
           worse than redundant: it only existed while a range was set, so the
           moment a drag created one the button appeared, the strip lost 32 px
           of width to it, and every day under the pointer moved. The range
           jumped away from the cursor mid-drag. A control that changes the
           geometry of the thing it sits next to cannot live next to it.

           The whole year is still one keystroke (Home on the strip) or one
           choice away (Year, in the Period panel). */
      }

      /* About one repaint per frame while dragging: every window change redraws
         the chart, the legend, the key figures and the strip itself, and a
         pointer fires far more often than that is worth. Throttled on the clock
         rather than on requestAnimationFrame on purpose — rAF does not fire at
         all in a tab that is not being drawn, which makes the whole interaction
         untestable from a script, and the last position is always applied with
         `force` when the pointer comes up, so nothing is ever lost. */
      var pendingWin = null;
      var lastWinAt = 0;
      var navFocus = false;          // the strip had focus when it was rebuilt
      var dragFrom = null;           // {mode, grab, d0, d1} while a brush drag runs

      var winTimer = 0;
      function setWindow(d0, d1, force) {
        var now = Date.now();
        if (!force && now - lastWinAt < 16) {
          /* skipped this one, but never dropped: a trailing flush draws the
             last position the pointer reached if it then stands still */
          pendingWin = { d0: d0, d1: d1 };
          if (!winTimer) winTimer = setTimeout(function () { winTimer = 0; flushWindow(); }, 20);
          return;
        }
        lastWinAt = now;
        pendingWin = null;
        ctx.set({ win: { d0: d0, d1: d1 }, nperiod: null });
      }
      function flushWindow() {
        if (!pendingWin || !alive) return;
        var p = pendingWin;
        setWindow(p.d0, p.d1, true);
      }
      /* A dragged range is committed the moment the pointer or the key is
         released: there is no panel to close and nothing to cancel, so the
         preview-then-commit contract collapses into one act — but the
         calculate band still has to learn that the inputs moved. */
      function commitWindow() {
        if (!sameSel(ctx.state, committed)) {
          clearTimeout(calcTimer);
          calcNote = 'stale';
        }
        committed = ctx.state;
        sync();
      }
      function navSvgEl() { return root.querySelector('.v22-nav__strip svg'); }

      /* WHAT A DRAG DOES (owner, 17 August, correcting the first cut). The
         first version threw the range away and started a new one wherever you
         pressed, which made every touch of the strip a fresh selection. It is a
         BRUSH now, with three places to take hold of it:

           the left end    moves that end only — trim or extend the start
           the right end   the same at the other end
           the middle      moves the whole range through the year, keeping its
                           width, so a week found in March can be walked to July

         Press anywhere else on the strip and nothing happens at all. Trimming
         an end all the way out lands it on 1 January or 31 December, which is
         how a range is set back to the beginning or the end of the year. */
      var GRAB_PX = 10;

      function zoneAt(svg, clientX) {
        var w = LAB.winOf(ctx.state);
        var day = LAB.navDayAt(svg, clientX);
        var r = svg.getBoundingClientRect();
        var perDay = (r.width * (388 / 400)) / 365;
        var bandPx = (w.d1 - w.d0) * perDay;
        /* A week of the year is eight pixels wide on this strip. With a fixed
           10 px reach the two ends would swallow the whole band and there would
           be no middle left to take hold of — so on a narrow band the ends give
           way to the middle, and moving it stays possible at every width. The
           cost is that trimming a very narrow range is fiddly; zooming out
           first, or the plus and minus keys, is the way through that. */
        var reach = Math.min(GRAB_PX, bandPx * 0.3);
        var dL = Math.abs(day - w.d0) * perDay;
        var dR = Math.abs(day - w.d1) * perDay;
        var slop = 4 / perDay;             /* a narrow band is grabbable just outside it */
        var mode = null;
        if (dL <= reach || dR <= reach) mode = dL <= dR ? 'left' : 'right';
        else if (day > w.d0 - slop && day < w.d1 + slop) mode = 'move';
        return { mode: mode, day: day, w: w };
      }

      function onNavDown(e) {
        var strip = e.target.closest && e.target.closest('.v22-nav__strip');
        if (!strip) return;
        var svg = strip.querySelector('svg');
        if (!svg) return;
        var z = zoneAt(svg, e.clientX);
        if (!z.mode) return;                 /* outside the range: no reselection */
        e.preventDefault();
        strip.focus();
        navFocus = true;
        dragFrom = { mode: z.mode, grab: z.day, d0: z.w.d0, d1: z.w.d1 };
        document.addEventListener('pointermove', onNavMove);
        document.addEventListener('pointerup', onNavUp);
      }

      function applyDrag(day, force) {
        var d = dragFrom;
        var d0 = d.d0, d1 = d.d1;
        if (d.mode === 'left') {
          d0 = Math.max(0, Math.min(day, d.d1 - 0.75));
        } else if (d.mode === 'right') {
          d1 = Math.min(365, Math.max(day, d.d0 + 0.75));
        } else {
          var span = d.d1 - d.d0;
          d0 = d.d0 + (day - d.grab);
          d1 = d0 + span;
          if (d0 < 0) { d0 = 0; d1 = span; }
          if (d1 > 365) { d1 = 365; d0 = 365 - span; }
        }
        setWindow(d0, d1, force);
      }
      function onNavMove(e) {
        if (!dragFrom) return;
        var svg = navSvgEl();
        if (!svg) return;
        applyDrag(LAB.navDayAt(svg, e.clientX));
      }
      function onNavUp(e) {
        document.removeEventListener('pointermove', onNavMove);
        document.removeEventListener('pointerup', onNavUp);
        if (!dragFrom) return;
        var svg = navSvgEl();
        if (svg) applyDrag(LAB.navDayAt(svg, e.clientX), true);
        dragFrom = null;
        commitWindow();
      }

      /* the cursor says which of the three the pointer is over */
      function onNavHover(e) {
        var strip = e.target.closest && e.target.closest('.v22-nav__strip');
        if (!strip) return;
        var svg = strip.querySelector('svg');
        if (!svg || dragFrom) return;
        var mode = zoneAt(svg, e.clientX).mode;
        strip.style.cursor = mode === 'move' ? 'grab' : mode ? 'ew-resize' : 'default';
      }

      function onNavKey(e) {
        var strip = e.target.closest && e.target.closest('.v22-nav__strip');
        if (!strip) return;
        var w = LAB.winOf(ctx.state);
        var span = w.d1 - w.d0;
        var d0 = w.d0, d1 = w.d1, step = 1, known = true;
        if (e.key === 'PageUp' || e.key === 'PageDown') step = 7;
        if (e.key === 'ArrowLeft' || e.key === 'PageDown') { d0 -= step; d1 -= step; }
        else if (e.key === 'ArrowRight' || e.key === 'PageUp') { d0 += step; d1 += step; }
        else if (e.key === 'Home') { d0 = 0; d1 = 365; }
        else if (e.key === 'End') { d0 = 365 - span; d1 = 365; }
        else if (e.key === '+' || e.key === '=') { d0 += span * 0.15; d1 -= span * 0.15; }
        else if (e.key === '-' || e.key === '_') { d0 -= span * 0.15; d1 += span * 0.15; }
        else known = false;
        if (!known) return;
        e.preventDefault();
        if (d0 < 0) { d1 = Math.min(365, d1 - d0); d0 = 0; }
        if (d1 > 365) { d0 = Math.max(0, d0 - (d1 - 365)); d1 = 365; }
        navFocus = true;
        setWindow(d0, d1, true);
        commitWindow();
      }

      /* ------------------------------------------------ commit and preview -- */

      function restoreCommitted() {
        if (sameSel(ctx.state, committed)) return;
        /* the chart brings its base and therefore its mode; period clears win */
        ctx.set(Object.assign(withDeps(CS.patchFor(committed.nchart, committed.mode), committed), {
          period: committed.period,
          carrier: committed.carrier,
          resolution: committed.resolution,
        }));
      }

      function preview(dim, optId) {
        if (ctx.state[keyOf(dim)] === optId) return;
        ctx.set(patchOf(dim, optId, ctx.state));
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
        if (ctx.state[keyOf(dim)] !== optId) ctx.set(patchOf(dim, optId, ctx.state));
        commitCurrent();
      }

      /* ------------------------------------------------------- the panels -- */
      /* One shape for all five dimensions: an icon-above-word gallery. No hint
         row (the contract is still in force and still in the aria-labels), and
         since variant 3 the resolution has no stepper strip either. */

      /* One tile. `dim` travels with the tile rather than being read from
         whichever panel is open, because in this variant chart tiles also live
         inside the SEARCH panel — see optDimOf(). */
      function optHtml(o, on, away, mode, dim) {
        /* a dead option keeps its place, its icon and its word, and answers
           for itself: aria-disabled rather than the disabled attribute, so it
           still takes the roving tabstop and can still be read out */
        var off = dim === 'mode' && !modeAvailable(o.id);
        return '<button type="button" class="v22-opt" role="option" data-opt="' + o.id + '"' +
          ' aria-selected="' + on + '" tabindex="-1"' +
          (off ? ' data-off="yes" aria-disabled="true" data-tip="Not available"' +
            ' aria-label="' + esc(o.label) + ' — not available: no charts are drawn for it yet"' : '') +
          (away ? ' data-away="yes" aria-label="' + esc(o.label) + ' — a ' +
            esc(CS.modeById(CS.modeFor(o.id, mode)).label) +
            ' chart; picking it switches Mode with it"' : '') +
          '><span class="v22-opt__ic">' + icon15(o.icon, 20) + '</span>' +
          '<span class="v22-opt__w">' + esc(o.label) +
          (on ? '<span class="v22-opt__check">' + LAB.icon('check', 12) + '</span>' : '') +
          '</span></button>';
      }

      function buildPanel(dim) {
        var info = DIM[dim];
        var state = ctx.state;
        var opts = optionsOf(dim, state);
        var key = keyOf(dim);
        /* A list that changes under you has to say what it is a list of, so the
           chart heading carries the mode whose charts these are, and the view
           heading carries the chart whose views they are.

           What is NOT here any more (owner, 17 August): the footnote counting
           the charts under other modes. The gallery at the top of Search shows
           them instead of counting them. */
        var heading = info.panel;
        if (dim === 'chart') heading += ' — ' + CS.modeById(state.mode).label;
        if (dim === 'view') heading += ' — ' + optOf('chart', state.nchart, state).label;
        panelHost.innerHTML = '<div class="v22-pane" data-kind="' + info.kind + '" data-dim="' + dim + '">' +
          '<h3 class="v22-pane__h">' + esc(heading) + '</h3>' +
          '<div class="v22-opts" role="listbox" data-optdim="' + dim + '"' +
          ' aria-label="' + esc(heading) + '">' +
          opts.map(function (o) {
            return optHtml(o, committed[key] === o.id, false, state.mode, dim);
          }).join('') + '</div></div>';
        /* the shared tooltip, never the native title */
        panelHost.querySelectorAll('[data-tip]').forEach(function (el) {
          LAB.tip.attach(el, el.getAttribute('data-tip'));
        });
      }

      /* A DEAD OPTION IS DEAD ON EVERY PATH. Variant 14 previews on hover and
         on focus as well as committing on click, so guarding the click alone
         would leave a mode that switches when the pointer merely crosses it -
         the worst of both. One test, asked in all three places. */
      function deadOpt(el) { return !!(el && el.getAttribute('aria-disabled') === 'true'); }

      /* ------------------------------------------------------- the search -- */

      /* ---- THE SEARCH MAY ONLY OFFER WHAT THIS COLUMN CAN REACH ------------
         (owner, 20 August.) Variant 21's search was a hole straight through
         variant 21's own dead-mode guard. It listed the key figures of all
         THREE modes out of LAB.KPIS, and the row for "CO2 emitted" carried
         CS.patchForMode('green', ...) - so one click put the column on the CO2
         chart, in the Sustainability mode, drawing the lab's stand-in, while
         the Mode panel behind it still said that mode was Not available and
         struck its name through. Everything MODE_OFF was built to prevent, one
         keystroke away.

         Closing that alone would have emptied the whole category, because the
         other six rows were no better: LAB.KPIS.energy is drawn by kfHtml, and
         once variant 22 took the key figures off Live, Totals and Flows, kfHtml
         is reachable on the cost and CO2 charts only - which is to say nowhere.
         Six rows naming numbers this column never prints.

         So the list is rebuilt out of what the column actually draws, and every
         row goes to the picture that draws it. Nothing here can reach a mode
         that is out of service, because every destination is an Energy chart.

         WHAT IS DELIBERATELY NOT HERE: Grid's per-curve rows ("Daytime - peak
         import"), which exist only while a split period is chosen. Search
         offers the standing catalogue, not the current state's variations - it
         may be less than everything, but it may not be untrue. */
      var KF_HOMES = [
        { label: 'Consumption', chart: 'profiles', view: 'consprod', where: 'Cons./Prod.' },
        { label: 'Production', chart: 'profiles', view: 'consprod', where: 'Cons./Prod.' },
        { label: 'Self-consumption', chart: 'profiles', view: 'consprod', where: 'Cons./Prod.' },
        { label: 'Self-sufficiency', chart: 'profiles', view: 'consprod', where: 'Cons./Prod.' },
        /* The two peaks are printed on Grid as well. One row each, sent to
           Import/Export, where they sit beside Imported and Exported and make
           one group of four; Grid's own list is then the six limit rows, which
           are its alone. Two rows called "Peak import" would be true and
           useless. */
        { label: 'Imported', chart: 'profiles', view: 'imexp', where: 'Import/Export' },
        { label: 'Exported', chart: 'profiles', view: 'imexp', where: 'Import/Export' },
        { label: 'Peak import', chart: 'profiles', view: 'imexp', where: 'Import/Export' },
        { label: 'Peak export', chart: 'profiles', view: 'imexp', where: 'Import/Export' },
        { label: 'Import limit', chart: 'grid', view: null, where: 'Grid' },
        { label: 'Export limit', chart: 'grid', view: null, where: 'Grid' },
        { label: 'Import limit used', chart: 'grid', view: null, where: 'Grid' },
        { label: 'Export limit used', chart: 'grid', view: null, where: 'Grid' },
        { label: 'Time over import limit', chart: 'grid', view: null, where: 'Grid' },
        { label: 'Time over export limit', chart: 'grid', view: null, where: 'Grid' },
      ];
      /* the same two steps the Chart and View cells take, in one go: the chart
         with everything that depends on it, then the view, then the period the
         new view allows. A destination whose mode is out of service returns
         null and the row is never built - which is the guard, in one place. */
      function kfPatch(home, state) {
        var mode = CS.modeFor(home.chart, state.mode);
        if (!modeAvailable(mode) || DROPPED[home.chart]) return null;
        var patch = withDeps(CS.patchFor(home.chart, mode), state);
        if (home.view) { patch.view = home.view; patch = withPeriod(patch, state); }
        return patch;
      }
      function kfIsOn(home, state) {
        return state.nchart === home.chart && (!home.view || state.view === home.view);
      }

      /* THE SERIES THE PICTURE IS ACTUALLY MADE OF. This used to be
         LAB.metrics(state).rows - the model's stand-in, two rows called
         "Electricity demand" and "Solar production" - while the column in front
         of the reader was drawing six real series under six other names. Same
         rule as above: the list is the legend that is on screen. */
      function seriesRows(state) {
        if (!PRO) {
          return LAB.metrics(state).rows.map(function (r) {
            return { label: r.name, mark: { shape: r.shape, slot: r.slot } };
          });
        }
        if (isTotals(state)) {
          var rows = [];
          totSpec(state).bars.forEach(function (b) {
            b.parts.forEach(function (pt) { rows.push({ label: pt.label, cls: pt.cls }); });
          });
          return rows;
        }
        if (isFlows(state)) {
          var f = flowSpec(state);
          return f.src.concat(f.dst).map(function (n) { return { label: n.label, cls: n.cls }; });
        }
        if (isGrid(state)) {
          return gridCurves(state).map(function (c) {
            return { label: c.label, cls: 'curve' + c.cls };
          }).concat([
            { label: 'Import limit', cls: 'limimp' },
            { label: 'Export limit', cls: 'limexp' },
          ]);
        }
        var lay = proLayout(state);
        if (!lay) return [];
        var out = lay === 'net' ? [] : SERIES.map(function (x) {
          return { label: PRO.labels[x.key], cls: x.cls };
        }).concat([{ label: PRO.labels.solar, cls: 'solar' }]);
        /* Live and Import/Export both carry the net panel, and it has two rows
           of its own that no other legend names */
        if (lay !== 'split') {
          out = out.concat([
            { label: 'Imported', cls: 'netimport' },
            { label: 'Exported', cls: 'netexport' },
          ]);
        }
        return out;
      }

      function buildSearchItems(q) {
        var state = ctx.state;
        var items = [];
        /* THE CHARTS ARE BACK IN THE LIST (owner, 17 August), as they were in
           variant 7: this mode's charts, as rows, above the key figures. The
           gallery variant 10 put at the top of this panel is gone with them, so
           there is one kind of thing here in one shape again. */
        chartsIn(state.mode).forEach(function (c) {
          items.push({
            label: c.label, type: 'Chart', icon: c.icon,
            on: state.nchart === c.id, act: CS.patchFor(c.id, state.mode),
          });
        });
        KF_HOMES.forEach(function (home) {
          var act = kfPatch(home, state);
          if (!act) return;
          items.push({
            label: home.label, type: 'Key figure \u00b7 ' + home.where,
            icon: CS.byId(home.chart).icon,
            on: kfIsOn(home, state), act: act,
          });
        });
        seriesRows(state).forEach(function (r) {
          items.push({ label: r.label, type: 'Chart series', cls: r.cls, mark: r.mark, on: true, act: null });
        });
        var needle = norm(q.trim());
        if (!needle) return items;
        return items.filter(function (it) { return norm(it.label).indexOf(needle) >= 0; });
      }

      function renderSearchRows() {
        var list = panelHost.querySelector('.v22-slist');
        if (!list) return;
        searchItems = buildSearchItems(searchQ);
        if (searchHi >= searchItems.length) searchHi = Math.max(0, searchItems.length - 1);
        if (!searchItems.length) {
          list.innerHTML = '<p class="v22-snone">No matches.</p>';
        } else {
          list.innerHTML = searchItems.map(function (it, i) {
            var ic = it.icon
              ? CS.icon(it.icon, 16)
              : it.cls
                /* the series swatch is the SAME square the legend draws, so a
                   row in here and the row it is about are one colour */
                ? '<span class="v22-mark v22-mark--' + it.cls + '" aria-hidden="true"></span>'
                : '<span class="res__legend-mark res__legend-mark--' + it.mark.shape +
                  ' res__legend-mark--s' + it.mark.slot + '" aria-hidden="true"></span>';
            return '<div class="v22-srow" role="option" id="v22-sr-' + i + '" data-i="' + i + '"' +
              ' data-hi="' + (i === searchHi ? 'yes' : 'no') + '"' +
              ' data-committed="' + (it.on ? 'yes' : 'no') + '"' +
              ' aria-selected="' + (i === searchHi) + '">' +
              '<span class="v22-srow__ic">' + ic + '</span>' +
              '<span class="v22-srow__name">' + esc(it.label) + '</span>' +
              '<span class="v22-srow__type">' + it.type + '</span>' +
              '<span class="v22-srow__check">' + (it.on ? LAB.icon('check', 13) : '') + '</span>' +
              '</div>';
          }).join('');
        }
        var inp = panelHost.querySelector('.v22-input');
        if (inp) inp.setAttribute('aria-activedescendant', searchItems.length ? 'v22-sr-' + searchHi : '');
      }

      function moveSearchHi(d) {
        if (!searchItems.length) return;
        searchHi = (searchHi + d + searchItems.length) % searchItems.length;
        [].forEach.call(panelHost.querySelectorAll('.v22-srow'), function (r) {
          var on = Number(r.dataset.i) === searchHi;
          r.setAttribute('data-hi', on ? 'yes' : 'no');
          r.setAttribute('aria-selected', String(on));
          if (on && d !== 0 && r.scrollIntoView) r.scrollIntoView({ block: 'nearest' });
        });
        var inp = panelHost.querySelector('.v22-input');
        if (inp) inp.setAttribute('aria-activedescendant', 'v22-sr-' + searchHi);
      }

      function commitSearch(i) {
        var it = searchItems[i];
        if (!it) return;
        if (it.act) ctx.set(it.act);
        commitCurrent();
      }

      function buildSearch() {
        panelHost.innerHTML =
          '<div class="v22-pane" data-kind="search">' +
          '<h3 class="v22-pane__h">Search everything</h3>' +
          '<div class="v22-field">' + LAB.icon('search', 16) +
          '<input class="v22-input" type="text" role="combobox" aria-expanded="true"' +
          ' aria-autocomplete="list" aria-controls="v22-slist"' +
          ' aria-label="Search charts, key figures and chart series"' +
          ' placeholder="Type to filter…" autocomplete="off" spellcheck="false"></div>' +
          '<h4 class="v22-pane__sub">Results</h4>' +
          '<div class="v22-slist" id="v22-slist" role="listbox" aria-label="Results"></div></div>';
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
        fitCharts();          /* the panel just took room away from the chart */
        if (dim === 'search') {
          var inp = panelHost.querySelector('.v22-input');
          if (inp) inp.focus();
        } else {
          var sel = panelHost.querySelector('[data-opt][aria-selected="true"]') ||
            panelHost.querySelector('[data-opt]');
          if (sel) { sel.tabIndex = 0; sel.focus(); }
        }
      }

      function focusTrigger(t) {
        var el = null;
        if (t.kind === 'cell') el = barEl.querySelector('.v22-cell[data-dim="' + t.dim + '"]');
        else el = sentEl.querySelector('.v22-tok[data-token="' + t.dim + '"]');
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
        fitCharts();          /* ...and just gave it back */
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

      /* Which dimension a tile belongs to. Not "whichever panel is open",
         because the chart tiles of the gallery sit inside the SEARCH panel —
         the dimension travels on the listbox that holds them. */
      function optDimOf(el) {
        var box = el.closest && el.closest('[data-optdim]');
        return box ? box.dataset.optdim : openDim;
      }

      function onRootClick(e) {
        var cell = e.target.closest && e.target.closest('.v22-cell');
        if (cell) {
          /* a locked or inapplicable cell reports and does nothing else — the
             same treatment variant 8 gives a locked chart tile */
          if (cell.dataset.how === 'locked' || cell.dataset.how === 'off') return;
          var d = cell.dataset.dim;
          if (openDim === d) { restoreAndClose(true); return; }
          openPanel(d, { kind: 'cell', dim: d });
          return;
        }
        var tok = e.target.closest && e.target.closest('.v22-tok');
        if (tok) {
          var td = tok.dataset.token;
          if (openDim === td) { restoreAndClose(true); return; }
          openPanel(td, { kind: 'token', dim: td });
          return;
        }
        var srow = e.target.closest && e.target.closest('.v22-srow');
        if (srow) { commitSearch(Number(srow.dataset.i)); return; }
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && deadOpt(opt)) return;
        if (opt && openDim) { commitOption(optDimOf(opt), opt.dataset.opt); return; }
        if (e.target.closest && e.target.closest('.v22-calc')) { onCalc(); return; }
        var modeB = e.target.closest && e.target.closest('.v22-mode');
        if (modeB) {
          gmode = modeB.dataset.gmode;
          exportOpen = false;
          repaintResult(ctx.state);
          var back = resEl.querySelector('.v22-mode[data-gmode="' + gmode + '"]');
          if (back) back.focus();
          return;
        }
        var expB = e.target.closest && e.target.closest('.v22-exp');
        if (expB) {
          exportOpen = !exportOpen;
          exportDone = '';
          infoOpen = false;
          repaintResult(ctx.state);
          var expAgain = resEl.querySelector('.v22-exp');
          if (expAgain) expAgain.focus();
          return;
        }
        var expItem = e.target.closest && e.target.closest('[data-export]');
        if (expItem) {
          /* A stub, and it says so rather than pretending to write a file. */
          exportDone = expItem.dataset.export === 'data' ? 'Export as data' : 'Export as image';
          repaintResult(ctx.state);
          return;
        }
        var infoB = e.target.closest && e.target.closest('.v22-info');
        if (infoB) {
          infoOpen = !infoOpen;
          exportOpen = false;
          repaintResult(ctx.state);
          var again = resEl.querySelector('.v22-info');
          if (again) again.focus();
        }
      }

      function onRootKey(e) {
        if (e.key === 'Escape') {
          if (exportOpen) {
            e.preventDefault();
            exportOpen = false;
            repaintResult(ctx.state);
            var expBack = resEl.querySelector('.v22-exp');
            if (expBack) expBack.focus();
            return;
          }
          if (openDim) { e.preventDefault(); restoreAndClose(true); }
          return;
        }
        if (e.target.closest && e.target.closest('.v22-nav__strip')) { onNavKey(e); return; }
        var cell = e.target.closest && e.target.closest('.v22-cell');
        if (cell) {
          var cells = [].slice.call(barEl.querySelectorAll('.v22-cell'));
          var i = cells.indexOf(cell);
          var n = null;
          if (e.key === 'ArrowRight') n = cells[(i + 1) % cells.length];
          else if (e.key === 'ArrowLeft') n = cells[(i + cells.length - 1) % cells.length];
          else if (e.key === 'Home') n = cells[0];
          else if (e.key === 'End') n = cells[cells.length - 1];
          if (n) { e.preventDefault(); setRoving(n); n.focus(); }
          return;
        }
        /* Options are arrow-navigated wherever they are, including the gallery
           inside the search panel — one continuous run through all three of its
           groups, the same as in variants 8 and 9. The search field falls
           through to its own branch below, because it holds no [data-opt]. */
        if (openDim) {
          var cur = e.target.closest && e.target.closest('[data-opt]');
          if (cur) {
            var list = [].slice.call(panelHost.querySelectorAll('[data-opt]'));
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
        if (openDim === 'search' && e.target.classList && e.target.classList.contains('v22-input')) {
          if (e.key === 'ArrowDown') { e.preventDefault(); moveSearchHi(1); }
          else if (e.key === 'ArrowUp') { e.preventDefault(); moveSearchHi(-1); }
          else if (e.key === 'Enter') { e.preventDefault(); commitSearch(searchHi); }
        }
      }

      function onRootFocusin(e) {
        navFocus = !!(e.target.closest && e.target.closest('.v22-nav__strip'));
        var cell = e.target.closest && e.target.closest('.v22-cell');
        if (cell) { setRoving(cell); return; }
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && deadOpt(opt)) return;
        if (opt && openDim) preview(optDimOf(opt), opt.dataset.opt);
      }

      function onRootOver(e) {
        onNavHover(e);
        /* the real chart reads itself, in read mode and while nothing is being
           dragged; on the stand-in charts the model's own hover still does it */
        if (proLayout(ctx.state) && curMode() === 'read' && !gdrag) {
          if (picSelOf(e.target)) proReadAt(e.clientX);
          else proReadOff();
        }
        if (isGrid(ctx.state) && curMode() === 'read' && !gdrag) {
          if (e.target.closest && e.target.closest('.res__chart')) gridReadAt(e.clientX);
          else gridReadOff();
        }
        var opt = e.target.closest && e.target.closest('[data-opt]');
        if (opt && deadOpt(opt)) return;
        if (opt && openDim) { preview(optDimOf(opt), opt.dataset.opt); return; }
        var srow = e.target.closest && e.target.closest('.v22-srow');
        if (srow && Number(srow.dataset.i) !== searchHi) {
          searchHi = Number(srow.dataset.i);
          moveSearchHi(0);
        }
      }

      /* THE ONE RULE OF VARIANT 14. The pointer leaving an option puts the
         column back to what is committed - unless it is landing on another
         option, in which case that one previews itself and a snap-back in
         between would only be a flicker. `relatedTarget` is null when the
         pointer leaves the window altogether, which counts as leaving.

         restoreCommitted() is a no-op when nothing was previewed, so this is
         free on every ordinary mouse-out. */
      function leavingOptions(e) {
        if (!openDim) return false;
        var from = e.target.closest && e.target.closest('[data-opt]');
        if (!from) return false;
        var to = e.relatedTarget && e.relatedTarget.closest && e.relatedTarget.closest('[data-opt]');
        return !to;
      }
      function onRootOut(e) {
        if (leavingOptions(e)) restoreCommitted();
        if (proLayout(ctx.state) && e.target.closest && e.target.closest('.res__chart')) {
          var to = e.relatedTarget && e.relatedTarget.closest && e.relatedTarget.closest('.res__chart');
          if (!to) proReadOff();
        }
      }
      /* the same for the keyboard: focus out of the options and the preview
         goes with it. During a close the panel is emptied, which fires this
         too - harmless, because openDim is already null by then and because
         restoring twice restores nothing. */
      function onRootFocusOut(e) {
        if (leavingOptions(e)) restoreCommitted();
      }

      function onRootInput(e) {
        if (e.target.classList && e.target.classList.contains('v22-input')) {
          searchQ = e.target.value;
          searchHi = 0;
          renderSearchRows();
        }
      }

      function onRootPointerdown(e) {
        /* keep the input focused while a result row is clicked */
        if (e.target.closest && e.target.closest('.v22-srow')) e.preventDefault();
        onNavDown(e);
        onChartDown(e);
      }

      function onDocKey(e) {
        if ((e.ctrlKey || e.metaKey) && !e.altKey && (e.key === 'k' || e.key === 'K')) {
          var mine = root.contains(document.activeElement);
          var single = document.querySelectorAll('.lab-card').length === 1;
          if (!mine && !single) return;   // in the side-by-side view, only steal ⌘K when focus is here
          e.preventDefault();
          if (openDim === 'search') {
            var inp = panelHost.querySelector('.v22-input');
            if (inp) inp.focus();
            return;
          }
          openPanel('search', { kind: 'cell', dim: 'search' });
        }
      }

      function onDocDown(e) {
        if (!openDim) return;
        if (root.contains(e.target) && e.target.closest && e.target.closest('.v22-top')) return;
        restoreAndClose(false);
      }

      root.addEventListener('click', onRootClick);
      root.addEventListener('keydown', onRootKey);
      root.addEventListener('focusin', onRootFocusin);
      root.addEventListener('mouseover', onRootOver);
      root.addEventListener('mouseout', onRootOut);
      root.addEventListener('focusout', onRootFocusOut);
      root.addEventListener('input', onRootInput);
      root.addEventListener('pointerdown', onRootPointerdown);
      root.addEventListener('dblclick', onChartDbl);
      document.addEventListener('keydown', onDocKey);
      document.addEventListener('pointerdown', onDocDown);

      var off = ctx.on(function (state) {
        repaintResult(state);
        sync();
        fitCharts();
      });

      /* sync FIRST — it is what builds the bar, since the cells depend on the
         state (the View cell is there only for a chart that has views). */
      sync();
      setRoving(barEl.querySelector('.v22-cell'));
      repaintResult(ctx.state);

      /* The first fit ran in the fallback typeface. Source Sans 3 is narrower
         than the fallback, so a line that fitted before the fonts landed still
         fits; one that did not can now step back up. Re-fit once they arrive. */
      var alive = true;
      if (document.fonts && document.fonts.ready) {
        document.fonts.ready.then(function () { if (alive) sync(); });
      }

      /* And re-fit when the column itself changes width — otherwise the line
         stays at whatever step the previous width demanded, which is exactly
         what happens when this page is first laid out in a pane of zero width.
         Only a WIDTH change may trigger it: re-fitting changes the height, and
         reacting to that would feed the observer its own output. */
      var ro = null;
      if (window.ResizeObserver) {
        var lastW = Math.round(root.getBoundingClientRect().width);
        ro = new ResizeObserver(function () {
          if (!alive) return;
          var w = Math.round(root.getBoundingClientRect().width);
          if (w === lastW) return;
          lastW = w;
          syncSentence(ctx.state, !sameSel(ctx.state, committed));
          fitCharts();
        });
        ro.observe(root);
      }
      /* the window changing height is the whole point of this variant, and a
         ResizeObserver on the root does not see it - the root's own width has
         not moved. */
      function onWinResize() {
        if (!alive) return;
        fitCharts();          /* re-derives the target itself */
      }
      window.addEventListener('resize', onWinResize);

      /* WHATEVER IS ABOVE THE RESULT DECIDES HOW MUCH IS LEFT FOR IT. The bar,
         an open option panel and the Showing line all change height on their
         own - opening a panel takes room away from the chart and closing it
         gives it back - and a fit done while the panel is open leaves a gap the
         moment it shuts. Watching that block is the one signal that catches all
         of them; it cannot feed itself, because growing a graph changes the
         height of the RESULT and never of the block above it. */
      var roTop = null;
      if (window.ResizeObserver) {
        var topEl = root.querySelector('.v22-top');
        var lastTopH = 0;
        roTop = new ResizeObserver(function () {
          if (!alive || !topEl) return;
          var h = Math.round(topEl.getBoundingClientRect().height);
          if (h === lastTopH) return;
          lastTopH = h;
          fitCharts();
        });
        if (topEl) roTop.observe(topEl);
      }
      fitCharts();

      return {
        destroy: function () {
          alive = false;
          if (ro) ro.disconnect();
          if (roTop) roTop.disconnect();
          window.removeEventListener('resize', onWinResize);
          clearTimeout(winTimer);
          document.removeEventListener('pointermove', onNavMove);
          document.removeEventListener('pointerup', onNavUp);
          document.removeEventListener('pointermove', onChartMove);
          document.removeEventListener('pointerup', onChartUp);
          clearTimeout(calcTimer);
          if (off) off();
          root.removeEventListener('click', onRootClick);
          root.removeEventListener('keydown', onRootKey);
          root.removeEventListener('focusin', onRootFocusin);
          root.removeEventListener('mouseover', onRootOver);
          root.removeEventListener('mouseout', onRootOut);
          root.removeEventListener('focusout', onRootFocusOut);
          root.removeEventListener('input', onRootInput);
          root.removeEventListener('pointerdown', onRootPointerdown);
          root.removeEventListener('dblclick', onChartDbl);
          document.removeEventListener('keydown', onDocKey);
          document.removeEventListener('pointerdown', onDocDown);
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v22'] = {
    num: '22',
    name: 'the picture, trimmed',
    tagline: 'Variant 21 with the graphs held to three parts in four, the key figures cut back to what each picture cannot say for itself, and the colours that were the same colour told apart.',
    drive: 'As variant 21 everywhere - the same six cells, the same three pointer modes, the same real year. What changed is what you are not shown. A graph stops growing at three parts tall to four wide (the Sankey at one to one), so a big screen buys a bigger picture up to that point and then the column ends. Live has no key figures at all; Import/Export has the four grid numbers and Consumption/Production the four site numbers; Totals and Flows have none, because every bar and every ribbon already carries its own value and share. Grid counts its time over the limit in HOURS. Totals no longer stretches: it ends where its bars end. And Search offers only what this column can actually reach - the Financial and Sustainability key figures are gone from it, and every row that is left lands on the picture that prints it.',
    period: 'Unchanged from variant 21: Profiles keeps the view’s own sets, Totals its seven, Grid its three, and Flows has none.',
    cost: { clicks: null, keys: null },
    why: [
      'ONE TO ONE WAS ALREADY TOO TALL. Variant 21 capped a graph at the width of its own frame and called that the limit. It is not: a square frame stretches every slope in the picture, and a reader who has learned to judge a peak by its angle reads a different year on a tall screen than on a short one. Three parts in four is the frame these curves were drawn for, and it is the same frame at every window size. The Sankey keeps its exception because its ribbons stack vertically and four sources need the room - but at two to one it had become a strip, so it comes down to one to one.',
      'A KEY FIGURE HAS TO SAY SOMETHING THE PICTURE CANNOT. That is the whole test, and applied honestly it empties three of the six blocks. Totals prints every bar’s total at its head and every part’s value and share in the legend underneath; a key-figure block below that is the same arithmetic set a second time, in a place where nobody can check it against the bars. Flows is the same on its ribbons. And Live already carries three panels and two legends - it is the view you watch, not the view you read numbers off.',
      'THE TWO PROFILES VIEWS EACH GET HALF THE OLD LIST, and it is the half their picture draws. Import/Export draws the net load alone, so it keeps Imported, Exported and the two peaks and loses Consumption, Production and the two self- ratios, which are about a picture it is not showing. Consumption/Production draws the site and not the connection, so it keeps exactly the other four. Neither list is shorter for its own sake: each is what is left after striking out every row that describes a different graph.',
      'A SHARE NEEDS A DENOMINATOR; AN HOUR DOES NOT. Grid’s two over-limit rows read as per cent, which is fine for one curve of one year and wrong the moment the period splits the year in two: 1 % of daytime is 2 920 quarter hours’ worth of denominator and 1 % of the year is 35 040, and the reader has no way to know which is on screen. In hours the three periods all say the same thing, and the two halves of a split can simply be added - which is why the year, the day/night split and the week/weekend split all report 4,5 h and 13 h, three ways of measuring the same year.',
      'A COLUMN THAT CANNOT USE THE WINDOW SHOULD NOT CLAIM IT. Variant 21 set the target height first and asked only afterwards whether any graph could grow into it, so Totals - which is right not to grow, because a stacked bar says its size with its length and nothing with its height - kept a column as tall as the screen and put a field of white under its bars. Same rule as the trim the growing charts already had: when there is nothing to hand the slack to, the content is the height.',
      'THE PALETTE HAS FEWER COLOURS THAN IT HAS NAMES. --dv-hp and --dv-cat-2 are both #0077bb; --dv-ev and --dv-cat-3 are both #33bbee. Six heat rows drawn from those names came out as four colours, and the reader on the heat carrier was asked to tell Space heating from Hot water, and Gas from the heat pump’s electricity, by position alone. Every picture in this variant is now measured: no two swatches in one chart are closer than ΔE 24 in either theme, and the only pair that IS identical - Locally generated and Locally used, on Totals - is identical because it is the same quantity in two bars.',
      'A LEGEND SQUARE IS THE COLOUR OF THE THING IT NAMES, or it is worse than no legend. The net panel fills its two sides at 40 and 45 per cent and its marks matched - but they were called .v22-mark--import and --export, the same names the SOLID Totals segments and Sankey nodes use, and being later in the file they repainted those too. On Totals the reader matched a pale pink square against a deep red bar. Two pictures, two names.',
      'A SEARCH BOX IS A DOOR, and variant 21’s opened onto rooms this column had just declared closed. It listed the key figures of all three modes, so typing three letters and pressing Enter put the reader on the CO2 chart, in the Sustainability mode, looking at the lab’s stand-in - while the Mode panel behind it still said that mode was Not available and struck its name through. A guard that only holds on the path you thought of is not a guard. Every destination the search can now name is an Energy chart, and the test is asked once, in the one place a row is built.',
      'AND WHAT WAS LEFT OF THAT LIST WAS NOT TRUE EITHER. Striking out the two dead modes would have left six rows off LAB.KPIS.energy - and those are drawn by kfHtml, which after this variant took the key figures off Live, Totals and Flows is reachable on the cost and CO2 charts only, which is to say nowhere. The Chart series rows were the same story: they named the model’s two stand-in series, Electricity demand and Solar production, while the column in front of the reader drew six real ones under six other names. So the list is not filtered, it is rebuilt - fourteen key figures, each landing on the picture that prints it, and the series of whichever legend is on screen. Measured on all nine chart-and-view combinations: the search’s series rows and the legend agree name for name.',
    ],
    changed: [
      'A graph stops at three parts tall to four wide, the Sankey at one to one - down from one to one and two to one.',
      'Live has no key figures; Import/Export keeps Imported, Exported and the two peaks; Consumption/Production keeps Consumption, Production and the two self- ratios.',
      'Totals and Flows have no key figures at all - their bars and ribbons already carry every value and every share.',
      'Grid counts time over the import and export limit in HOURS rather than as a share of the period.',
      'Totals ends where its bars end instead of standing as tall as the window.',
      'Hot water, Gas and Fuel move to colours nothing else in their picture is using; the net panel’s two translucent legend marks stop repainting the solid ones on Totals and Flows.',
      'Search no longer offers the Financial and Sustainability key figures, which put the column into a mode it says is out of service; the key figures it does offer are the fourteen this column prints, each landing on the chart and view that prints it; and the Chart series rows are the legend on screen rather than the model’s stand-in.',
      'Everything else is variant 21 unchanged.',
    ],
    source: 'variant 21, with the owner’s review of 20 August 2026',
  };
})();
