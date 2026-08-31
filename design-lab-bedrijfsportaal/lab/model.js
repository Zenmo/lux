/* ===========================================================================
   The lab's MODEL — one company, its 43 controls, its chart catalogue, and a
   deterministic year of quarter hours to draw with.

   WHAT IS REAL AND WHAT IS A STAND-IN. Say it once, here, and mark it on
   screen everywhere else:

     REAL   the 43 controls: ids, kinds, groups, labels, ranges, which are
            served and which are blocked-with-a-reason. Taken 1:1 out of
            backend/UIService/src/main/java/energy/lux/uiservices/catalog/
            CompanyCatalog.java, which took them off the AnyLogic UI_company
            screen. Cross-checked against the shape names in
            zero_Interface-Loader/_alp/Agents/UI_company/Levels/Level.level.xml.
     REAL   the chart catalogue and its three modes: frontend/src/lib/results.ts,
            plus the four Energy / four Financial / one Sustainability lists
            that UI_company.f_setResultsUIPresets hands to BOTH of its result
            panels.
     STAND-IN  every NUMBER. The company, its address, its capacities, its
            fleet, the 35 040 quarter hours — all generated here from a seeded
            PRNG so the pictures have plausible shapes. Not one of them came
            from an engine run. The shell prints that at the top of every page
            and never lets you forget it.

   Nothing in this folder talks to a backend. That is the issue's own
   instruction ("Only make a skeleton/scaffolding to show the UI/UX, so don't
   link it yet with the backend/API"), and it is why every variant can be read
   in a browser with no engine, no gradle and no npm install.
   =========================================================================== */

