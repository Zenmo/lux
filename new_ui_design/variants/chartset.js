/* ============================================================================
   THE 2026 CHART SET — the catalogue variants 7 to 11 share.

   The owner's restructuring of 17 August 2026. Until now the lab's nine charts
   were a flat list with a mode tag that the app did not really honour; from
   here a chart belongs to one or more modes, and the mode you are in decides
   which charts you may pick. The variants that use this file differ ONLY
   in what they do with a chart that does not belong to the current mode:

     7 scoped   it is not shown
     8 locked   it is shown, greyed, and cannot be picked
     9 carried  it is shown, greyed, and picking it takes you to its mode
     10 view    like 7 in the Chart panel, like 9 inside the Search panel —
                and the first variant to use VIEWS below
     11 fitted  like 10, and the first to use PARAM_RULES: carrier, period and
                resolution appear, lock or vanish with the chart

   Keeping the catalogue here rather than four times over is deliberate: the
   files must differ only where the DESIGN differs, or the comparison is
   about copy-paste drift instead of about the idea.

   What changed against the old nine:
     - Duration curve is gone as a chart of its own; it lives inside Grid
     - Devices is gone as a chart of its own; it lives inside Totals
     - Balance is gone
     - new: GTA, Conversation guideline, Conversation guideline companies,
       Summary, CAPEX & OPEX, Connection Costs, Energy Costs, Total Costs, CO₂
     - Totals, Flows and Simultaneity moved to Energy
     - Sustainability holds exactly one chart, CO₂ (owner, 17 August: the three
       cost charts are Financial only)

   What this file does NOT do: touch model.js. The nine charts of the model are
   still what variants 0 to 6 show, and they are still what draws the picture —
   every chart here names a `base`, one of the model's nine, that stands in for
   its data. The stand-in chart was always a stand-in (see the README); what is
   real here is the catalogue, the modes and the rules.
   ============================================================================ */
