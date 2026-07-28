// The content register for the ⓘ info system (docs/ui STEP 3). Three levels per chart/card:
//   what   — one sentence: WHAT the chart shows.
//   read   — HOW you read it (axes, signs, definitions).
//   source — ORIGIN + FAITHFULNESS: which AnyLogic Chart* agent, and what is faithful vs reconstructed.
//
// A-16 sweep (27 Jul 2026): the texts themselves moved into the string table (`lib/i18n/labels.ts`,
// keys `info.<chart>.what|read|source`), so they switch with the NL/EN header switch like every other
// label. What is left here is the register: which chart owns which three rows. `InfoPopover.svelte`
// resolves them with `t()`.
//
// The texts are deliberately CONSERVATIVE and verifiable: they describe what the code mechanically does
// and where the data comes from (from spike/PHASE2_RESULTS.md + docs/ui/STAGE1_VERTICAL_SLICE.md), and
// they invent NO physics interpretations.

import type { LabelKey } from './i18n/labels.js'

export interface ChartInfo {
  readonly what: LabelKey
  readonly read: LabelKey
  readonly source: LabelKey
}

export const CHART_INFO: Readonly<Record<string, ChartInfo>> = {
  kpiSummary: { what: 'info.kpiSummary.what', read: 'info.kpiSummary.read', source: 'info.kpiSummary.source' },
  balans: { what: 'info.balans.what', read: 'info.balans.read', source: 'info.balans.source' },
  profielen: { what: 'info.profielen.what', read: 'info.profielen.read', source: 'info.profielen.source' },
  apparaten: { what: 'info.apparaten.what', read: 'info.apparaten.read', source: 'info.apparaten.source' },
  aansluitingen: { what: 'info.aansluitingen.what', read: 'info.aansluitingen.read', source: 'info.aansluitingen.source' },
  netbelasting: { what: 'info.netbelasting.what', read: 'info.netbelasting.read', source: 'info.netbelasting.source' },
  batteries: { what: 'info.batteries.what', read: 'info.batteries.read', source: 'info.batteries.source' },
  co2: { what: 'info.co2.what', read: 'info.co2.read', source: 'info.co2.source' },
  energyCosts: { what: 'info.energyCosts.what', read: 'info.energyCosts.read', source: 'info.energyCosts.source' },
  capexOpex: { what: 'info.capexOpex.what', read: 'info.capexOpex.read', source: 'info.capexOpex.source' },
  connectionCosts: { what: 'info.connectionCosts.what', read: 'info.connectionCosts.read', source: 'info.connectionCosts.source' },
  totalCosts: { what: 'info.totalCosts.what', read: 'info.totalCosts.read', source: 'info.totalCosts.source' },
  gto: { what: 'info.gto.what', read: 'info.gto.read', source: 'info.gto.source' },
  gelijktijdigheid: { what: 'info.gelijktijdigheid.what', read: 'info.gelijktijdigheid.read', source: 'info.gelijktijdigheid.source' },
  sankey: { what: 'info.sankey.what', read: 'info.sankey.read', source: 'info.sankey.source' },
}

/**
 * THE LEFT COLUMN'S ⓘ — the scenarios and the sliders (Auke, 27 juli: "voeg overal waar er een i is de tekst
 * toe"). Same idea as CHART_INFO above: a register, one row of the string table per control, no text here.
 *
 * WHY IT IS KEYED ON THE NAME. The engine already serves a help text for most sliders (GET /catalog →
 * `infoTexts`, the slider carries the key in `infoKey`), and `InfoPopover` receives that text already
 * resolved — it never sees the slider id. What it does receive is the control's own name, which the catalog
 * serves in Dutch and never translates, so that name is the stable handle. Counted on the catalog of
 * 27 juli 2026: 38 slider rows, 29 of them served by the engine, 9 not; and 0 of the 5 (businesspark) /
 * 4 (woonwijk) scenario rows served — the six `scenario1..6` slots the remake added are empty in the source
 * class and were never carried over (backend InfoTexts.java, "Not carried over"). Those 9 + 6 are the rows
 * below. THE ENGINE STILL WINS: InfoPopover only falls back to this register when the text it was handed is
 * the table's own last-resort sentence (`controls.info.scenario` / `controls.info.slider`).
 *
 * NOT LISTED, on purpose: the scenario "Custom" — its ⓘ is written in the same round by the unit that moves
 * the "Een handmatige schuif zet het scenario op Custom" sentence into it.
 */
export const CONTROL_INFO: Readonly<Record<string, LabelKey>> = {
  // --- Scenarios (businesspark: the first four; woonwijk: Huidige situatie + the two 2030 rows) -----------
  'Huidige situatie': 'controls.info.scenario.huidige',
  Toekomstplannen: 'controls.info.scenario.toekomstplannen',
  Buurtbatterij: 'controls.info.scenario.buurtbatterij',
  Waterstof: 'controls.info.scenario.waterstof',
  '2030: Netcongestie': 'controls.info.scenario.netcongestie2030',
  '2030: Oplossing': 'controls.info.scenario.oplossing2030',

  // --- The 9 sliders the engine's info-icon wiring (InfoTexts.BY_SLIDER) has no entry for -----------------
  'Woningen op warmtenet (HT)': 'controls.info.slider.householdHtDistrictHeating',
  'Woningen op warmtenet (LT)': 'controls.info.slider.householdLtDistrictHeating',
  'Bedrijven met gasketel': 'controls.info.slider.companyGasBurner',
  'Bedrijven met hybride warmtepomp': 'controls.info.slider.companyHybridHeatpump',
  'Bedrijven met warmtepomp (elektrisch)': 'controls.info.slider.companyHeatPump',
  'Bedrijven op warmtenet (HT)': 'controls.info.slider.companyDistrictHeating',
  'Bedrijven met e-boiler': 'controls.info.slider.companyEboiler',
  'Bedrijven met overige warmte (Custom)': 'controls.info.slider.companyCustomHeating',
  'Slim laden bedrijfs-EVs': 'controls.info.slider.companySpreadCharging',
}