/* ── a seeded PRNG, so every reader sees the same picture ─────────────────── */
function mulberry32(a) {
  return function () {
    a |= 0; a = (a + 0x6D2B79F5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

/* ===========================================================================
   1. THE CONNECTION AND ITS OWNER
   The document GET /company returns, minus the parts that are per-control.
   =========================================================================== */

export const OWNED = [
  { id: 'GC-4821', label: 'Aansluiting 1: Ambachtsweg 12', address: 'Ambachtsweg 12, Nijverdal',
    physical_kW: 1250, delivery_kW: 800, feedin_kW: 400, active: true },
  { id: 'GC-4822', label: 'Aansluiting 2: Ambachtsweg 14', address: 'Ambachtsweg 14, Nijverdal',
    physical_kW: 630, delivery_kW: 500, feedin_kW: 250, active: true },
  { id: 'GC-4907', label: 'Aansluiting 3: Handelskade 3', address: 'Handelskade 3, Nijverdal',
    physical_kW: 250, delivery_kW: 160, feedin_kW: 80, active: false },
]

export const COMPANY = {
  owner: 'Van Dijk Logistiek B.V.',
  type: 'GCUtility',
  detailed: true,          // "detailed" vs "generic" company — the issue names both
  ownedConnections: OWNED,
  /** gr_table_nfato — the capacity-sharing row, which only some connections have. */
  nfato: { active: true, delivery_kW: 150, feedin_kW: -50 },
  fleet: { CAR: 14, VAN: 9, TRUCK: 6 },
  roofPvPotential_kW: 940,
}

/* ===========================================================================
   2. THE 43 CONTROLS
   Group order, ids, kinds, ranges and the blocked reasons are CompanyCatalog's.
   `served:false` rows carry `reason`, and every variant must render them
   disabled WITH that reason rather than hiding them — the honesty rule the
   lux2 company screen already follows.
   =========================================================================== */

const WHY_DEV_NAV =
  'AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de ' +
  'AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent.'

const WHY_HEATING_CUSTOM =
  '"Custom" is in de bron geen warmtetype dat gebouwd kan worden: f_setHeatingType heeft er geen case voor, ' +
  'dus kiezen zou de warmte-installatie verwijderen zonder er een terug te zetten. De vier echte types ' +
  '(HR-ketel, hybride WP, elektrische WP, warmtenet) werken wel.'

const sl = (id, unit, min, max, step, value, extra) =>
  Object.assign({ id, kind: 'slider', unit, min, max, step, value, served: true }, extra)
const cb = (id, value, extra) =>
  Object.assign({ id, kind: 'checkbox', value, served: true }, extra)
const btn = (id, extra) => Object.assign({ id, kind: 'button', served: true }, extra)

/** The eight groups of GET /company, in CompanyCatalog's own order. */
export const GROUPS = [
  {
    id: 'identity', labelKey: 'grp.identity', controls: [
      { id: 'cb_selectGC', kind: 'combo', served: true, value: 0,
        options: OWNED.map((c) => c.label), source: 'f_selectDifferentOwnedGC(index)' },
      btn('button_returnToMainUI', { source: 'zero_Interface.va_Interface.navigateTo()' }),
      btn('button1', { served: false, reason: WHY_DEV_NAV, source: 'p_gridConnection.va_gridConnection.navigateTo()' }),
      btn('button2', { served: false, reason: WHY_DEV_NAV, source: 'GIS_Building.va_building.navigateTo()' }),
      btn('button3', { served: false, reason: WHY_DEV_NAV, source: 'p_owner.va_ConnectionOwner.navigateTo()' }),
    ],
  },
  {
    id: 'scenario', labelKey: 'grp.scenario', controls: [
      { id: 'rb_scenariosPrivateUI', kind: 'radio', served: true, value: 0,
        optionKeys: ['opt.scenario.current', 'opt.scenario.future', 'opt.scenario.custom'],
        scenarioTracked: true, source: 'f_setScenario(rb_scenariosPrivateUI.getValue())' },
    ],
  },
  {
    id: 'grid', labelKey: 'grp.grid', controls: [
      sl('sl_GCCapacityCompany', 'kW', 0, 1250, 1, 800, { source: 'f_setGCCapacity(GC, v, "DELIVERY")' }),
      sl('sl_GCCapacityCompany_Feedin', 'kW', 0, 1250, 1, 400, { source: 'f_setGCCapacity(GC, v, "FEEDIN")' }),
      cb('cb_curtailmentCompany', false, { source: 'f_setExternalAssetManagement(J_CurtailManagementContractCapacity)' }),
    ],
  },
  {
    id: 'electricity', labelKey: 'grp.electricity', controls: [
      sl('sl_rooftopPVCompany', 'kW', 210, 940, 1, 210, { source: 'f_setPVSystem(GC, v)' }),
      sl('sl_batteryCompany', 'kWh', 0, 1000, 1, 0, { source: 'f_setBattery(GC, v)' }),
      sl('sl_electricityDemandCompanyReduction', '%', -50, 50, 1, 0, { source: 'SliderEffects.setDemandReduction' }),
    ],
  },
  {
    id: 'heat', labelKey: 'grp.heat', controls: [
      { id: 'rb_heatingTypePrivateUI', kind: 'radio', served: true, value: 0,
        optionKeys: ['opt.heat.gas', 'opt.heat.hybrid', 'opt.heat.electric', 'opt.heat.district', 'opt.heat.custom'],
        disabledOptions: [4], optionReason: WHY_HEATING_CUSTOM, source: 'f_setHeatingType(GC, type)' },
      sl('sl_heatDemandCompanyReduction', '%', -50, 50, 1, 0, { source: 'SliderEffects.setHeatDemandReduction' }),
    ],
  },
  {
    id: 'mobility', labelKey: 'grp.mobility', controls: [
      sl('sl_mobilityDemandCompanyReduction', '%', -50, 50, 1, 0, { source: 'SliderEffects.setMobilityDemandReduction' }),
      cb('cb_smartChargingCompany', true, { source: 'f_addChargingManagement(MAX_POWER | SIMPLE)' }),
      // The nine vehicle sliders: 3 fuels x car/van/truck. Bounds come from the fleet, as
      // VehicleScenario.companySliders computes them.
      sl('sl_electricCarsCompany', 'voertuigen', 0, 14, 1, 5, { vehicleType: 'CAR', fuel: 'electric', boundsSource: 'fleet' }),
      sl('sl_hydrogenCarsCompany', 'voertuigen', 0, 14, 1, 0, { vehicleType: 'CAR', fuel: 'hydrogen', boundsSource: 'fleet' }),
      sl('sl_petroleumFuelCarsCompany', 'voertuigen', 0, 14, 1, 9, { vehicleType: 'CAR', fuel: 'fossil', boundsSource: 'fleet' }),
      sl('sl_electricVansCompany', 'voertuigen', 0, 9, 1, 2, { vehicleType: 'VAN', fuel: 'electric', boundsSource: 'fleet' }),
      sl('sl_hydrogenVansCompany', 'voertuigen', 0, 9, 1, 0, { vehicleType: 'VAN', fuel: 'hydrogen', boundsSource: 'fleet' }),
      sl('sl_petroleumFuelVansCompany', 'voertuigen', 0, 9, 1, 7, { vehicleType: 'VAN', fuel: 'fossil', boundsSource: 'fleet' }),
      sl('sl_electricTrucksCompany', 'voertuigen', 0, 6, 1, 1, { vehicleType: 'TRUCK', fuel: 'electric', boundsSource: 'scenario' }),
      sl('sl_hydrogenTrucksCompany', 'voertuigen', 0, 6, 1, 1, { vehicleType: 'TRUCK', fuel: 'hydrogen', boundsSource: 'scenario' }),
      sl('sl_petroleumFuelTrucksCompany', 'voertuigen', 0, 6, 1, 4, { vehicleType: 'TRUCK', fuel: 'fossil', boundsSource: 'scenario' }),
      btn('button_openVehicleTripsConfigurationMenu_car', { vehicleType: 'CAR', opens: 'tripconfig' }),
      btn('button_openVehicleTripsConfigurationMenu_van', { vehicleType: 'VAN', opens: 'tripconfig' }),
      btn('button_openVehicleTripsConfigurationMenu_truck', { vehicleType: 'TRUCK', opens: 'tripconfig' }),
    ],
  },
  {
    id: 'tripconfig', labelKey: 'grp.tripconfig', dialog: true, controls: [
      cb('cb_configureVehicleTrips_dailyDistinction', false, { source: 'f_activateDailyDifferenceButtons(b)' }),
      cb('cb_configureVehicleTripsMonday', true), cb('cb_configureVehicleTripsTuesday', true),
      cb('cb_configureVehicleTripsWednesday', true), cb('cb_configureVehicleTripsThursday', true),
      cb('cb_configureVehicleTripsFriday', true), cb('cb_configureVehicleTripsSaturday', false),
      cb('cb_configureVehicleTripsSunday', false),
      btn('button_confirm_configureVehicleTrips', { source: 'f_confirmVehicleTripsConfiguration(type)' }),
      btn('button_cancel_configureVehicleTrips', { source: 'f_closeVehicleTripsConfigurationMenu()' }),
      btn('button_configureVehicleTrips_reset', { source: 'f_resetAllVehiclesToOriginalTripTracker()' }),
      { id: 'eb_configureVehicleTrips_weeklyDistance_km', kind: 'editbox', unit: 'km', served: true, value: 640,
        source: 'eb_configureVehicleTrips_weeklyDistance_km.getDoubleValue()' },
    ],
  },
  {
    id: 'run', labelKey: 'grp.run', controls: [
      { id: 'gr_simulateYearToCalculateKPIs', kind: 'composite', served: true, source: 'f_rapidRunFromCompanyUI()' },
      { id: 'button_errorOK', kind: 'composite', served: true, source: 'gr_errorScreen.setVisible(false)' },
      { id: 'gr_GCisPausedScreenText', kind: 'composite', served: true, value: 1,
        source: 'f_setActive(b, timeParameters, timeVariables)' },
    ],
  },
]

/** Flat list of all 43. */
export const CONTROLS = GROUPS.flatMap((g) => g.controls.map((c) => Object.assign({ group: g.id }, c)))

export const COVERAGE = {
  total: CONTROLS.length,
  live: CONTROLS.filter((c) => c.served).length,
  blocked: CONTROLS.filter((c) => !c.served).length,
}

/** The three carrier stacks the original draws down its left column, and what belongs in each. */
export const STACKS = [
  { id: 'heat', labelKey: 'stack.heat', icon: 'flame', tokenVar: '--lux-type-heat',
    ids: ['rb_heatingTypePrivateUI', 'sl_heatDemandCompanyReduction'] },
  { id: 'electricity', labelKey: 'stack.electricity', icon: 'bolt', tokenVar: '--lux-type-electricity',
    ids: ['sl_rooftopPVCompany', 'sl_batteryCompany', 'sl_electricityDemandCompanyReduction', 'cb_curtailmentCompany'] },
  { id: 'transport', labelKey: 'stack.transport', icon: 'truck', tokenVar: '--lux-type-transport',
    ids: ['sl_mobilityDemandCompanyReduction', 'cb_smartChargingCompany'],
    vehicles: [
      { labelKey: 'veh.cars', type: 'CAR',
        ids: ['sl_electricCarsCompany', 'sl_hydrogenCarsCompany', 'sl_petroleumFuelCarsCompany'],
        button: 'button_openVehicleTripsConfigurationMenu_car' },
      { labelKey: 'veh.vans', type: 'VAN',
        ids: ['sl_electricVansCompany', 'sl_hydrogenVansCompany', 'sl_petroleumFuelVansCompany'],
        button: 'button_openVehicleTripsConfigurationMenu_van' },
      { labelKey: 'veh.trucks', type: 'TRUCK',
        ids: ['sl_electricTrucksCompany', 'sl_hydrogenTrucksCompany', 'sl_petroleumFuelTrucksCompany'],
        button: 'button_openVehicleTripsConfigurationMenu_truck' },
    ] },
  { id: 'grid', labelKey: 'grp.grid', icon: 'plug', tokenVar: '--lux-type-ehub',
    ids: ['sl_GCCapacityCompany', 'sl_GCCapacityCompany_Feedin'] },
]

export function controlById(id) { return CONTROLS.find((c) => c.id === id) }

/* ===========================================================================
   3. THE CHART CATALOGUE
   The three modes of frontend/src/lib/results.ts. `inPortal` marks the nine
   the AnyLogic portal itself offered (f_setResultsUIPresets hands exactly
   PROFILES / BAR_TOTALS / LOAD_DURATION_CURVES / SANKEY, then ENERGY_COSTS /
   CONNECTION_COSTS / CAPEX_AND_OPEX / TOTAL_COSTS, then CO2 to BOTH panels).
   The other five exist in the lux2 registry and are reachable here — the
   design is allowed to offer more than the original, never less.
   =========================================================================== */

export const MODES = [
  { id: 'energy', labelKey: 'mode.energy', icon: 'bolt' },
  { id: 'economic', labelKey: 'mode.economic', icon: 'euro' },
  { id: 'sustainability', labelKey: 'mode.sustainability', icon: 'leaf' },
]

const VIEWS_PROFILE = [
  { id: 'live', labelKey: 'view.live' },
  { id: 'impexp', labelKey: 'view.impexp' },
  { id: 'consprod', labelKey: 'view.consprod' },
]

export const CHARTS = [
  // ── Energie ────────────────────────────────────────────────────────────
  { id: 'profielen', mode: 'energy', draw: 'profile', inPortal: true, aspect: 0.62,
    views: VIEWS_PROFILE, periods: true, kpis: ['imported', 'exported', 'peakImport', 'peakExport'] },
  { id: 'aansluitingen', mode: 'energy', draw: 'totals', inPortal: true, aspect: 0.72,
    carriers: true, kpis: [] },
  { id: 'netbelasting', mode: 'energy', draw: 'ldc', inPortal: true, aspect: 0.66,
    periods: true, kpis: ['peakImport', 'peakExport', 'overContract'] },
  { id: 'sankey', mode: 'energy', draw: 'sankey', inPortal: true, aspect: 0.86, kpis: [] },
  { id: 'batteries', mode: 'energy', draw: 'battery', inPortal: false, aspect: 0.58,
    periods: true, kpis: [] },
  { id: 'balans', mode: 'energy', draw: 'balance', inPortal: false, aspect: 0.58,
    periods: true, kpis: ['selfConsumption', 'selfSufficiency'] },
  { id: 'apparaten', mode: 'energy', draw: 'appliances', inPortal: false, aspect: 0.62,
    periods: true, kpis: [] },
  { id: 'gto', mode: 'energy', draw: 'gto', inPortal: false, aspect: 0.55, kpis: [] },
  { id: 'gelijktijdigheid', mode: 'energy', draw: 'simultaneity', inPortal: false, aspect: 0.55, kpis: [] },
  // ── Financieel ─────────────────────────────────────────────────────────
  { id: 'energyCosts', mode: 'economic', draw: 'costbars', inPortal: true, aspect: 0.62, kpis: ['totalCost'] },
  { id: 'connectionCosts', mode: 'economic', draw: 'costbars', inPortal: true, aspect: 0.62, kpis: [] },
  { id: 'capexOpex', mode: 'economic', draw: 'costbars', inPortal: true, aspect: 0.62, kpis: [] },
  { id: 'totalCosts', mode: 'economic', draw: 'costdonut', inPortal: true, aspect: 0.8, kpis: ['totalCost'] },
  // ── Duurzaamheid ───────────────────────────────────────────────────────
  { id: 'co2', mode: 'sustainability', draw: 'co2', inPortal: true, aspect: 0.62, kpis: ['co2'] },
]

export function chartById(id) { return CHARTS.find((c) => c.id === id) }
export function chartsOf(mode) { return CHARTS.filter((c) => c.mode === mode) }

/** The four windows on the model year the whole app shares. Days are 0-based. */
export const PERIODS = [
  { id: 'year', labelKey: 'period.year', d0: 0, d1: 365 },
  { id: 'winter', labelKey: 'period.winter', d0: 20, d1: 27 },
  { id: 'summer', labelKey: 'period.summer', d0: 190, d1: 197 },
  { id: 'day', labelKey: 'period.day', d0: 46, d1: 47 },
]
export function periodById(id) { return PERIODS.find((p) => p.id === id) || PERIODS[0] }

export const CARRIERS = [
  { id: 'electricity', labelKey: 'carrier.electricity', tokenVar: '--lux-series-electricity' },
  { id: 'heat', labelKey: 'carrier.heat', tokenVar: '--lux-series-gas' },
  { id: 'gas', labelKey: 'carrier.gas', tokenVar: '--lux-series-fuel' },
  { id: 'fuel', labelKey: 'carrier.fuel', tokenVar: '--lux-total-fuel' },
]

/** Ready-made boards, so the "several charts at once" ask has a one-click starting point. */
export const PRESETS = [
  { id: 'grid', labelKey: 'board.preset.grid', charts: ['profielen', 'netbelasting', 'gelijktijdigheid', 'gto'] },
  { id: 'money', labelKey: 'board.preset.money', charts: ['totalCosts', 'energyCosts', 'connectionCosts', 'capexOpex'] },
  { id: 'green', labelKey: 'board.preset.green', charts: ['co2', 'sankey', 'balans', 'aansluitingen'] },
  { id: 'all', labelKey: 'board.preset.all', charts: CHARTS.map((c) => c.id) },
]

/* ===========================================================================
   4. THE YEAR
   35 040 quarter hours, generated once, deterministically. A logistics company:
   a weekday shape with a morning ramp and an evening truck-charging peak, a
   summer PV bulge, a winter heat draw, and enough noise that the load duration
   curve is not a straight line.
   =========================================================================== */

const QH_PER_DAY = 96
const DAYS = 365
export const QH_TOTAL = QH_PER_DAY * DAYS

function buildYear() {
  const rnd = mulberry32(20260143)
  const demand = new Float32Array(QH_TOTAL)   // kW, always >= 0
  const pv = new Float32Array(QH_TOTAL)       // kW produced
  const ev = new Float32Array(QH_TOTAL)       // kW into vehicles
  const heat = new Float32Array(QH_TOTAL)     // kW thermal
  for (let d = 0; d < DAYS; d++) {
    const dow = (d + 3) % 7                        // 2026-01-01 was a Thursday
    const weekend = dow === 5 || dow === 6
    const season = Math.cos(((d - 10) / DAYS) * 2 * Math.PI)   // +1 in January, -1 in July
    const daylight = Math.max(0, 1 - Math.abs(season) * 0.35)
    for (let q = 0; q < QH_PER_DAY; q++) {
      const i = d * QH_PER_DAY + q
      const h = q / 4
      // base process load: flat night floor, working-hours plateau
      const shift = h > 6 && h < 18 ? 1 : 0.22
      const ramp = h > 5.5 && h < 7.5 ? (h - 5.5) / 2 : h > 17 && h < 19 ? (19 - h) / 2 : 1
      const base = (weekend ? 95 : 240) * shift * Math.min(1, ramp) + 60
      demand[i] = base * (0.92 + rnd() * 0.16)
      // rooftop PV, a clipped sine around solar noon
      const sun = Math.sin(((h - 5.5) / 13) * Math.PI)
      pv[i] = sun > 0 ? 210 * sun * daylight * (0.7 + rnd() * 0.45) : 0
      // truck and van charging: an evening block on working days
      ev[i] = !weekend && h >= 18 && h < 23 ? 130 * (0.6 + rnd() * 0.7) : (h < 5 ? 24 * rnd() : 0)
      // heat: winter-weighted, working hours
      heat[i] = Math.max(0, (season * 0.5 + 0.55) * (weekend ? 40 : 130) * shift * (0.85 + rnd() * 0.3))
    }
  }
  return { demand, pv, ev, heat }
}

export const YEAR = buildYear()

/** The net exchange with the grid, kW. Positive = import, negative = export. */
export function netAt(i, opts) {
  const o = opts || {}
  const pvScale = (o.pv_kW != null ? o.pv_kW : 210) / 210
  const savings = 1 - (o.savings_pct || 0) / 100
  const evScale = o.evShare != null ? o.evShare : 1
  return YEAR.demand[i] * savings + YEAR.ev[i] * evScale - YEAR.pv[i] * pvScale
}

/** The quarter-hour index range of a period. */
export function rangeOf(period) {
  const p = periodById(period)
  return [p.d0 * QH_PER_DAY, Math.min(QH_TOTAL, p.d1 * QH_PER_DAY)]
}

/**
 * Down-sample a range to at most `n` points, keeping the extremes of each bucket so peaks
 * survive. Returns {min, max, mean} triples — a profile drawn from the means alone would flatten
 * exactly the peaks the whole screen is about.
 */
export function series(period, opts, n) {
  const [a, b] = rangeOf(period)
  const want = n || 400
  const span = b - a
  const step = Math.max(1, Math.floor(span / want))
  const out = []
  for (let i = a; i < b; i += step) {
    let mn = Infinity, mx = -Infinity, sum = 0, k = 0
    for (let j = i; j < Math.min(b, i + step); j++) {
      const v = netAt(j, opts)
      if (v < mn) mn = v
      if (v > mx) mx = v
      sum += v; k++
    }
    out.push({ min: mn, max: mx, mean: sum / k, i })
  }
  return out
}

/** The whole-window statistics every key figure and legend value is read from. */
export function metrics(period, opts) {
  const [a, b] = rangeOf(period)
  let imp = 0, exp = 0, cons = 0, prod = 0, self = 0, pkI = 0, pkE = 0, over = 0
  const contract = (opts && opts.contract_kW) || 800
  for (let i = a; i < b; i++) {
    const n = netAt(i, opts)
    const c = YEAR.demand[i] * (1 - ((opts && opts.savings_pct) || 0) / 100) + YEAR.ev[i]
    const p = YEAR.pv[i] * (((opts && opts.pv_kW) != null ? opts.pv_kW : 210) / 210)
    cons += c / 4; prod += p / 4
    self += Math.min(c, p) / 4
    if (n > 0) { imp += n / 4; if (n > pkI) pkI = n; if (n > contract) over += 0.25 }
    else { exp += -n / 4; if (-n > pkE) pkE = -n }
  }
  const k = 1 / 1000  // kWh -> MWh
  return {
    imported_MWh: imp * k, exported_MWh: exp * k,
    consumption_MWh: cons * k, production_MWh: prod * k, selfConsumed_MWh: self * k,
    peakImport_kW: pkI, peakExport_kW: pkE,
    overContract_h: over,
    selfSufficiency_pct: cons > 0 ? (self / cons) * 100 : 0,
    co2_t: (imp * 0.268) / 1000,
    cost_eur: imp * 0.14 + Math.max(0, pkI - 500) * 45 + 5400,
  }
}

/* ── formatting ──────────────────────────────────────────────────────────── */
const nf = (d) => new Intl.NumberFormat('nl-NL', { minimumFractionDigits: d, maximumFractionDigits: d })
export const fmt = {
  kW: (v) => nf(0).format(Math.round(v)) + ' kW',
  kWh: (v) => nf(0).format(Math.round(v)) + ' kWh',
  MWh: (v) => nf(v < 10 ? 1 : 0).format(v) + ' MWh',
  pct: (v) => nf(0).format(Math.round(v)) + ' %',
  h: (v) => nf(0).format(Math.round(v)) + ' h',
  t: (v) => nf(1).format(v) + ' t',
  eur: (v) => '€ ' + nf(0).format(Math.round(v)),
  n: (v) => nf(0).format(v),
  signed: (v, unit) => (v > 0 ? '+' : v < 0 ? '−' : '') + nf(0).format(Math.abs(Math.round(v))) + ' ' + unit,
}