(function () {
  'use strict';

  var LAB = window.LAB;

  /* ------------------------------------------------------------------ icons */
  /* The same wrapper model.js uses, so a new icon is drawn in the same family:
     24x24, 1.6 stroke, round caps and joins, currentColor only, and — the rule
     that matters — a DIFFERENT SILHOUETTE from every other icon in the set, not
     a different detail inside the same silhouette. Nine new ones, first drafts:
     they are told apart at 20 px, but they have not been squint-tested against
     the model's twenty the way model.js's own notes describe. */

  var S = 'fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"';

  var EXTRA = {
    /* A cap with a group hanging under it: what a group transport agreement is
       — several connections that together may not cross one ceiling. */
    gta: '<path d="M3.2 4.8h17.6"/><path d="M7 4.8v4M12 4.8v4M17 4.8v4"/>' +
      '<circle cx="7" cy="12.4" r="2.4"/><circle cx="12" cy="12.4" r="2.4"/><circle cx="17" cy="12.4" r="2.4"/>' +
      '<path d="M7 14.8v4.4M12 14.8v4.4M17 14.8v4.4"/>',
    /* One speech bubble with its talking points. */
    guideline: '<path d="M4.4 4.6h15.2a2 2 0 0 1 2 2v7.6a2 2 0 0 1-2 2H10l-4.6 4v-4h-1a2 2 0 0 1-2-2V6.6a2 2 0 0 1 2-2Z"/>' +
      '<path d="M6.8 8.6h10.4M6.8 12.2h6.6"/>',
    /* Two bubbles: the same conversation, held company by company. */
    'guideline-co': '<path d="M8.6 3.2h11a2 2 0 0 1 2 2v5.2a2 2 0 0 1-2 2h-1.2"/>' +
      '<path d="M3.4 7.6h11.2a2 2 0 0 1 2 2v5.8a2 2 0 0 1-2 2H8.4L4 20.8v-3.4h-.6a2 2 0 0 1-2-2V9.6a2 2 0 0 1 2-2Z"/>',
    /* Bare lines, shortening: the one silhouette here with no outline at all. */
    summary: '<path d="M3.6 5.8h16.8M3.6 10.2h16.8M3.6 14.6h11.6M3.6 19h7.4"/>',
    /* Columns and a pediment: the money that is built, against the money that
       is spent running it. */
    capex: '<path d="M2.8 9.4 12 4.2l9.2 5.2"/><path d="M5.8 11.4v6.4M10 11.4v6.4M14 11.4v6.4M18.2 11.4v6.4"/>' +
      '<path d="M3.4 20.2h17.2"/>',
    /* A plug: the cost of the connection itself. */
    connection: '<path d="M9 2.8v5.2M15 2.8v5.2"/><path d="M5.8 8h12.4v2.6a6.2 6.2 0 0 1-12.4 0V8Z"/><path d="M12 16.8v4.4"/>',
    /* A price tag. */
    energycost: '<path d="M11.6 2.8H3.2v8.4l9.6 9.6 8.4-8.4-9.6-9.6Z"/>' +
      '<circle cx="6.9" cy="6.9" r="1.35" fill="currentColor" stroke="none"/>',
    /* A stack, seen from the side: everything added up. */
    totalcost: '<ellipse cx="12" cy="6.2" rx="7.6" ry="2.8"/>' +
      '<path d="M4.4 6.2v5.4c0 1.55 3.4 2.8 7.6 2.8s7.6-1.25 7.6-2.8V6.2"/>' +
      '<path d="M4.4 11.6v5.4c0 1.55 3.4 2.8 7.6 2.8s7.6-1.25 7.6-2.8v-5.4"/>',
    /* One carbon, two oxygens. Three circles in a row — the set's other pair of
       circles (simultaneity) overlaps and is filled where it does. */
    co2: '<circle cx="12" cy="12" r="3.8"/><circle cx="4.2" cy="12" r="2.3"/><circle cx="19.8" cy="12" r="2.3"/>' +
      '<path d="M6.5 12h1.7M15.8 12h1.7"/>',

    /* --- the views (owner, 17 August) ---
       Two of the five are borrowed rather than drawn: Devices takes the model's
       own icon, freed when Devices stopped being a chart of its own, and LIVE
       takes the model's `play` (owner, same day — it replaced a broadcast dot
       between two arcs). The three views of Profiles have to be told apart from
       EACH OTHER above all, since they are the only three things in their
       panel: a play button, a horizontal pair of arrows, a vertical pair.
       Worth one look with your own eyes: `play` is also the icon on the
       Calculate band at the bottom of the column, so the same glyph now says
       "the live view" up in the bar and "compute this" down there. */
    imexp: '<path d="M3.4 8.4h14.2"/><path d="m13.8 4.6 3.8 3.8-3.8 3.8"/>' +
      '<path d="M20.6 15.6H6.4"/><path d="m10.2 11.8-3.8 3.8 3.8 3.8"/>',
    consprod: '<path d="M7.6 20.4V4.6"/><path d="m3.8 8.4 3.8-3.8 3.8 3.8"/>' +
      '<path d="M16.4 3.6v15.8"/><path d="m12.6 15.6 3.8 3.8 3.8-3.8"/>',
    selfcons: '<path d="M20 12a8 8 0 1 1-3.2-6.4"/><path d="M20.4 4.4v5h-5"/>' +
      '<circle cx="12" cy="12" r="2.4" fill="currentColor" stroke="none"/>',

    /* --- the periods of the Live and the detail sets (owner, 17 August) ---
       The span is the SILHOUETTE — seven bars for a week, one arc for a day —
       and the caret says which end of the scale is meant. That is a detail
       inside a shape rather than a shape of its own, which this icon set's own
       rule warns about; the pair is mirrored, which is the most legible form
       that distinction has at 20 px. Worth a look with your own eyes. */
    'cal-week': '<rect x="3" y="5" width="18" height="15.4" rx="2"/><path d="M3 9.6h18M8 3.2v3.6M16 3.2v3.6"/>' +
      '<rect x="5.4" y="12.4" width="13.2" height="5.4" rx="1" fill="currentColor" stroke="none"/>',
    'peak-week-high': '<path d="M3.4 20.6h17.2"/>' +
      '<g fill="currentColor" stroke="none"><rect x="4" y="15" width="1.9" height="4.2"/><rect x="7" y="13" width="1.9" height="6.2"/>' +
      '<rect x="10" y="9.6" width="1.9" height="9.6"/><rect x="13" y="12.4" width="1.9" height="6.8"/>' +
      '<rect x="16" y="14.4" width="1.9" height="4.8"/></g>' +
      '<path d="m8.4 6.4 2.6-2.8 2.6 2.8"/>',
    'peak-week-low': '<path d="M3.4 20.6h17.2"/>' +
      '<g fill="currentColor" stroke="none"><rect x="4" y="11.6" width="1.9" height="7.6"/><rect x="7" y="13.4" width="1.9" height="5.8"/>' +
      '<rect x="10" y="16.6" width="1.9" height="2.6"/><rect x="13" y="13" width="1.9" height="6.2"/>' +
      '<rect x="16" y="11" width="1.9" height="8.2"/></g>' +
      '<path d="m8.4 6.2 2.6 2.8 2.6-2.8"/>',
    'peak-day-high': '<path d="M2.6 20.4h18.8"/><path d="M4.4 20.4a7.6 7.6 0 0 1 15.2 0"/>' +
      '<circle cx="12" cy="12.8" r="1.9" fill="currentColor" stroke="none"/><path d="m9.4 6.6 2.6-2.8 2.6 2.8"/>',
    'peak-day-low': '<path d="M2.6 20.4h18.8"/><path d="M4.4 20.4a7.6 7.6 0 0 1 15.2 0"/>' +
      '<circle cx="12" cy="12.8" r="1.9" fill="currentColor" stroke="none"/><path d="m9.4 4.2 2.6 2.8 2.6-2.8"/>',
    /* one day, in winter: the day's arc with the snow cloud over it */
    'snow-arc': '<path d="M2.6 20.4h18.8"/><path d="M5.4 20.4a6.6 6.6 0 0 1 13.2 0"/>' +
      '<g fill="currentColor" stroke="none"><circle cx="9.6" cy="8" r="2.6"/><circle cx="12.6" cy="6.2" r="3.2"/>' +
      '<circle cx="15.4" cy="8.2" r="2.4"/><rect x="9.6" y="8" width="5.8" height="2.6"/></g>',
  };

  function icon(name, size) {
    var inner = EXTRA[name];
    if (!inner) return LAB.icon(name, size);      /* the model's own twenty */
    var px = size || 20;
    return '<svg class="lab-ic" viewBox="0 0 24 24" width="' + px + '" height="' + px + '" ' + S +
      ' aria-hidden="true" focusable="false">' + inner + '</svg>';
  }

  /* ------------------------------------------------------------------- data */

  /* The mode ids are the model's, so the key figures, the KPI sets and
     reconcile keep working. The first mode was briefly renamed Electricity on
     17 August and is Energy again the same day — which is right: the first
     CARRIER is called Electricity, and one word cannot mean two things one row
     apart. */
  var MODES = [
    { id: 'energy', label: 'Energy', icon: 'bolt' },
    { id: 'money', label: 'Financial', icon: 'euro' },
    { id: 'green', label: 'Sustainability', icon: 'leaf' },
  ];

  /* `base` is the model chart that stands in for the drawing. It must sit in
     the same mode as the chart that borrows it, because the model's reconcile
     derives the mode from the chart — that is how mode, chart and picture stay
     in agreement without this file touching the model. Where a chart belongs
     to two modes, `base` is an object with one base per mode. */
  var CHARTS = [
    /* --- Energy --- */
    { id: 'profiles', label: 'Profiles', icon: 'profiles', base: 'profiles',
      blurb: 'How supply and demand run through time.' },
    { id: 'totals', label: 'Totals', icon: 'totals', base: 'profiles',
      blurb: 'Everything added up, device by device — the old Devices chart lives in here.' },
    { id: 'flows', label: 'Flows', icon: 'flows', base: 'profiles',
      blurb: 'Where the energy comes from and where it goes.' },
    { id: 'grid', label: 'Grid', icon: 'grid', base: 'grid',
      blurb: 'Load on the cable and the transformer — the duration curve lives in here.' },
    { id: 'storage', label: 'Storage', icon: 'storage', base: 'storage',
      blurb: 'Battery and buffer filling and emptying.' },
    { id: 'gta', label: 'GTA', icon: 'gta', base: 'grid',
      blurb: 'Group Transport Agreement: what the group may draw together, against what it draws.' },
    { id: 'guideline', label: 'Conversation guideline', icon: 'guideline', base: 'profiles',
      blurb: 'The talking points for one connection, in the order they come up.' },
    { id: 'guideline-co', label: 'Conversation guideline companies', icon: 'guideline-co', base: 'profiles',
      blurb: 'The same guideline for a business park, company by company.' },
    { id: 'simultaneity', label: 'Simultaneity', icon: 'simultaneity', base: 'profiles',
      blurb: 'How often production and demand coincide.' },
    { id: 'summary', label: 'Summary', icon: 'summary', base: 'profiles',
      blurb: 'The whole case on one page.' },

    /* --- Financial --- */
    { id: 'capex', label: 'CAPEX & OPEX', icon: 'capex', base: 'totals',
      blurb: 'What it costs to build, set against what it costs to run.' },
    { id: 'connection-costs', label: 'Connection Costs', icon: 'connection', base: 'totals',
      blurb: 'What the connection itself costs.' },
    { id: 'energy-costs', label: 'Energy Costs', icon: 'energycost', base: 'devices',
      blurb: 'What is paid for the energy itself.' },
    { id: 'total-costs', label: 'Total Costs', icon: 'totalcost', base: 'balance',
      blurb: 'Everything added up: connection, energy and the rest.' },

    /* --- Sustainability --- */
    { id: 'co2', label: 'CO₂', icon: 'co2', base: 'flows',
      blurb: 'What is emitted and what is avoided.' },
  ];

  /* THE RULE, in the owner's own words and the owner's own order. This table is
     the whole restructuring: membership AND the order the charts are offered
     in. Every chart belongs to exactly one mode — the three cost charts were
     briefly under Sustainability as well, and the owner corrected that on
     17 August. The machinery below still allows a chart in two lists (a chart
     id in two of them belongs to both), because that is a question that will
     come back; it is simply not used today. */
  var IN_MODE = {
    energy: ['profiles', 'totals', 'flows', 'grid', 'storage', 'gta',
      'guideline', 'guideline-co', 'simultaneity', 'summary'],
    money: ['capex', 'connection-costs', 'energy-costs', 'total-costs'],
    green: ['co2'],
  };

  /* THE VIEWS, owner 17 August. A view is a dimension BELOW the chart: it only
     exists for the charts that have one, and it disappears — cell and all —
     for the ones that do not. Two charts have views today; every other chart
     has none, and an empty answer here is what makes the cell vanish.

     Note the word: "View" meant "chart" in this lab until variant 6 renamed it
     (CHOOSE VIEW became CHOOSE CHART). It now means something else and smaller.
     Anyone reading the older variants beside variant 10 should know that. */
  var VIEWS = {
    profiles: [
      { id: 'live', label: 'Live', icon: 'play' },     /* the model's play button */
      { id: 'imexp', label: 'Import/Export', icon: 'imexp' },
      { id: 'consprod', label: 'Consumption/Production', icon: 'consprod' },
    ],
    totals: [
      { id: 'selfcons', label: 'Self consumption', icon: 'selfcons' },
      { id: 'devices', label: 'Devices', icon: 'devices' },
    ],
  };

  /* THE PERIODS, owner 17 August. The four the model has ever known (year,
     summer week, winter week, day) are no longer the whole story: what a period
     may be depends on the VIEW you are in.

       Live                                     Week, Day
       Import/Export, Consumption/Production    nine, from the year down to a
                                                single named day
       everything else                          the four the model has always had

     Every one of them is a WINDOW on the one model year — which round 3 already
     made a first-class value (`win: {d0,d1}` on the state) — so nothing here
     needs a new kind of data: an option either names one of the model's four
     presets or carries the window it stands for. The peaks are where the
     model's own demand curve peaks: highest in mid-January, lowest in July. */
  var PERIOD_OPTS = [
    { id: 'year', label: 'Year', icon: 'cal-year', preset: 'year' },
    { id: 'week', label: 'Week', icon: 'cal-week', win: { d0: 46, d1: 53 } },
    { id: 'day', label: 'Day', icon: 'sun-arc', preset: 'day' },
    { id: 'peak-week-high', label: 'Highest peak week', icon: 'peak-week-high', win: { d0: 12, d1: 19 } },
    { id: 'peak-week-low', label: 'Lowest peak week', icon: 'peak-week-low', win: { d0: 200, d1: 207 } },
    { id: 'summer', label: 'Summer week', icon: 'sun', preset: 'summer' },
    { id: 'winter', label: 'Winter week', icon: 'snow', preset: 'winter' },
    { id: 'peak-day-high', label: 'Highest peak day', icon: 'peak-day-high', win: { d0: 15, d1: 16 } },
    { id: 'peak-day-low', label: 'Lowest peak day', icon: 'peak-day-low', win: { d0: 203, d1: 204 } },
    { id: 'summer-day', label: 'Summer day', icon: 'sun-arc', win: { d0: 195, d1: 196 } },
    { id: 'winter-day', label: 'Winter day', icon: 'snow-arc', win: { d0: 22, d1: 23 } },
  ];
  /* the sets, in the owner's own order */
  var PERIOD_SETS = {
    base: ['year', 'summer', 'winter', 'day'],
    live: ['week', 'day'],
    detail: ['year', 'peak-week-high', 'peak-week-low', 'summer', 'winter',
      'peak-day-high', 'peak-day-low', 'summer-day', 'winter-day'],
  };
  /* which set a VIEW asks for; a chart with no view, or a view not named here
     (Totals has Self consumption and Devices), keeps the model's four */
  var PERIOD_SET_BY_VIEW = { live: 'live', imexp: 'detail', consprod: 'detail' };

  /* THE PARAMETER RULES, owner 17 August — used by variant 11 and by nothing
     before it. Carrier, period and resolution are not properties of the whole
     app but of the chart you are looking at: a Summary has no carrier, a
     Simultaneity has no resolution, and a Flows is always about all carriers
     at once. Four answers per chart-and-dimension:

       (key missing)   every option, as in variants 1 to 10
       null            does not apply: no cell in the bar, no word in the
                       sentence, and the value on the state is left alone so it
                       is still there when you return to a chart that has it
       'elec'          LOCKED on that value: the cell is drawn and says what it
                       is fixed to, and it cannot be pressed
       ['elec','heat'] only these options are offered

     Read the table as the owner's list, one row per chart. */
  var PARAM_RULES = {
    /* --- Energy --- */
    profiles: {},                                                  /* everything free */
    totals: { resolution: null },
    flows: { carrier: 'all', period: null, resolution: null },     /* always all carriers */
    grid: { carrier: 'elec', resolution: null },                   /* always electricity */
    storage: { carrier: ['elec', 'heat'], period: null },
    gta: { carrier: null, period: null, resolution: null },
    guideline: { carrier: null, period: null, resolution: null },
    'guideline-co': { carrier: null, period: null, resolution: null },
    simultaneity: { period: null, resolution: null },
    summary: { carrier: null, period: null, resolution: null },
    /* --- Financial and Sustainability: a period, and nothing else. The owner's
       two lists name no cost chart under carrier or resolution. --- */
    capex: { carrier: null, resolution: null },
    'connection-costs': { carrier: null, resolution: null },
    'energy-costs': { carrier: null, resolution: null },
    'total-costs': { carrier: null, resolution: null },
    co2: { carrier: null, resolution: null },
  };

  /* The same shape, ready for the other three dimensions BY MODE. The owner has
     given rules per chart (above) and per mode for the charts themselves;
     carrier, period and resolution are unrestricted by MODE, and `allows()`
     says so by answering true when a dimension has no table. Adding a rule
     later is one line here, and all the variants honour it without another
     edit. */
  var IN_MODE_BY_DIM = {
    chart: IN_MODE,
    carrier: null,
    period: null,
    resolution: null,
  };

  /* ---------------------------------------------------------------- helpers */

  function byId(id) {
    for (var i = 0; i < CHARTS.length; i++) if (CHARTS[i].id === id) return CHARTS[i];
    return null;
  }
  function modeById(id) {
    for (var i = 0; i < MODES.length; i++) if (MODES[i].id === id) return MODES[i];
    return MODES[0];
  }
  function chartsFor(mode) {
    return (IN_MODE[mode] || IN_MODE.energy).map(byId).filter(Boolean);
  }
  function allowed(chartId, mode) {
    return (IN_MODE[mode] || []).indexOf(chartId) >= 0;
  }
  /* the general form, for the day carrier/period/resolution get rules too */
  function allows(dim, optId, mode) {
    var table = IN_MODE_BY_DIM[dim];
    if (!table) return true;
    return (table[mode] || []).indexOf(optId) >= 0;
  }
  function firstFor(mode) {
    var list = IN_MODE[mode] || IN_MODE.energy;
    return list[0];
  }
  /* every mode a chart belongs to, in MODES order */
  function modesOf(chartId) {
    return MODES.filter(function (m) { return allowed(chartId, m.id); }).map(function (m) { return m.id; });
  }
  /* Where picking this chart should leave you: stay where you are if it is
     allowed here, otherwise the first mode that owns it. */
  function modeFor(chartId, prefMode) {
    if (allowed(chartId, prefMode)) return prefMode;
    return modesOf(chartId)[0] || 'energy';
  }
  /* The model chart that stands in for the drawing, in a given mode. */
  function baseOf(chartId, mode) {
    var c = byId(chartId);
    if (!c) return 'profiles';
    if (typeof c.base === 'string') return c.base;
    return c.base[mode] || c.base[modesOf(chartId)[0]] || 'profiles';
  }
  /* The one patch every variant uses: put a chart on the state, with the base
     that keeps the model's mode/chart invariant true. `nchart` is a key the
     model's reconcile does not know, so it rides through untouched — the same
     trick chartH uses. */
  function patchFor(chartId, prefMode) {
    var mode = modeFor(chartId, prefMode);
    return { nchart: chartId, chart: baseOf(chartId, mode) };
  }
  /* After a mode change: keep the chart if this mode has it, else its first. */
  function patchForMode(mode, currentChartId) {
    var keep = currentChartId && allowed(currentChartId, mode);
    return patchFor(keep ? currentChartId : firstFor(mode), mode);
  }

  /* ------------------------------------------------------------- the views */

  function viewsFor(chartId) { return VIEWS[chartId] || []; }
  function hasViews(chartId) { return viewsFor(chartId).length > 0; }
  function firstViewFor(chartId) {
    var list = viewsFor(chartId);
    return list.length ? list[0].id : null;
  }
  /* The view a chart should be left on: the one asked for when this chart has
     it, otherwise the chart's first, otherwise none at all. A variant calls
     this on every chart change, which is what makes the View cell appear and
     disappear on its own. */
  function viewFor(chartId, wanted) {
    var list = viewsFor(chartId);
    if (!list.length) return null;
    for (var i = 0; i < list.length; i++) if (list[i].id === wanted) return wanted;
    return list[0].id;
  }
  function viewById(chartId, viewId) {
    var list = viewsFor(chartId);
    for (var i = 0; i < list.length; i++) if (list[i].id === viewId) return list[i];
    return list[0] || null;
  }

  /* ------------------------------------------------- the parameter rules */

  /* undefined = free, null = does not apply, string = locked, array = subset */
  function paramRule(dim, chartId) {
    var row = PARAM_RULES[chartId];
    if (!row) return undefined;
    return row[dim];
  }
  function paramApplies(dim, chartId) { return paramRule(dim, chartId) !== null; }
  /* the value it is locked to, or null when it is not locked */
  function paramLock(dim, chartId) {
    var r = paramRule(dim, chartId);
    return typeof r === 'string' ? r : null;
  }
  /* the options to offer. A locked dimension answers with the one value it is
     fixed to, so anything that draws a list still has something to draw. */
  function paramOptions(dim, chartId, all) {
    var r = paramRule(dim, chartId);
    if (r === null) return [];
    if (typeof r === 'string') return all.filter(function (o) { return o.id === r; });
    if (Array.isArray(r)) return all.filter(function (o) { return r.indexOf(o.id) >= 0; });
    return all;
  }
  /* Where a parameter should stand once this chart is chosen: the lock, or the
     wanted value when this chart allows it, or the first it does allow. `null`
     means "leave it exactly where it is" — the dimension is not shown here, so
     nothing may move behind the reader's back. */
  function paramValueFor(dim, chartId, wanted) {
    var r = paramRule(dim, chartId);
    if (r === null) return null;
    if (typeof r === 'string') return r;
    if (Array.isArray(r)) return r.indexOf(wanted) >= 0 ? wanted : r[0];
    return wanted;
  }

  /* ------------------------------------------------------- the period sets */

  function periodSetFor(chartId, viewId) {
    return PERIOD_SETS[PERIOD_SET_BY_VIEW[viewId] || 'base'];
  }
  function periodOptions(chartId, viewId) {
    return periodSetFor(chartId, viewId).map(periodById).filter(Boolean);
  }
  function periodById(id) {
    for (var i = 0; i < PERIOD_OPTS.length; i++) if (PERIOD_OPTS[i].id === id) return PERIOD_OPTS[i];
    return null;
  }
  /* The patch that puts a period option on the state. A preset option writes
     `period` (which clears any window); a windowed one writes `win`, and the
     model's reconcile keeps the two in agreement from there. `nperiod` is the
     variant's own key, so it survives reconcile the way nchart does. */
  function periodPatch(optId) {
    var o = periodById(optId);
    if (!o) return { nperiod: 'year', period: 'year' };
    if (o.preset) return { nperiod: o.id, period: o.preset };
    return { nperiod: o.id, win: { d0: o.win.d0, d1: o.win.d1 } };
  }
  /* Which option a state is standing on — by its window when it has one, else
     by the preset. Answers null for a window the reader dragged themselves,
     which is not any of the options and should not pretend to be. */
  function periodIdOf(state, chartId, viewId) {
    var set = periodSetFor(chartId, viewId);
    var i, o;
    if (state.win) {
      for (i = 0; i < set.length; i++) {
        o = periodById(set[i]);
        if (o && o.win && Math.abs(o.win.d0 - state.win.d0) < 0.51 && Math.abs(o.win.d1 - state.win.d1) < 0.51) return o.id;
      }
      return null;
    }
    for (i = 0; i < set.length; i++) {
      o = periodById(set[i]);
      if (o && o.preset === state.period) return o.id;
    }
    return null;
  }

  window.LAB_CHARTSET = {
    MODES: MODES,
    CHARTS: CHARTS,
    IN_MODE: IN_MODE,
    VIEWS: VIEWS,
    icon: icon,
    byId: byId,
    modeById: modeById,
    chartsFor: chartsFor,
    allowed: allowed,
    allows: allows,
    firstFor: firstFor,
    modesOf: modesOf,
    modeFor: modeFor,
    baseOf: baseOf,
    patchFor: patchFor,
    patchForMode: patchForMode,
    viewsFor: viewsFor,
    hasViews: hasViews,
    firstViewFor: firstViewFor,
    viewFor: viewFor,
    viewById: viewById,
    PARAM_RULES: PARAM_RULES,
    PERIOD_OPTS: PERIOD_OPTS,
    PERIOD_SETS: PERIOD_SETS,
    periodSetFor: periodSetFor,
    periodOptions: periodOptions,
    periodById: periodById,
    periodPatch: periodPatch,
    periodIdOf: periodIdOf,
    paramRule: paramRule,
    paramApplies: paramApplies,
    paramLock: paramLock,
    paramOptions: paramOptions,
    paramValueFor: paramValueFor,
    /* the short forms the Showing sentence falls back to before it gives up */
    SHORT: {
      'Conversation guideline': 'Guideline',
      'Conversation guideline companies': 'Guideline co.',
      'Import/Export': 'Imp/Exp',
      'Consumption/Production': 'Cons/Prod',
      'Self consumption': 'Self cons.',
      'Highest peak week': 'peak week',
      'Lowest peak week': 'low week',
      'Highest peak day': 'peak day',
      'Lowest peak day': 'low day',
      'Summer day': 'summer day',
      'Winter day': 'winter day',
      'CAPEX & OPEX': 'CAPEX/OPEX',
      'Connection Costs': 'Connection',
      'Energy Costs': 'Energy',
      'Total Costs': 'Total',
      'Simultaneity': 'Simult.',
      'Sustainability': 'Sustain.',
      'Summer week': 'Summer',
      'Winter week': 'Winter',
      'Quarter hour': 'Quarter',
      'All carriers': 'All',
    },
  };
})();
