/* ============================================================================
   design-lab-compact — MODEL (round 3)
   Copied from design-lab-choosing and extended with ONE new idea: the window.
   The four period presets were always just windows on one continuous model
   year (winter = day 20-27, summer = day 190-197, the single day = day 46).
   Round 3 makes that window a first-class value on the state (`win: {d0,d1}`,
   day-of-year floats), so a variant can zoom and brush freely; the presets
   become four bookmarks into the same year and stay byte-identical.
   Everything the eleven variants share, so that the only difference between
   them is design, never WHAT you pick or what comes out.

   Defines window.LAB:
     MODES      3 modes            [{id,label,icon}]
     CHARTS     9 charts           [{id,label,icon,mode,blurb}]
     PARAMS     3 parameters       [{id,label,icon,options:[{id,label,icon}]}]
     KPIS       key figures by mode
     LEGEND     legend rows by carrier
     DEFAULT    the starting selection
     icon(name, size)   -> inline <svg> string, 24x24 viewBox, currentColor
     chartSvg(state)    -> a deterministic fake chart that VISIBLY follows state
     resultHtml(state)  -> the shared result surface (class prefix res__), a string
     paintResult(el, s) -> the same markup, PLUS the axis mouse-over wired up.
                           This is what a caller should use; resultHtml stays for
                           anything that only wants the string. Safe to call over
                           and over on the same element, and a reading that is
                           open at the time survives the repaint.
     num(v, dec)        -> the page's one number format: English, 3,287 / 12.4
     metrics(state)     -> the one arithmetic the legend AND the mouse-over read
     reading(state,i,n) -> what the x position at index i actually is, in words
     label(state)       -> one plain-English sentence about what is on screen
     reconcile(prev, patch) -> a valid next state (keeps mode and chart agreeing)

   No network, no randomness, no dependency. Two mechanisms fed the same state
   must draw the same curve, or the comparison is worthless.
   ============================================================================ */
