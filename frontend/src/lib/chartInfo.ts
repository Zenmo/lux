// Register for the ⓘ info popovers: which chart owns which three string-table rows —
//   what   — one sentence: WHAT the chart shows.
//   read   — HOW you read it (axes, signs, definitions).
//   source — where the data comes from and what is faithful vs reconstructed.
// The actual texts live in `lib/i18n/labels-data.mjs` under `info.<chart>.what|read|source`, resolved via
// `t()` in InfoPopover.svelte. They describe mechanically what the code does, without physics interpretation.

import type { LabelKey } from "./i18n/labels.js"

/**
 * What `InfoPopover` accepts: a string-table ROW NAME, or text the caller already resolved.
 *
 * Both really happen and the component says so (`say()`): the chart registry hands it row names, while
 * ControlPanel and the Bedrijfsportaal hand it the engine's own served help text — or a sentence with a
 * name interpolated into it, which no row name can be. Typing the prop as `ChartInfo` said only the first
 * was allowed, which was true of neither the code nor the comment above `say()`.
 */
export interface InfoText {
    readonly what: string
    readonly read: string
    readonly source: string
}

/** The registry's own rows: every one of them IS a row name, and that stays checked. */
export interface ChartInfo extends InfoText {
    readonly what: LabelKey
    readonly read: LabelKey
    readonly source: LabelKey
}

export const CHART_INFO: Readonly<Record<string, ChartInfo>> = {
    kpiSummary: {
        what: "info.kpiSummary.what",
        read: "info.kpiSummary.read",
        source: "info.kpiSummary.source",
    },
    balans: {
        what: "info.balans.what",
        read: "info.balans.read",
        source: "info.balans.source",
    },
    profielen: {
        what: "info.profielen.what",
        read: "info.profielen.read",
        source: "info.profielen.source",
    },
    apparaten: {
        what: "info.apparaten.what",
        read: "info.apparaten.read",
        source: "info.apparaten.source",
    },
    aansluitingen: {
        what: "info.aansluitingen.what",
        read: "info.aansluitingen.read",
        source: "info.aansluitingen.source",
    },
    netbelasting: {
        what: "info.netbelasting.what",
        read: "info.netbelasting.read",
        source: "info.netbelasting.source",
    },
    batteries: {
        what: "info.batteries.what",
        read: "info.batteries.read",
        source: "info.batteries.source",
    },
    co2: {
        what: "info.co2.what",
        read: "info.co2.read",
        source: "info.co2.source",
    },
    energyCosts: {
        what: "info.energyCosts.what",
        read: "info.energyCosts.read",
        source: "info.energyCosts.source",
    },
    capexOpex: {
        what: "info.capexOpex.what",
        read: "info.capexOpex.read",
        source: "info.capexOpex.source",
    },
    connectionCosts: {
        what: "info.connectionCosts.what",
        read: "info.connectionCosts.read",
        source: "info.connectionCosts.source",
    },
    totalCosts: {
        what: "info.totalCosts.what",
        read: "info.totalCosts.read",
        source: "info.totalCosts.source",
    },
    gto: {
        what: "info.gto.what",
        read: "info.gto.read",
        source: "info.gto.source",
    },
    gelijktijdigheid: {
        what: "info.gelijktijdigheid.what",
        read: "info.gelijktijdigheid.read",
        source: "info.gelijktijdigheid.source",
    },
    sankey: {
        what: "info.sankey.what",
        read: "info.sankey.read",
        source: "info.sankey.source",
    },
}

/**
 * Fallback ⓘ text for scenarios and sliders the engine itself doesn't supply help text for.
 *
 * Keyed on the control's display name rather than an id: the engine serves most sliders' help text
 * directly (GET /catalog → `infoTexts`), and InfoPopover receives that text already resolved, never
 * the slider's id — only its name, which the catalog always serves in Dutch. The engine's text still
 * wins; InfoPopover only falls back to this register when the engine's placeholder is empty.
 *
 * The "Custom" scenario is intentionally not listed here — its ⓘ text lives in the string table directly.
 */
export const CONTROL_INFO: Readonly<Record<string, LabelKey>> = {
    // --- Scenarios (businesspark: the first four; woonwijk: Huidige situatie + the two 2030 rows) -----------
    "Huidige situatie": "controls.info.scenario.huidige",
    Toekomstplannen: "controls.info.scenario.toekomstplannen",
    Buurtbatterij: "controls.info.scenario.buurtbatterij",
    Waterstof: "controls.info.scenario.waterstof",
    "2030: Netcongestie": "controls.info.scenario.netcongestie2030",
    "2030: Oplossing": "controls.info.scenario.oplossing2030",

    // --- The 9 sliders the engine's info-icon wiring (InfoTexts.BY_SLIDER) has no entry for -----------------
    "Woningen op warmtenet (HT)":
        "controls.info.slider.householdHtDistrictHeating",
    "Woningen op warmtenet (LT)":
        "controls.info.slider.householdLtDistrictHeating",
    "Bedrijven met gasketel": "controls.info.slider.companyGasBurner",
    "Bedrijven met hybride warmtepomp":
        "controls.info.slider.companyHybridHeatpump",
    "Bedrijven met warmtepomp (elektrisch)":
        "controls.info.slider.companyHeatPump",
    "Bedrijven op warmtenet (HT)":
        "controls.info.slider.companyDistrictHeating",
    "Bedrijven met e-boiler": "controls.info.slider.companyEboiler",
    "Bedrijven met overige warmte (Custom)":
        "controls.info.slider.companyCustomHeating",
    "Slim laden bedrijfs-EVs": "controls.info.slider.companySpreadCharging",
}