(function () {
  'use strict';

  /* ------------------------------------------------------------------ icons */
  /* Drawn here by hand, 24x24, one visual family: 1.6 stroke, round caps and
     joins, currentColor only. The premise being tested is that these are told
     apart at 20 px WITHOUT a word next to them, so every one of them has a
     different silhouette — not a different detail inside the same silhouette. */

  const S = 'fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"';

  const ICONS = {
    /* --- the three modes --- */
    bolt: '<path fill="currentColor" stroke="none" d="M13.6 2 5 13.6h5.2L9.4 22l8.9-11.7h-5.4L13.6 2Z"/>',
    euro: '<circle cx="12" cy="12" r="8.8"/><path d="M16.2 8.2a4.9 4.9 0 1 0 0 7.6"/><path d="M6.6 11h6.6M6.6 13.4h6.6"/>',
    leaf: '<path d="M20.6 3.4C11.8 3.4 6 8.8 6 17.2c8.8 0 14.4-5.4 14.6-13.8Z"/><path d="M5.2 20.8c.8-4.8 3.4-8.2 7.4-10.6"/>',

    /* --- the nine charts --- */
    /* An area under a line, not two crossing waves. Rasterised at 20 px the old
       pair of sine waves met in the middle and read as a bowtie — a shape that
       said nothing about time, and the only other dense tangle of crossing
       strokes in the set is `grid`, right next to it in every chart row. A
       shaded hill with a line over it is the one silhouette here that carries
       fill, so it is told apart by weight before it is read. */
    profiles: '<path fill="currentColor" stroke="none" fill-opacity="0.35" d="M2.8 19.2c3.2 0 4-8.4 9.2-8.4s6 8.4 9.2 8.4v1.4H2.8Z"/><path d="M2.8 13.4q2.3-5 4.6 0t4.6 0 4.6-3.2 4.6 2"/>',
    totals: '<path d="M3 20.6h18"/><rect x="4.6" y="11" width="3.8" height="7.8" rx="0.8" fill="currentColor" stroke="none"/><rect x="10.1" y="5.4" width="3.8" height="13.4" rx="0.8" fill="currentColor" stroke="none"/><rect x="15.6" y="14.2" width="3.8" height="4.6" rx="0.8" fill="currentColor" stroke="none"/>',
    grid: '<path d="M6.4 21 10.4 4.6M17.6 21 13.6 4.6M10.4 4.6h3.2"/><path d="M5 9h14M4 14h16"/><path d="m8.6 14 6.8 7M15.4 14l-6.8 7"/>',
    flows: '<rect x="2.6" y="5" width="2.6" height="14" rx="0.9" fill="currentColor" stroke="none"/><path d="M5.8 8.4c5.6 0 6.2-3 11.4-3M5.8 15.6c5.6 0 6.2 3 11.4 3"/><path d="m15.2 3.4 2.6 2-2.6 2M15.2 14.6l2.6 2-2.6 2"/><rect x="19.4" y="3.6" width="2.2" height="4.4" rx="0.8" fill="currentColor" stroke="none"/><rect x="19.4" y="14.8" width="2.2" height="4.4" rx="0.8" fill="currentColor" stroke="none"/>',
    storage: '<rect x="2.6" y="6.8" width="16.4" height="10.4" rx="2.2"/><rect x="19.9" y="10" width="1.9" height="4" rx="0.8" fill="currentColor" stroke="none"/><rect x="5" y="9.2" width="3" height="5.6" rx="0.7" fill="currentColor" stroke="none"/><rect x="9.4" y="9.2" width="3" height="5.6" rx="0.7" fill="currentColor" stroke="none"/>',
    balance: '<path d="M12 4.4v14.2M8.4 20h7.2M4.6 8.2h14.8"/><path d="M2.4 9.6q2.4 4 4.8 0M16.8 9.6q2.4 4 4.8 0"/><path d="M4.8 8.2v1.4M19.2 8.2v1.4"/>',
    devices: '<rect x="4" y="2.8" width="16" height="18.4" rx="2.4"/><path d="M4 8.2h16"/><circle cx="7.6" cy="5.5" r="0.95" fill="currentColor" stroke="none"/><circle cx="10.8" cy="5.5" r="0.95" fill="currentColor" stroke="none"/><circle cx="12" cy="14.8" r="4"/>',
    simultaneity: '<circle cx="8.8" cy="12" r="6"/><circle cx="15.2" cy="12" r="6"/><path fill="currentColor" fill-opacity="0.34" stroke="none" d="M12 6.9a6 6 0 0 0 0 10.2 6 6 0 0 0 0-10.2Z"/>',
    duration: '<path d="M3.6 3.4v17h17"/><path d="M4.4 5.2c5 .8 5.6 11.4 15.8 13"/>',

    /* --- period --- */
    /* Summer and winter are the pair the errand needs ("Storage, winter week,
       heat"), so they are the pair that may not be guessed at. The old snowflake
       was a second radial burst: rasterised at 20 px it filled the same square as
       the sun and separated from it only by stroke weight — squint similarity
       0.797, and at 20 px it collapsed into an unreadable tangle of crossing
       strokes. A solid cloud with three falling strokes hangs its mass low and
       carries a fringe no other icon here has, so the two are told apart by
       OUTLINE: 0.708 against the sun, 0.568 against sun-arc, 0.557 against
       cal-year, and unlike the flake it survives the 20 px raster intact. The
       sun keeps its burst — it is now the only one in the set. */
    'cal-year': '<rect x="3.4" y="4.6" width="17.2" height="16" rx="2"/><path d="M3.4 9.2h17.2M8 2.6v4M16 2.6v4"/><g fill="currentColor" stroke="none"><circle cx="7.6" cy="12.6" r="1"/><circle cx="12" cy="12.6" r="1"/><circle cx="16.4" cy="12.6" r="1"/><circle cx="7.6" cy="16.4" r="1"/><circle cx="12" cy="16.4" r="1"/><circle cx="16.4" cy="16.4" r="1"/></g>',
    sun: '<circle cx="12" cy="12" r="4.2"/><path d="M12 2.4v2.2M12 19.4v2.2M2.4 12h2.2M19.4 12h2.2M5.2 5.2l1.6 1.6M17.2 17.2l1.6 1.6M18.8 5.2l-1.6 1.6M6.8 17.2l-1.6 1.6"/>',
    snow: '<g fill="currentColor" stroke="none"><circle cx="8.9" cy="11.1" r="3.4"/><circle cx="12.5" cy="8.7" r="4.3"/><circle cx="16.2" cy="11.4" r="3.1"/><rect x="8.9" y="11.1" width="7.3" height="3.4"/></g><path d="M8.2 17.2 L7 20.4M12.4 17.2 L11.2 20.4M16.6 17.2 L15.4 20.4"/>',
    'sun-arc': '<path d="M2.4 19.6h19.2"/><path d="M5.6 19.6a6.4 6.4 0 0 1 12.8 0"/><circle cx="12" cy="13.2" r="2.7" fill="currentColor" stroke="none"/>',

    /* --- carrier --- */
    'bolt-circle': '<circle cx="12" cy="12" r="8.8"/><path fill="currentColor" stroke="none" d="M13 6 8.8 12.9h2.9l-.6 5.1 4.3-6.6h-3L13 6Z"/>',
    flame: '<path d="M12 2.4c2.4 3.2.8 5.2 2.8 7.4 1.4 1.6 2.6 3.2 2.6 5.4a5.4 5.4 0 0 1-10.8 0c0-2.6 1.6-4.4 2.6-6.2C10.4 6.9 10.8 4.8 12 2.4Z"/><path d="M12 20.6a2.9 2.9 0 0 0 2.9-2.9c0-1.8-1.6-2.6-2.5-4.4-.9 1.6-3.3 2.4-3.3 4.4a2.9 2.9 0 0 0 2.9 2.9Z"/>',
    merge: '<path d="M2.8 5.4c5.8 0 5.8 6.6 11 6.6M2.8 12h11M2.8 18.6c5.8 0 5.8-6.6 11-6.6"/><path d="M13.8 12h7.4"/><path d="m18.4 9.4 2.8 2.6-2.8 2.6"/>',

    /* --- resolution: how much of one clock is a single sample --- */
    /* Three sectors of one sweep, and nothing else: no enclosing ring. The ring
       was the whole problem — it made all three the same 16x16 circle at 20 px
       and left the difference to the fill inside it (squint 0.86 quarter-to-hour,
       0.79 hour-to-day), which is the failure this icon set's own rule forbids.
       Worse, the ringed `clock-hour` read as `bolt-circle` (Electricity), the
       icon standing immediately beside it in every parameter strip: 0.941.
       Dropping the ring makes the outline itself carry the message — a wedge
       that grows as the sample gets coarser. Measured at 20 px: bounding boxes
       5x7 / 7x10 / 14x14, worst internal pair 0.673, and against bolt-circle
       0.349 / 0.368 / 0.596.
       The angles (45 deg, 120 deg, whole) are a RANK, not a measurement: a
       quarter hour is a 96th of a day and would be a hairline. */
    'clock-quarter': '<path fill="currentColor" stroke="none" d="M12 12V3.8A8.2 8.2 0 0 1 17.8 6.2Z"/>',
    'clock-hour': '<path fill="currentColor" stroke="none" d="M12 12V3.8A8.2 8.2 0 0 1 19.1 16.1Z"/>',
    'clock-full': '<circle cx="12" cy="12" r="8.2" fill="currentColor" stroke="none"/>',

    /* --- utility --- */
    search: '<circle cx="10.6" cy="10.6" r="6.4"/><path d="m15.4 15.4 5.4 5.4"/>',
    close: '<path d="m6.2 6.2 11.6 11.6M17.8 6.2 6.2 17.8"/>',
    back: '<path d="M20.4 12H3.8"/><path d="m10.6 5.2-6.8 6.8 6.8 6.8"/>',
    chevron: '<path d="m6.2 9.4 5.8 5.8 5.8-5.8"/>',
    'chevron-right': '<path d="m9.4 5.8 5.8 6.2-5.8 6.2"/>',
    play: '<circle cx="12" cy="12" r="8.8"/><path fill="currentColor" stroke="none" d="m10 7.9 6 4.1-6 4.1V7.9Z"/>',
    grid4: '<rect x="3.4" y="3.4" width="7.2" height="7.2" rx="1.6"/><rect x="13.4" y="3.4" width="7.2" height="7.2" rx="1.6"/><rect x="3.4" y="13.4" width="7.2" height="7.2" rx="1.6"/><rect x="13.4" y="13.4" width="7.2" height="7.2" rx="1.6"/>',
    keyboard: '<rect x="2.4" y="5.6" width="19.2" height="12.8" rx="2.4"/><path d="M6 9.6h.01M9.6 9.6h.01M13.2 9.6h.01M16.8 9.6h.01M7.4 12.8h.01M11 12.8h.01M14.6 12.8h.01" stroke-width="2.1"/><path d="M8 15.6h8"/>',
    dial: '<circle cx="12" cy="12" r="8.6"/><path d="M12 12V6.2"/><circle cx="12" cy="12" r="1.5" fill="currentColor" stroke="none"/><path d="M5.6 18.4 7 17M18.4 18.4 17 17M12 3.4v1.2"/>',
    info: '<circle cx="12" cy="12" r="8.8"/><path d="M12 11.2v5.4"/><circle cx="12" cy="7.9" r="1.05" fill="currentColor" stroke="none"/>',
    check: '<path d="m4.6 12.4 5 5.2 9.8-11"/>',
  };

  function icon(name, size) {
    const inner = ICONS[name];
    const px = size || 20;
    if (!inner) return '<svg viewBox="0 0 24 24" width="' + px + '" height="' + px + '" aria-hidden="true" focusable="false"><rect x="3" y="3" width="18" height="18" rx="3" fill="none" stroke="currentColor" stroke-width="1.6"/><path d="M8 8l8 8M16 8l-8 8" stroke="currentColor" stroke-width="1.6"/></svg>';
    return '<svg class="lab-ic" viewBox="0 0 24 24" width="' + px + '" height="' + px + '" ' + S +
      ' aria-hidden="true" focusable="false">' + inner + '</svg>';
  }

  /* ------------------------------------------------------------------- data */

  const MODES = [
    { id: 'energy', label: 'Energy', icon: 'bolt' },
    { id: 'money', label: 'Financial', icon: 'euro' },
    { id: 'green', label: 'Sustainability', icon: 'leaf' },
  ];

  /* The mode tag on each chart is a lab stand-in: the shipped app shows all nine
     under whichever mode is open. Tagging them gives the tree-shaped mechanisms
     (drill-down, launcher, facets) something real to branch on. */
  const CHARTS = [
    { id: 'profiles', label: 'Profiles', icon: 'profiles', mode: 'energy', blurb: 'How supply and demand run through time.' },
    { id: 'grid', label: 'Grid', icon: 'grid', mode: 'energy', blurb: 'Load on the cable and the transformer.' },
    { id: 'storage', label: 'Storage', icon: 'storage', mode: 'energy', blurb: 'Battery and buffer filling and emptying.' },
    { id: 'duration', label: 'Duration curve', icon: 'duration', mode: 'energy', blurb: 'Every hour sorted from highest to lowest.' },
    { id: 'totals', label: 'Totals', icon: 'totals', mode: 'money', blurb: 'One bar per year: in, out and what it cost.' },
    { id: 'balance', label: 'Balance', icon: 'balance', mode: 'money', blurb: 'What is earned set against what is spent.' },
    { id: 'devices', label: 'Devices', icon: 'devices', mode: 'money', blurb: 'Every device ranked by what it costs.' },
    { id: 'flows', label: 'Flows', icon: 'flows', mode: 'green', blurb: 'Where the energy comes from and where it goes.' },
    { id: 'simultaneity', label: 'Simultaneity', icon: 'simultaneity', mode: 'green', blurb: 'How often production and demand coincide.' },
  ];

  const PARAMS = [
    {
      id: 'period', label: 'Period', icon: 'cal-year', options: [
        { id: 'year', label: 'Year', icon: 'cal-year' },
        { id: 'summer', label: 'Summer week', icon: 'sun' },
        { id: 'winter', label: 'Winter week', icon: 'snow' },
        { id: 'day', label: 'Day', icon: 'sun-arc' },
      ],
    },
    {
      id: 'carrier', label: 'Carrier', icon: 'merge', options: [
        { id: 'elec', label: 'Electricity', icon: 'bolt-circle' },
        { id: 'heat', label: 'Heat', icon: 'flame' },
        { id: 'all', label: 'All carriers', icon: 'merge' },
      ],
    },
    {
      id: 'resolution', label: 'Resolution', icon: 'clock-hour', options: [
        { id: 'quarter', label: 'Quarter hour', icon: 'clock-quarter' },
        { id: 'hour', label: 'Hour', icon: 'clock-hour' },
        { id: 'day', label: 'Day', icon: 'clock-full' },
      ],
    },
  ];

  const DEFAULT = { mode: 'energy', chart: 'profiles', period: 'year', carrier: 'elec', resolution: 'hour' };

  /* Key figures per mode. `scale` says whether the number follows the period
     (a year of energy is not a day of energy; a percentage is a percentage). */
  const KPIS = {
    energy: [
      { label: 'Production', base: 12481, unit: 'MWh', dec: 0, scale: true, delta: '+3.1 %' },
      { label: 'Consumption', base: 47787, unit: 'MWh', dec: 0, scale: true, delta: '−0.4 %' },
      { label: 'Import', base: 36902, unit: 'MWh', dec: 0, scale: true, delta: '−1.8 %' },
      { label: 'Export', base: 1596, unit: 'MWh', dec: 0, scale: true, delta: '+11.2 %' },
      { label: 'Self-consumption', base: 87.2, unit: '%', dec: 1, scale: false, delta: '+0.9 pt' },
      { label: 'Self-sufficiency', base: 30.4, unit: '%', dec: 1, scale: false, delta: '+2.2 pt' },
    ],
    money: [
      { label: 'Energy cost', base: 4123000, unit: '€', dec: 0, scale: true, delta: '−2.4 %' },
      { label: 'Grid cost', base: 1284000, unit: '€', dec: 0, scale: true, delta: '+1.1 %' },
      { label: 'Peak charge', base: 421000, unit: '€', dec: 0, scale: true, delta: '+6.8 %' },
      { label: 'Investment', base: 8900000, unit: '€', dec: 0, scale: false, delta: 'one-off' },
      { label: 'Cost per MWh', base: 86.4, unit: '€', dec: 1, scale: false, delta: '−1.9 %' },
      { label: 'Payback', base: 7.4, unit: 'yr', dec: 1, scale: false, delta: '−0.3 yr' },
    ],
    green: [
      { label: 'CO₂ emitted', base: 9840, unit: 't', dec: 0, scale: true, delta: '−5.6 %' },
      { label: 'CO₂ avoided', base: 3120, unit: 't', dec: 0, scale: true, delta: '+8.2 %' },
      { label: 'Gas use', base: 2900000, unit: 'm³', dec: 0, scale: true, delta: '−7.1 %' },
      { label: 'Renewable share', base: 41.6, unit: '%', dec: 1, scale: false, delta: '+3.4 pt' },
      { label: 'Local match', base: 62.8, unit: '%', dec: 1, scale: false, delta: '+1.2 pt' },
      { label: 'Strained hours', base: 214, unit: 'h', dec: 0, scale: true, delta: '−18 h' },
    ],
  };

  /* Which series are drawn, per carrier. The legend is generated from exactly
     this list, so the legend can never disagree with the chart. */
  const LEGEND = {
    elec: [
      { key: 'elec', name: 'Electricity demand', slot: 1, shape: 'square' },
      { key: 'solar', name: 'Solar production', slot: 2, shape: 'square' },
    ],
    heat: [
      { key: 'heat', name: 'Heat demand', slot: 3, shape: 'square' },
      { key: 'solar', name: 'Solar thermal', slot: 2, shape: 'circle' },
    ],
    all: [
      { key: 'elec', name: 'Electricity demand', slot: 1, shape: 'square' },
      { key: 'solar', name: 'Solar production', slot: 2, shape: 'square' },
      { key: 'heat', name: 'Heat demand', slot: 3, shape: 'circle' },
    ],
  };

  /* --------------------------------------------------------- the fake series */
  /* Deterministic on purpose: no Math.random anywhere. Two mechanisms fed the
     same state draw the same pixels, so a difference on screen is the mechanism. */

  const POINTS = { year: 180, summer: 168, winter: 168, day: 96 };
  const SMOOTH = { quarter: 1, hour: 5, day: 15 };

  /* ------------------------------------------------------------- the window */
  /* Round 3's one real addition. A window lives ON THE STATE as `win:{d0,d1}`
     in day-of-year floats (0..365). No `win` on the state means: the preset
     window of state.period, and the legacy generation path runs unchanged. */
  const PRESET_WINDOWS = {
    year: { d0: 0, d1: 365 },
    winter: { d0: 20, d1: 27 },
    summer: { d0: 190, d1: 197 },
    day: { d0: 46, d1: 47 },
  };
  const MIN_SPAN = 0.75;                 /* never narrower than eighteen hours */

  function clampWin(w) {
    if (!w) return null;
    let d0 = Number(w.d0), d1 = Number(w.d1);
    if (!isFinite(d0) || !isFinite(d1)) return null;
    if (d1 < d0) { const t = d0; d0 = d1; d1 = t; }
    d0 = Math.max(0, Math.min(365 - MIN_SPAN, d0));
    d1 = Math.max(d0 + MIN_SPAN, Math.min(365, d1));
    return { d0: d0, d1: d1 };
  }
  function winOf(state) {
    return clampWin(state.win) || PRESET_WINDOWS[state.period] || PRESET_WINDOWS.year;
  }
  function nearestPreset(w, tol) {
    if (!w) return null;
    const t = tol === undefined ? 0.75 : tol;
    for (const id in PRESET_WINDOWS) {
      const p = PRESET_WINDOWS[id];
      if (Math.abs(p.d0 - w.d0) <= t && Math.abs(p.d1 - w.d1) <= t) return id;
    }
    return null;
  }
  function hoursFor(state) {
    if (!state.win) return HOURS[state.period] || 8760;
    const w = winOf(state);
    return (w.d1 - w.d0) * 24;
  }
  /* The share of a model year's energy that falls inside the window. For the
     presets these are the original constants; a free window integrates a
     season-weighted demand shape (0.6 + 0.8 * winterness), which reproduces
     the winter constant and stays plausible in between. */
  function factorOf(state) {
    if (!state.win) return PERIOD_FACTOR[state.period];
    const w = winOf(state);
    let s = 0; const steps = 64;
    for (let i = 0; i < steps; i++) {
      const doy = w.d0 + ((i + 0.5) / steps) * (w.d1 - w.d0);
      s += 0.6 + 0.8 * winterness(doy);
    }
    return ((w.d1 - w.d0) * (s / steps)) / 365;
  }

  function dayOfYear(period, f) {
    if (period === 'year') return f * 365;
    if (period === 'summer') return 190 + f * 7;
    if (period === 'winter') return 20 + f * 7;
    return 46 + f;                       // a single day, mid February
  }
  function hourOfDay(period, f) {
    if (period === 'year') return (f * 365 * 24) % 24;
    if (period === 'day') return f * 24;
    return (f * 7 * 24) % 24;
  }
  function winterness(doy) {            // 1 in January, 0 in July
    return (Math.cos(((doy - 15) / 365) * Math.PI * 2) + 1) / 2;
  }
  function bell(h, c, w) {
    return Math.exp(-((h - c) * (h - c)) / w);
  }
  function wob(i, seed) {               // stand-in for measurement noise
    return Math.sin(i * 0.73 + seed) * 0.5 + Math.sin(i * 2.13 + seed * 1.7) * 0.3 + Math.sin(i * 5.31 + seed * 0.6) * 0.2;
  }

  /* The legacy per-preset path, untouched, so the four presets render exactly
     as they did in rounds 1 and 2. */
  function rawSeriesLegacy(key, period) {
    const n = POINTS[period] || 168;
    /* At year length one point is two days, so the daily rhythm is damped —
       otherwise the year chart is a solid block of ink. */
    const dayWeight = period === 'year' ? 0.28 : 1;
    const out = [];
    for (let i = 0; i < n; i++) {
      const f = i / (n - 1);
      const doy = dayOfYear(period, f);
      const h = hourOfDay(period, f);
      out.push(valueAt(key, h, winterness(doy), dayWeight, i));
    }
    return out;
  }

  /* One formula for any moment of the model year — shared by the legacy path
     and the windowed path, so a zoomed-in week is the same physics as the
     preset week. */
  function valueAt(key, h, w, dayWeight, i) {
    let v;
    if (key === 'elec') {
      const daily = 0.25 + 0.55 * bell(h, 8, 6) + 0.85 * bell(h, 19, 9);
      v = 0.30 + 0.18 * w + 0.42 * daily * dayWeight + 0.05 * wob(i, 1.7);
    } else if (key === 'solar') {
      const sun = Math.max(0, Math.sin((Math.PI * (h - 6)) / 12));
      v = (0.18 + 0.72 * (1 - w)) * (0.22 + 0.95 * sun * dayWeight) + 0.03 * wob(i, 5.3);
    } else {
      const daily = 0.30 + 0.60 * bell(h, 7, 8) + 0.50 * bell(h, 21, 11);
      v = (0.10 + 0.90 * w) * (0.28 + 0.80 * daily * dayWeight) + 0.045 * wob(i, 9.1);
    }
    return Math.max(0, v);
  }

  /* Any free window: doy runs d0 -> d1, the hour is the fractional day. */
  function rawSeriesWin(key, d0, d1, n, dayWeight) {
    const out = [];
    for (let i = 0; i < n; i++) {
      const f = n > 1 ? i / (n - 1) : 0;
      const doy = d0 + f * (d1 - d0);
      out.push(valueAt(key, (doy % 1) * 24, winterness(doy), dayWeight, i));
    }
    return out;
  }
  function pointsFor(state) {
    if (!state.win) return POINTS[state.period] || 168;
    const w = winOf(state), span = w.d1 - w.d0;
    if (span >= 60) return 180;
    return Math.max(96, Math.min(192, Math.round(span * 24)));
  }
  function dayWeightFor(state) {
    if (!state.win) return state.period === 'year' ? 0.28 : 1;
    const span = winOf(state).d1 - winOf(state).d0;
    return span >= 90 ? 0.28 : span >= 21 ? 0.6 : 1;
  }
  /* The one entry point the rest of the file uses. */
  function rawSeries(key, state) {
    if (!state.win) return rawSeriesLegacy(key, state.period);
    const w = winOf(state);
    return rawSeriesWin(key, w.d0, w.d1, pointsFor(state), dayWeightFor(state));
  }

  function smooth(a, w) {
    if (w <= 1) return a.slice();
    const h = Math.floor(w / 2);
    const out = [];
    for (let i = 0; i < a.length; i++) {
      let s = 0, c = 0;
      for (let j = i - h; j <= i + h; j++) {
        const k = j < 0 ? 0 : j >= a.length ? a.length - 1 : j;
        s += a[k]; c++;
      }
      out.push(s / c);
    }
    return out;
  }

  function seriesFor(state) {
    const rows = LEGEND[state.carrier] || LEGEND.elec;
    const w = SMOOTH[state.resolution] || 1;
    /* The duration curve is the same data, sorted — so the chart also follows
       WHICH chart is chosen, not only the three parameters. */
    const sortIt = state.chart === 'duration';
    return rows.map(function (r) {
      let v = smooth(rawSeries(r.key, state), w);
      if (sortIt) v = v.slice().sort(function (a, b) { return b - a; });
      return { key: r.key, name: r.name, slot: r.slot, shape: r.shape, values: v };
    });
  }

  const TICKS = {
    year: ['J', 'F', 'M', 'A', 'M', 'J', 'J', 'A', 'S', 'O', 'N', 'D'],
    summer: ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'],
    winter: ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'],
    day: ['02', '06', '10', '14', '18', '22'],
  };

  /* Tick labels as {t, fx} with fx a 0..1 fraction of the plot width — the
     presets keep their evenly spaced letters, a free window computes real
     positions from what it actually contains. */
  function ticksFor(state) {
    if (!state.win) {
      const arr = TICKS[state.period] || TICKS.year;
      return arr.map(function (t, i) { return { t: t, fx: (i + 0.5) / arr.length }; });
    }
    const w = winOf(state), span = w.d1 - w.d0;
    const fx = function (doy) { return (doy - w.d0) / span; };
    const out = [];
    if (span > 45) {                                /* month letters at month centres */
      let acc = 0;
      for (let m = 0; m < 12; m++) {
        const mid = acc + MONTH_LEN[m] / 2;
        if (mid >= w.d0 && mid <= w.d1) out.push({ t: MONTHS[m].charAt(0), fx: fx(mid) });
        acc += MONTH_LEN[m];
      }
    } else if (span > 2.5) {                        /* day-of-month numbers, at most ~8 */
      const step = Math.max(1, Math.ceil(span / 8));
      for (let d = Math.ceil(w.d0); d + 0.5 <= w.d1; d += step) {
        out.push({ t: dateOf(d).split(' ')[0], fx: fx(d + 0.5) });
      }
    } else {                                        /* the clock, every four hours */
      const h0 = Math.ceil((w.d0 * 24) / 4) * 4, h1 = Math.floor((w.d1 * 24) / 4) * 4;
      for (let h = h0; h <= h1; h += 4) {
        out.push({ t: pad2(Math.round(h % 24)), fx: fx(h / 24) });
      }
    }
    return out;
  }

  /* One geometry, used by the drawing AND by the mouse-over — so a dot can never
     land somewhere the line is not. Everything the hover needs (which index sits
     under which pixel, where a value's dot goes) is derived from here. */
  function chartGeom(state) {
    /* `state.chartH` is a presentation field a variant may put on its state:
       the chart's viewBox height (default 150, clamped 120..320). It rides
       through reconcile untouched, and because the drawing AND the mouse-over
       both come through here, the hover can never disagree with the pixels.
       Pair it with a scoped aspect-ratio rule: 400 / <chartH>. */
    const W = 400, H = Math.max(120, Math.min(400, Number(state.chartH) || 150)), P = { l: 6, r: 6, t: 8, b: 16 };
    const ser = seriesFor(state);
    let max = 0;
    ser.forEach(function (s) { s.values.forEach(function (v) { if (v > max) max = v; }); });
    if (max <= 0) max = 1;
    const n = ser[0].values.length;
    return {
      W: W, H: H, P: P, ser: ser, max: max, n: n,
      x: function (i) { return P.l + (i / (n - 1)) * (W - P.l - P.r); },
      y: function (v) { return H - P.b - (v / max) * 0.94 * (H - P.t - P.b); },
    };
  }

  function chartSvg(state) {
    const g = chartGeom(state);
    const W = g.W, H = g.H, P = g.P, ser = g.ser, max = g.max, n = g.n;
    const x = g.x, y = g.y;
    const path = function (a) {
      return a.map(function (v, i) { return (i ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(v).toFixed(1); }).join(' ');
    };
    const area = function (a) {
      return path(a) + ' L' + x(a.length - 1).toFixed(1) + ' ' + y(0).toFixed(1) + ' L' + x(0).toFixed(1) + ' ' + y(0).toFixed(1) + ' Z';
    };
    const grid = [0.25, 0.5, 0.75, 1].map(function (f) {
      return '<line class="res__grid" x1="' + P.l + '" x2="' + (W - P.r) + '" y1="' + y(max * f).toFixed(1) + '" y2="' + y(max * f).toFixed(1) + '"/>';
    }).join('');
    const labels = ticksFor(state);
    const ticks = labels.map(function (o) {
      const px = P.l + o.fx * (W - P.l - P.r);
      return '<text class="res__tick" x="' + px.toFixed(1) + '" y="' + (H - 4) + '" text-anchor="middle">' + o.t + '</text>';
    }).join('');
    const areas = ser.map(function (s) { return '<path class="res__area res__area--' + s.slot + '" d="' + area(s.values) + '"/>'; }).join('');
    const lines = ser.map(function (s) { return '<path class="res__line res__line--' + s.slot + '" d="' + path(s.values) + '"/>'; }).join('');
    /* The mouse-over furniture. It ships hidden and inert, so a chart drawn by
       resultHtml() alone still looks and behaves exactly as it did; paintResult()
       is what brings it to life. The hit rect is last, so it is on top of every
       line — one target for the whole plot, the way `trigger: 'axis'` behaves. */
    const dots = ser.map(function (s) {
      return '<circle class="res__cursor-dot res__cursor-dot--' + s.slot + '" data-slot="' + s.slot + '" r="3.2" cx="0" cy="0"/>';
    }).join('');
    const cursor = '<g class="res__cursor" data-on="no" aria-hidden="true">' +
      '<line class="res__cursor-line" x1="0" x2="0" y1="' + P.t + '" y2="' + y(0).toFixed(1) + '"/>' + dots + '</g>';
    const hit = '<rect class="res__hit" x="' + P.l + '" y="' + P.t + '" width="' + (W - P.l - P.r) +
      '" height="' + (H - P.t - P.b) + '"/>';
    return '<svg class="res__svg" viewBox="0 0 ' + W + ' ' + H + '" role="img" tabindex="0"' +
      ' data-n="' + n + '" data-pl="' + P.l + '" data-pr="' + P.r + '" data-w="' + W + '"' +
      ' aria-label="' + esc(label(state)) + ' Left and right arrow keys read the values out.">' +
      '<g>' + grid + '</g>' +
      '<line class="res__axis" x1="' + P.l + '" x2="' + (W - P.r) + '" y1="' + y(0).toFixed(1) + '" y2="' + y(0).toFixed(1) + '"/>' +
      areas + lines + '<g>' + ticks + '</g>' + cursor + hit + '</svg>';
  }

  /* --------------------------------------------------- reading the x position */
  /* The axis ticks say "M" or "Th" or "14". The mouse-over has to say what that
     actually is at THIS point, and for the duration curve it must not pretend to
     be a moment at all — there the x is a rank, exactly as in the app's own
     `chart.ldc.tooltipDuration` (frontend/src/lib/charts.ts:465-470). */

  const HOURS = { year: 8760, summer: 168, winter: 168, day: 24 };
  const SPAN_WORD = { year: 'the year', summer: 'the week', winter: 'the week', day: 'the day' };
  const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'];
  const MONTH_LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  const WEEKDAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];

  function pad2(v) { return (v < 10 ? '0' : '') + v; }
  function hhmm(h) {
    let m = Math.round(h * 60);
    m = ((m % 1440) + 1440) % 1440;
    return pad2(Math.floor(m / 60)) + ':' + pad2(m % 60);
  }
  function dateOf(doy) {                 // day-of-year 0..364 -> "12 May"
    let d = Math.max(0, Math.min(364, Math.floor(doy)));
    let m = 0;
    while (d >= MONTH_LEN[m]) { d -= MONTH_LEN[m]; m++; }
    return (d + 1) + ' ' + MONTHS[m];
  }
  function hoursWord(h) {                // mirrors the app's uur(): "6.3k h" / "512 h"
    if (h >= 1000) return (h / 1000).toFixed(1) + 'k h';
    /* The app never has to say less than an hour; over a single day this lab's
       points are a quarter of one, and "0 h at or above" would be a lie. */
    if (h < 10) return ((Math.round(h * 4) / 4).toFixed(2).replace(/\.?0+$/, '') || '0') + ' h';
    return Math.round(h) + ' h';
  }

  function reading(state, i, n) {
    if (state.chart === 'duration') {
      const hrs = ((i + 1) / n) * hoursFor(state);
      return hoursWord(hrs) + ' of ' + (state.win ? 'the window' : SPAN_WORD[state.period]) + ' at or above this';
    }
    const f = n > 1 ? i / (n - 1) : 0;
    if (state.win) {
      const w = winOf(state), span = w.d1 - w.d0;
      const doy = Math.min(364.999, w.d0 + f * span);
      if (span > 45) return dateOf(doy);
      if (span > 2.5) return dateOf(doy) + ' ' + hhmm((doy % 1) * 24);
      /* Narrow window: the far end is midnight at the end of its day, and it
         must read 24:00 there, not wrap to the 00:00 of the day after —
         exactly the end-of-span rule the presets follow below. */
      const atEnd = i >= n - 1 && Math.abs(w.d1 % 1) < 1e-9;
      return dateOf(atEnd ? doy - 0.5 : doy) + ' ' + (atEnd ? '24:00' : hhmm((doy % 1) * 24));
    }
    /* The last sample of the day is midnight at the FAR end of it. hhmm() wraps
       24:00 back to 00:00, so without this the last point read exactly like the
       first one and the two ends of the chart were indistinguishable. 24:00 is
       ISO 8601's own spelling for the end of a day, so it needs no gloss and it
       keeps the same five-character width as every other reading. */
    if (state.period === 'day') return i >= n - 1 ? '24:00' : hhmm(f * 24);
    if (state.period === 'year') return dateOf(dayOfYear('year', f));
    /* Same end-of-span problem as the day above: the last sample of a week is
       midnight at the far end of Sunday, and hhmm() would print "Sunday 00:00" —
       a real moment, but the wrong one, and the week's two ends would claim to be
       the same instant. */
    if (i >= n - 1) return WEEKDAYS[6] + ' 24:00';
    const hw = f * 7 * 24;
    const di = Math.min(6, Math.floor(hw / 24));
    return WEEKDAYS[di] + ' ' + hhmm(hw - di * 24);
  }

  /* ------------------------------------------------------- the result surface */

  const PERIOD_FACTOR = { year: 1, summer: 0.019, winter: 0.026, day: 0.0031 };

  /* THE number formatter — the only one on this page. English grouping, because
     the page is lang="en" from the <html> tag down and every word on it is
     English: 3,287 is three thousand two hundred and eighty-seven to the reader
     it is written for, where the Dutch 3.287 would be read as three point two
     eight seven. Thousands separator is a comma, decimal mark is a point, and
     the minus is U+2212 (a typographic minus, not a hyphen) so a negative number
     lines up in the tabular-nums columns. Used by the KPI tiles, the legend and
     the hover box alike — one formatter, or two of them eventually disagree. */
  function num(v, dec) {
    const neg = v < 0;
    const s = Math.abs(v).toFixed(dec);
    const parts = s.split('.');
    const whole = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    return (neg ? '−' : '') + whole + (parts[1] ? '.' + parts[1] : '');
  }
  function esc(s) {
    return String(s).replace(/[&<>"]/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c];
    });
  }
  function byId(list, id) {
    for (let i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return list[0];
  }
  function optionOf(paramId, optId) {
    const p = byId(PARAMS, paramId);
    return byId(p.options, optId);
  }

  /* ---------------------------------------------------------- ONE arithmetic */
  /* The legend and the mouse-over read the same numbers out of here, so the two
     cannot disagree. Per series:
       mean   the average of the drawn values, NOT a sum — the number of points
              changes with the period, and a sum would jump for that reason
              alone. 87 000 puts a year of electricity demand at roughly the
              47 787 MWh the key figures already claim.
       mwh    mean * 87000 * f          — what the legend prints
       share  mean / total              — what the legend prints as %
     The mouse-over prints a POWER at one moment, in kW, on exactly the same
     base:  kW(i) = values[i] * kwPerUnit,  kwPerUnit = 87000 * f * 1000 / hours.
     So the box's own average, times the period's hours, is the legend's MWh to
     the last digit: mean(kW) * hours / 1000 === mean * 87000 * f. */
  function metrics(state) {
    const f = factorOf(state);
    const hours = hoursFor(state);
    const ser = seriesFor(state);
    let total = 0;
    ser.forEach(function (s) {
      s.mean = s.values.reduce(function (a, b) { return a + b; }, 0) / s.values.length;
      total += s.mean;
    });
    return {
      rows: ser.map(function (s) {
        s.mwh = s.mean * 87000 * f;
        s.share = total ? (s.mean / total) * 100 : 0;
        return s;
      }),
      total: total,
      hours: hours,
      kwPerUnit: (87000 * f * 1000) / hours,
    };
  }

  /* The floating box, shipped empty. Names and colour marks are fixed for a given
     state, so the hover only ever writes text into two kinds of node — and it
     lives INSIDE .res__chart (position: relative), absolutely placed, so it can
     never push the layout or reach past the 440 px column. */
  function cursorBoxHtml(state) {
    const rows = metrics(state).rows.map(function (s) {
      return '<span class="res__box-row">' +
        '<span class="res__legend-mark res__legend-mark--' + s.shape + ' res__legend-mark--s' + s.slot + '" aria-hidden="true"></span>' +
        '<span class="res__box-name">' + esc(s.name) + '</span>' +
        '<span class="res__box-val" data-slot="' + s.slot + '">—</span></span>';
    }).join('');
    return '<div class="res__box" hidden aria-hidden="true">' +
      '<span class="res__box-when">—</span>' +
      '<span class="res__box-rows">' + rows + '</span></div>' +
      '<p class="res__box-live" aria-live="polite"></p>';
  }

  function resultHtml(state) {
    const chart = byId(CHARTS, state.chart);
    const mode = byId(MODES, state.mode);
    const f = factorOf(state);
    const kpis = (KPIS[state.mode] || KPIS.energy).map(function (k) {
      const v = k.scale ? k.base * f : k.base;
      const dec = k.scale && v < 100 ? 1 : k.dec;
      return '<div class="res__kpi">' +
        '<span class="res__kpi-label">' + esc(k.label) + '</span>' +
        '<span class="res__kpi-value">' + num(v, dec) + '<span class="res__kpi-unit">' + esc(k.unit) + '</span></span>' +
        '<span class="res__kpi-delta">' + esc(k.delta) + ' vs start</span></div>';
    }).join('');
    const m = metrics(state);
    const legend = m.rows.map(function (s) {
      const mwh = s.mwh;
      return '<div class="res__legend-row">' +
        '<span class="res__legend-mark res__legend-mark--' + s.shape + ' res__legend-mark--s' + s.slot + '" aria-hidden="true"></span>' +
        '<span class="res__legend-name">' + esc(s.name) + '</span>' +
        '<span class="res__legend-val">' + num(mwh, 0) + ' MWh</span>' +
        '<span class="res__legend-share">' + num(s.share, 0) + ' %</span></div>';
    }).join('');
    return '<section class="res__panel" aria-label="Result">' +
      '<header class="res__head">' +
      '<span class="res__mark" aria-hidden="true">' + icon(chart.icon, 22) + '</span>' +
      '<span class="res__heads">' +
      '<h2 class="res__title">' + esc(chart.label) + '</h2>' +
      '<span class="res__sub">' + esc(mode.label) + ' · ' + esc(chart.blurb) + '</span>' +
      '</span></header>' +
      '<div class="res__kpis">' + kpis + '</div>' +
      '<div class="res__chart">' + chartSvg(state) + cursorBoxHtml(state) + '</div>' +
      '<div class="res__legend">' + legend + '</div>' +
      '</section>';
  }

  /* ------------------------------------------------------- the axis mouse-over */
  /* What the app's charts do (frontend/src/lib/charts.ts:189-197, `trigger:
     'axis'`): the pointer anywhere over the plot picks the nearest x and shows
     EVERY series at that x at once, under one vertical guide line. Not a
     per-point tooltip — the whole moment, read across.
     Here it is hand-wired, because this page loads no chart library at all.

     paintResult(el, state) is the only way in. It is safe to call over and over
     on the same element: the previous wiring is torn down first, and every node
     and every listener lives inside `el`, so nothing accumulates and nothing is
     ever parked on <body>. A reading that is open when the repaint comes is
     carried over to the new wiring (snapshot -> restore), clamped to the new
     point count — see paintResult. */

  const wiredOn = new WeakMap();
  const registry = [];                // still-attached wirings, for the leak check
  const LISTENERS_PER_WIRE = 8;

  /* Drop the wirings whose element has been thrown away wholesale — the lab
     rebuilds the whole stage on a theme switch, and those nodes are gone with
     their listeners. Keeps the count honest instead of ever-climbing. */
  function sweepRegistry() {
    for (let i = registry.length - 1; i >= 0; i--) {
      if (!registry[i].el.isConnected) registry.splice(i, 1);
    }
  }

  function reducedMotion() {
    return !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);
  }

  function wireCursor(root, state) {
    const holder = root.querySelector('.res__chart');
    const svg = root.querySelector('.res__svg');
    const box = root.querySelector('.res__box');
    const live = root.querySelector('.res__box-live');
    if (!holder || !svg || !box) return null;
    const cursor = svg.querySelector('.res__cursor');
    const hit = svg.querySelector('.res__hit');
    const lineEl = svg.querySelector('.res__cursor-line');
    if (!cursor || !hit || !lineEl) return null;

    const g = chartGeom(state);
    const m = metrics(state);
    const dots = {};
    [].forEach.call(svg.querySelectorAll('.res__cursor-dot'), function (d) { dots[d.dataset.slot] = d; });
    const vals = {};
    [].forEach.call(box.querySelectorAll('.res__box-val'), function (v) { vals[v.dataset.slot] = v; });
    const whenEl = box.querySelector('.res__box-when');
    const smooth = !reducedMotion();
    let shown = false;
    let at = -1;
    /* Where the box was put and what put it there, kept so a repaint can hand
       the reading over to the next wiring instead of dropping it. `via` is
       'pointer' (py is a real pixel row under the cursor) or 'key' (py is null,
       the box parks at the top of the plot). */
    let via = null;
    let atPy = null;

    function textFor(i) {
      const parts = [reading(state, i, g.n)];
      m.rows.forEach(function (s) { parts.push(s.name + ' ' + num(s.values[i] * m.kwPerUnit, 0) + ' kW'); });
      return parts.join(', ');
    }

    function place(px, py) {
      /* px/py are CSS pixels inside .res__chart. The box is clamped to the
         chart's own width, so it can never widen the column or open a
         sideways scrollbar; it flips to the left of the guide line when it
         would run past the right edge. */
      const hb = holder.getBoundingClientRect();
      const bw = box.offsetWidth, bh = box.offsetHeight;
      let left = px + 12;
      if (left + bw > hb.width) left = px - 12 - bw;
      if (left < 0) left = Math.max(0, Math.min(px + 12, hb.width - bw));
      let top = (py === null ? 6 : py - bh - 12);
      if (top < 0) top = py === null ? 0 : py + 14;
      if (top + bh > hb.height) top = Math.max(0, hb.height - bh);
      box.style.transform = 'translate(' + Math.round(left) + 'px,' + Math.round(top) + 'px)';
    }

    function show(i, py, announce, how) {
      i = i < 0 ? 0 : i >= g.n ? g.n - 1 : i;
      via = how || (py === null ? 'key' : 'pointer');
      atPy = py;
      const ux = g.x(i);
      if (i !== at) {
        at = i;
        lineEl.setAttribute('x1', ux.toFixed(1));
        lineEl.setAttribute('x2', ux.toFixed(1));
        m.rows.forEach(function (s) {
          const d = dots[s.slot];
          if (!d) return;
          d.setAttribute('cx', ux.toFixed(1));
          d.setAttribute('cy', g.y(s.values[i]).toFixed(1));
        });
        whenEl.textContent = reading(state, i, g.n);
        m.rows.forEach(function (s) {
          const v = vals[s.slot];
          if (v) v.textContent = num(s.values[i] * m.kwPerUnit, 0) + ' kW';
        });
      }
      if (!shown) {
        shown = true;
        cursor.setAttribute('data-on', 'yes');
        box.hidden = false;
        box.dataset.motion = smooth ? 'slide' : 'none';
      }
      /* px: the guide line's position in CSS pixels inside the holder. The SVG
         scales to the column, so go through its own box, never through 400. */
      const sb = svg.getBoundingClientRect();
      const hb = holder.getBoundingClientRect();
      const px = (sb.left - hb.left) + (ux / g.W) * sb.width;
      place(px, py);
      if (announce && live) live.textContent = textFor(i);
    }

    function hide() {
      if (!shown) return;
      shown = false;
      at = -1;
      via = null;
      atPy = null;
      cursor.setAttribute('data-on', 'no');
      box.hidden = true;
      if (live) live.textContent = '';
    }

    function indexAt(clientX) {
      const sb = svg.getBoundingClientRect();
      if (!sb.width) return 0;
      const ux = ((clientX - sb.left) / sb.width) * g.W;
      const span = g.W - g.P.l - g.P.r;
      return Math.round(((ux - g.P.l) / span) * (g.n - 1));
    }

    const onMove = function (e) {
      const hb = holder.getBoundingClientRect();
      show(indexAt(e.clientX), e.clientY - hb.top, false);
    };
    const onOut = function () { hide(); };
    const onEnd = function (e) { if (e.pointerType !== 'mouse') hide(); };
    const onKey = function (e) {
      if (e.key === 'Escape') { hide(); return; }
      let next = null;
      if (e.key === 'ArrowRight') next = (at < 0 ? -1 : at) + 1;
      else if (e.key === 'ArrowLeft') next = (at < 0 ? g.n : at) - 1;
      else if (e.key === 'Home') next = 0;
      else if (e.key === 'End') next = g.n - 1;
      if (next === null) return;
      e.preventDefault();
      show(next, null, true);
    };
    const onBlur = function () { hide(); };

    hit.addEventListener('pointermove', onMove);
    hit.addEventListener('pointerdown', onMove);
    hit.addEventListener('pointerleave', onOut);
    hit.addEventListener('pointercancel', onEnd);
    hit.addEventListener('pointerup', onEnd);
    svg.addEventListener('keydown', onKey);
    svg.addEventListener('blur', onBlur);
    hit.addEventListener('mouseleave', onOut);

    return {
      destroy: function () {
        hide();
        hit.removeEventListener('pointermove', onMove);
        hit.removeEventListener('pointerdown', onMove);
        hit.removeEventListener('pointerleave', onOut);
        hit.removeEventListener('pointercancel', onEnd);
        hit.removeEventListener('pointerup', onEnd);
        svg.removeEventListener('keydown', onKey);
        svg.removeEventListener('blur', onBlur);
        hit.removeEventListener('mouseleave', onOut);
      },
      show: show,
      hide: hide,
      indexAt: indexAt,
      /* What survives a repaint. Read BEFORE destroy(), which hides and so
         clears it. `at` is -1 when nothing was being read — then the fresh
         chart stays hidden, exactly as it ships. */
      snapshot: function () {
        return {
          at: at, py: atPy, via: via, n: g.n,
          focused: document.activeElement === svg,
        };
      },
      /* Put a snapshot back on a freshly painted chart. The index is clamped to
         THIS state's point count: a year is 180 points and a day 96, so index
         170 carried onto a day lands on the last point rather than nowhere.
         Never announces — the state change was the user's own doing and the
         mechanism that made it owns the announcement. */
      restore: function (snap) {
        if (!snap || snap.at < 0) return;
        const i = snap.at >= g.n ? g.n - 1 : snap.at;
        show(i, snap.via === 'key' ? null : snap.py, false, snap.via);
        /* Focus goes back ONLY if the chart itself was holding it: the repaint
           destroyed the very node that had it, and without this the arrow keys
           stop working on a reading that is still on screen. If a control in
           the mechanism had focus (the ordinary case — that control is what
           caused the repaint), it is left alone. preventScroll, because the
           reader did not ask the page to jump. */
        if (snap.focused) { try { svg.focus({ preventScroll: true }); } catch (e) { svg.focus(); } }
      },
    };
  }

  function paintResult(el, state) {
    if (!el) return null;
    const prev = wiredOn.get(el);
    /* The reading is handed over, not thrown away. Repainting is what a
       mechanism does on EVERY state change, and the whole point of this page is
       to change the chart and watch the same moment move: blanking the box on
       the keystroke that made the change destroys the comparison being made. */
    let carry = null;
    if (prev) {
      try { carry = prev.snapshot(); } catch (e) { /* never take the page down */ }
      try { prev.destroy(); } catch (e) { /* never take the page down */ }
      wiredOn.delete(el);
    }
    for (let i = registry.length - 1; i >= 0; i--) if (registry[i].el === el) registry.splice(i, 1);
    sweepRegistry();
    el.innerHTML = resultHtml(state);
    const inst = wireCursor(el, state);
    if (inst) {
      wiredOn.set(el, inst);
      registry.push({ el: el, inst: inst });
      try { inst.restore(carry); } catch (e) { /* never take the page down */ }
    }
    return inst;
  }

  /* What the leak check reads: one wiring per painted result, never more, and
     nothing of the mouse-over parked on <body>. */
  function cursorStats() {
    sweepRegistry();
    return {
      wirings: registry.length,
      listeners: registry.length * LISTENERS_PER_WIRE,
      boxes: document.querySelectorAll('.res__box').length,
      boxesOnBody: document.body ? document.body.querySelectorAll(':scope > .res__box, :scope > .res__box-live').length : 0,
      bodyChildren: document.body ? document.body.children.length : 0,
    };
  }

  /* ------------------------------------------------------------- the sentence */

  const PERIOD_PHRASE = { year: 'over a full year', summer: 'over one summer week', winter: 'over one winter week', day: 'over a single day' };
  const CARRIER_PHRASE = { elec: 'for electricity', heat: 'for heat', all: 'for all carriers' };
  const RES_PHRASE = { quarter: 'in quarter-hour steps', hour: 'in hourly steps', day: 'in daily steps' };

  function periodPhrase(state) {
    if (!state.win) return PERIOD_PHRASE[state.period];
    const w = winOf(state);
    const p = nearestPreset(w);
    if (p) return PERIOD_PHRASE[p];
    const span = w.d1 - w.d0;
    if (span >= 320) return PERIOD_PHRASE.year;
    if (span <= 1.5) return 'over one day (' + dateOf(w.d0) + ')';
    return 'from ' + dateOf(w.d0) + ' to ' + dateOf(Math.min(364.5, w.d1));
  }

  /* The same phrase for a bare window, for a variant's own chrome. */
  function windowLabel(w) {
    const cw = clampWin(w);
    return cw ? periodPhrase({ win: cw }) : PERIOD_PHRASE.year;
  }

  function label(state) {
    const chart = byId(CHARTS, state.chart);
    const mode = byId(MODES, state.mode);
    return mode.label + ' — ' + chart.label + ', ' + periodPhrase(state) + ', ' +
      CARRIER_PHRASE[state.carrier] + ', ' + RES_PHRASE[state.resolution] + '.';
  }

  /* --------------------------------------------------------------- reconcile */
  /* Mode and chart must always agree, whatever a mechanism does. Set a chart and
     the mode follows it; set a mode and the chart jumps to that mode's first. */

  function has(list, id) {
    for (let i = 0; i < list.length; i++) if (list[i].id === id) return true;
    return false;
  }

  function reconcile(prev, patch) {
    const next = Object.assign({}, DEFAULT, prev, patch || {});
    if (!has(CHARTS, next.chart)) next.chart = DEFAULT.chart;
    if (!has(MODES, next.mode)) next.mode = DEFAULT.mode;
    PARAMS.forEach(function (p) { if (!has(p.options, next[p.id])) next[p.id] = DEFAULT[p.id]; });
    /* The window: setting one that lands on a preset becomes that preset
       (window off); setting a period explicitly always wins over an old
       window. So `period` keeps meaning what it always meant, and `win` only
       exists while the view is genuinely free. */
    if (patch && patch.win !== undefined) {
      const cw = clampWin(patch.win);
      const p = nearestPreset(cw);
      if (p) { next.period = p; delete next.win; }
      else if (cw) { next.win = cw; }
      else delete next.win;
    } else if (patch && patch.period) {
      delete next.win;
    } else if (next.win) {
      next.win = clampWin(next.win) || undefined;
      if (!next.win) delete next.win;
    }
    if (patch && patch.chart) {
      next.mode = byId(CHARTS, next.chart).mode;
    } else if (patch && patch.mode) {
      const cur = byId(CHARTS, next.chart);
      if (cur.mode !== next.mode) {
        const first = CHARTS.filter(function (c) { return c.mode === next.mode; })[0];
        if (first) next.chart = first.id;
      }
    }
    return next;
  }

  /* ---------------------------------------------------- the overview strip */
  /* The whole model year, small, with the current window drawn as a band.
     This only DRAWS; all interaction belongs to the variant that mounts it.
     The lines reuse the res__line--slot classes, so they take the same series
     colours as the big chart without one extra rule of CSS. */
  function navSvg(state, opts) {
    const o = opts || {};
    const W = 400, H = o.h || 34, PL = 6, PR = 6, PT = 3;
    const PB = o.ticks === false ? 2 : 9;
    const yearState = Object.assign({}, state, { period: 'year', resolution: 'hour' });
    delete yearState.win;
    const ser = seriesFor(yearState);
    let max = 0;
    ser.forEach(function (s) { s.values.forEach(function (v) { if (v > max) max = v; }); });
    if (max <= 0) max = 1;
    const n = ser[0].values.length;
    const x = function (i) { return PL + (i / (n - 1)) * (W - PL - PR); };
    const y = function (v) { return H - PB - (v / max) * (H - PT - PB); };
    const lines = ser.map(function (s) {
      const d = s.values.map(function (v, i) { return (i ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(v).toFixed(1); }).join(' ');
      return '<path class="res__line res__line--' + s.slot + ' nav__line" d="' + d + '"/>';
    }).join('');
    const w = winOf(state);
    const px0 = PL + (w.d0 / 365) * (W - PL - PR);
    const px1 = PL + (w.d1 / 365) * (W - PL - PR);
    const band = '<rect class="nav__band" x="' + px0.toFixed(1) + '" y="0.75" width="' +
      Math.max(2, px1 - px0).toFixed(1) + '" height="' + (H - 1.5) + '" rx="2"/>' +
      '<line class="nav__edge" x1="' + px0.toFixed(1) + '" x2="' + px0.toFixed(1) + '" y1="0" y2="' + H + '"/>' +
      '<line class="nav__edge" x1="' + px1.toFixed(1) + '" x2="' + px1.toFixed(1) + '" y1="0" y2="' + H + '"/>';
    let months = '';
    if (o.ticks !== false) {
      let acc = 0;
      months = MONTHS.map(function (m, i) {
        const mx = PL + ((acc + MONTH_LEN[i] / 2) / 365) * (W - PL - PR);
        acc += MONTH_LEN[i];
        return '<text class="nav__tick" x="' + mx.toFixed(1) + '" y="' + (H - 1.5) + '" text-anchor="middle">' + m.charAt(0) + '</text>';
      }).join('');
    }
    return '<svg class="nav__svg" viewBox="0 0 ' + W + ' ' + H + '"' +
      ' data-pl="' + PL + '" data-pr="' + PR + '" data-w="' + W + '"' +
      ' preserveAspectRatio="none" aria-hidden="true">' + lines + band + months + '</svg>';
  }

  /* Pointer x -> day of year, for a variant wiring its own brush or drag. */
  function navDayAt(svgEl, clientX) {
    const r = svgEl.getBoundingClientRect();
    const PL = Number(svgEl.dataset.pl) || 6, PR = Number(svgEl.dataset.pr) || 6, W = Number(svgEl.dataset.w) || 400;
    const fx = ((clientX - r.left) / Math.max(1, r.width)) * W;
    return Math.max(0, Math.min(365, ((fx - PL) / (W - PL - PR)) * 365));
  }

  window.LAB = Object.assign(window.LAB || {}, {
    PRESET_WINDOWS: PRESET_WINDOWS,
    winOf: winOf,
    clampWin: clampWin,
    nearestPreset: nearestPreset,
    windowLabel: windowLabel,
    factorOf: factorOf,
    hoursFor: hoursFor,
    navSvg: navSvg,
    navDayAt: navDayAt,
    MODES: MODES,
    CHARTS: CHARTS,
    PARAMS: PARAMS,
    KPIS: KPIS,
    LEGEND: LEGEND,
    DEFAULT: DEFAULT,
    ICON_NAMES: Object.keys(ICONS),
    icon: icon,
    chartSvg: chartSvg,
    chartGeom: chartGeom,
    resultHtml: resultHtml,
    paintResult: paintResult,
    cursorStats: cursorStats,
    reading: reading,
    metrics: metrics,
    label: label,
    reconcile: reconcile,
    num: num,
    chartsOf: function (modeId) { return CHARTS.filter(function (c) { return c.mode === modeId; }); },
    chart: function (id) { return byId(CHARTS, id); },
    mode: function (id) { return byId(MODES, id); },
    param: function (id) { return byId(PARAMS, id); },
    option: optionOf,
    esc: esc,
  });

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_META = window.LAB_META || {};
})();
