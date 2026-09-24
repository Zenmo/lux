// G4-⑤ — the ENERGY-HUB CONFIGURATOR: tabEHub's 2-state panel (gr_hubSliders ↔ gr_nfatoSettings) plus the
// three OL_UIMode values it owns (EHUBSELECTION / EHUB / CAPACITY_SHARING_SELECTION).
//
// Sources, read line-by-line:
//   `REMAKE_SPEC - tabMobility + tabEHub.md` §tabEHub          — the 14 controls, their labels, their gates
//   `REMAKE_SPEC - UI_EnergyHub + UI_company + …` §3           — the dashboard the hub lands on
//   `REMAKE_DELTA - interface.md` §3d/§6                        — what changed vs the old baseline
//   `energy.lux.catalog.CapacitySharingEffects` (G3-U3b)        — the ported wizard the engine runs
//
// THE SHAPE: exactly like `lib/overlays.ts` and `lib/filters.ts` — one registry row per control the remake has,
// each row carrying `served` (does the stack behind it exist?) and a `noteKey` that says WHY when it does not.
// Nothing branches on a control literal; the panel renders the registry. Every visible word is a labels-data.mjs key.

import type { LabelKey } from "./i18n/labels"

/** Which of the two states of the configurator a control belongs to (`f_setTab(HUB)` / `f_setTab(NFATO)`). */
export type EHubTab = "HUB" | "NFATO"

export interface EHubControlDef {
    /** The AnyLogic id, verbatim — including the source's `Sharging` and `recieving` typos. */
    readonly id: string
    readonly tab: EHubTab
    /** button | checkbox | radio | slider — what the remake draws. */
    readonly kind: "button" | "checkbox" | "radio" | "slider"
    readonly labelKey: LabelKey
    readonly subLabelKey?: LabelKey
    /** Does the stack behind this control exist end-to-end? `false` => rendered disabled with its reason. */
    readonly served: boolean
    /** Why it is disabled — shown on screen, never only in a comment. */
    readonly noteKey?: LabelKey
}

/**
 * The remake's 14 hub-configurator controls: 4 in `gr_hubSliders` + 10 in `gr_nfatoSettings`.
 * (The XML counts 12 `<Control>` elements = 8 native live + 4 parked with ExcludeFromBuild; the 14 here are the
 * 14 things a user can operate, which is what a coverage statement should count.)
 */
export const EHUB_CONTROLS: readonly EHubControlDef[] = [
    // ── gr_hubSliders — the landing panel ────────────────────────────────────────────────────────────────────
    {
        id: "button_startEHub",
        tab: "HUB",
        kind: "button",
        served: true,
        labelKey: "ehub.start.title",
        subLabelKey: "ehub.start.subtitle",
    },
    {
        id: "gr_scenarioLoadingButton",
        tab: "HUB",
        kind: "button",
        served: false,
        labelKey: "ehub.loadScenario.title",
        subLabelKey: "ehub.loadScenario.subtitle",
        noteKey: "ehub.loadScenario.note",
    },
    {
        id: "gr_energieHubButton",
        tab: "HUB",
        kind: "button",
        served: true,
        labelKey: "ehub.addNfato",
    },
    {
        id: "gr_removeCapacitySharingContracts",
        tab: "HUB",
        kind: "button",
        served: true,
        labelKey: "ehub.removeAll",
    },
    // ── gr_nfatoSettings — the capacity-sharing modal ────────────────────────────────────────────────────────
    {
        id: "cb_capacitySharingWeekendDistinction",
        tab: "NFATO",
        kind: "checkbox",
        served: true,
        labelKey: "ehub.nfato.weekendDistinction",
    },
    {
        id: "rb_capacitySharingDeliveryOrFeedin",
        tab: "NFATO",
        kind: "radio",
        served: true,
        labelKey: "ehub.nfato.direction",
    },
    {
        id: "sl_capacitySharingWeekStartTime",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.startTime",
    },
    {
        id: "sl_capacitySharingWeekEndTime",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.endTime",
    },
    {
        id: "sl_capacitySharingWeekCapacity",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.capacity",
    },
    {
        id: "sl_capacitySharingWeekendStartTime",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.startTime",
    },
    {
        id: "sl_capacitySharingWeekendEndTime",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.endTime",
    },
    {
        id: "sl_capacitySharingWeekendCapacity",
        tab: "NFATO",
        kind: "slider",
        served: true,
        labelKey: "ehub.nfato.capacity",
    },
    {
        id: "button_confirmCapacitySharingContract",
        tab: "NFATO",
        kind: "button",
        served: true,
        labelKey: "ehub.nfato.confirm",
    },
    {
        id: "button_cancelCapacitySharging",
        tab: "NFATO",
        kind: "button",
        served: true,
        labelKey: "ehub.nfato.cancel",
    },
] as const

/** The coverage counter the PR body asks for: how many of the remake's 14 are live. */
export function ehubCoverage(): {
    total: number
    live: number
    blocked: number
} {
    const live = EHUB_CONTROLS.filter((control) => control.served).length
    return {
        total: EHUB_CONTROLS.length,
        live,
        blocked: EHUB_CONTROLS.length - live,
    }
}

/**
 * The `/capacity-sharing` control metadata (one row per live `gr_nfatoSettings` control), as the engine
 * serves it. Sliders and the radio carry `defaultNumeric` (the source's DefaultValueCodes); the checkbox
 * carries `defaultBoolean` — one key with two types was the weak typing this endpoint migrated away from.
 */
export interface CapacitySharingControl {
    readonly id: string
    readonly kind: "slider" | "checkbox" | "radio"
    readonly column: "week" | "weekend" | "none"
    readonly sourceLabel: string
    readonly min?: number
    readonly max?: number
    readonly step?: number
    readonly defaultNumeric?: number
    readonly defaultBoolean?: boolean
    readonly unit?: string
    readonly options?: readonly string[]
}

/** What one connection's capacity looks like before and after sharing (`CapacitySharingCatalog.capacityPicture`). */
export interface CapacityPicture {
    readonly id: string
    readonly ownerID: string | null
    readonly defaultContractedDelivery_kW: number
    readonly defaultContractedFeedin_kW: number
    readonly contractedDelivery_kW: number
    readonly contractedFeedin_kW: number
    readonly currentSharedDelivery_kW: number
    readonly currentSharedFeedin_kW: number
    readonly hasContract: boolean
    readonly sharedDeliveryWeek_kW: readonly number[]
    readonly sharedDeliveryWeekend_kW: readonly number[]
    readonly sharedFeedinWeek_kW: readonly number[]
    readonly sharedFeedinWeekend_kW: readonly number[]
}

export interface CapacitySharingContract {
    readonly receivingId: string
    readonly sendingId: string
    readonly deliveryOrFeedin: number
    readonly mode: string
    readonly weekendDistinction: boolean
    readonly weekCapacities_kW: readonly number[]
    readonly weekendCapacities_kW: readonly number[]
}

/**
 * `tabEHub`'s whole state, in the source's own vocabulary.
 *
 *  - `phase` — where the hub configuration stands. IDLE = no hub; SELECTING = `OL_UIMode.EHUBSELECTION` (pick the
 *    member buildings); ACTIVE = `OL_UIMode.EHUB` (the dashboard, `f_finalizeEnergyHubConfiguration` ran).
 *  - `tab` — the 2-state configurator: `f_setTab(HUB)` shows `gr_hubSliders`, `f_setTab(NFATO)` shows the modal.
 *  - `v_recievingGC` / `v_sendingGC` — the source's field names, typo included.
 *  - `values` — the six slider values + the checkbox + the radio, keyed by the AnyLogic control id, so the modal
 *    renders from the engine's control list rather than from eight named variables.
 */
export interface EHubState {
    phase: "IDLE" | "SELECTING" | "ACTIVE"
    tab: EHubTab
    open: boolean
    members: string[]
    /**
     * `members` PLUS the hub's own collective solar/wind/battery connections, as the engine reports them
     * (`GET /energy-hub`.coopIds). This — not `members` — is what the results column aggregates over, because
     * the source adds the same connections to the coop (`f_addSliderEAGridConnections`): a solar farm the hub's
     * own slider just built has to produce inside the picture the hub is showing. The MAP still reads
     * `members`: the collective connections are synthetic and carry no location.
     */
    coopIds: string[]
    recievingGC: string | null
    sendingGC: string | null
    values: Record<string, number | boolean>
    controls: CapacitySharingControl[]
    contracts: CapacitySharingContract[]
    flows: { receiving: CapacityPicture; sending: CapacityPicture }[]
    hasContracts: boolean
    /** A refusal to show: {key, detail}. `detail` carries the engine's own sentence when there is one. */
    error: { key: LabelKey; detail?: string } | null
    busy: boolean
}

export const ehubState = $state<EHubState>({
    phase: "IDLE",
    tab: "HUB",
    open: false,
    members: [],
    coopIds: [],
    recievingGC: null,
    sendingGC: null,
    values: {},
    controls: [],
    contracts: [],
    flows: [],
    hasContracts: false,
    error: null,
    busy: false,
})

/** Seed `values` from the engine's control metadata — the defaults are the source's DefaultValueCodes. */
export function applyControls(controls: CapacitySharingControl[]): void {
    ehubState.controls = controls
    const values: Record<string, number | boolean> = {}
    for (const control of controls) {
        values[control.id] =
            control.defaultBoolean ?? control.defaultNumeric ?? 0
    }
    ehubState.values = values
}

export function controlById(id: string): CapacitySharingControl | undefined {
    return ehubState.controls.find((control) => control.id === id)
}

function numValue(id: string, fallback: number): number {
    const value = ehubState.values[id]
    return typeof value === "number" ? value : fallback
}

export const WEEKEND_DISTINCTION = "cb_capacitySharingWeekendDistinction"
export const DIRECTION = "rb_capacitySharingDeliveryOrFeedin"

/** The POST body of `button_confirmCapacitySharingContract`, assembled from the control values. */
export function contractRequest(): Record<string, unknown> {
    return {
        action: "create",
        receivingId: ehubState.recievingGC,
        sendingId: ehubState.sendingGC,
        deliveryOrFeedin: numValue(DIRECTION, 2),
        weekendDistinction: ehubState.values[WEEKEND_DISTINCTION] === true,
        weekStart_h: numValue("sl_capacitySharingWeekStartTime", 8),
        weekEnd_h: numValue("sl_capacitySharingWeekEndTime", 20),
        weekCapacity_kW: numValue("sl_capacitySharingWeekCapacity", 100),
        weekendStart_h: numValue("sl_capacitySharingWeekendStartTime", 8),
        weekendEnd_h: numValue("sl_capacitySharingWeekendEndTime", 20),
        weekendCapacity_kW: numValue("sl_capacitySharingWeekendCapacity", 100),
    }
}

/**
 * The VALIDATION MINEFIELD, as the source leaves it — reproduced in behaviour, made visible in presentation.
 *
 * Three guards fire before anything is sent:
 *  1. **null / identical GC.** `f_checkCapacitySharingContract` (r.76-78) HARD-THROWS an IllegalStateException
 *     here, so in the original clicking Voltooi before picking two buildings crashes the run. Blocked before the
 *     request instead; the engine still enforces it (400 with the same sentence) if anything gets past this.
 *  2. **week start == end.** The source's Voltooi guard only calls `traceln(...)` and returns — the click does
 *     nothing at all and no console is open to say why.
 *  3. **weekend start == end.** The same guard, and it reads the weekend sliders EVEN WHEN THE WEEKEND COLUMN IS
 *     HIDDEN. That is the deadlock trap the spec names: equalize the weekend times, untick the checkbox, and the
 *     button is dead with the reason off-screen.
 *
 * DELIBERATE DEVIATION, stated: guards 2 and 3 keep the source's OUTCOME (no contract is created) but say so on
 * screen. Same deviation the map overlays and the GC filter already make — a gap that is visible is auditable.
 */
export function validateContract(): { key: LabelKey; detail?: string } | null {
    const receivingId = ehubState.recievingGC
    const sendingId = ehubState.sendingGC
    if (!receivingId || !sendingId) {
        return { key: "ehub.error.needTwo" }
    }
    if (receivingId === sendingId) {
        return { key: "ehub.error.sameGc" }
    }
    if (
        numValue("sl_capacitySharingWeekStartTime", 8)
        === numValue("sl_capacitySharingWeekEndTime", 20)
    ) {
        return { key: "ehub.error.weekWindow" }
    }
    if (
        numValue("sl_capacitySharingWeekendStartTime", 8)
        === numValue("sl_capacitySharingWeekendEndTime", 20)
    ) {
        return {
            key:
                ehubState.values[WEEKEND_DISTINCTION] === true
                    ? "ehub.error.weekendWindow"
                    : "ehub.error.weekendHidden",
        }
    }
    return null
}

/** `f_resetCapacitySharingSettings` — clears both GCs, closes the modal; the caller returns the mode to DEFAULT. */
export function resetCapacitySharingSettings(): void {
    ehubState.recievingGC = null
    ehubState.sendingGC = null
    ehubState.tab = "HUB"
    ehubState.error = null
    for (const control of ehubState.controls) {
        ehubState.values[control.id] =
            control.defaultBoolean ?? control.defaultNumeric ?? 0
    }
}

/**
 * `f_checkGISRegion` — the CAPACITY_SHARING_SELECTION click case: first click picks the receiving connection,
 * second the sending one, and the second pick hands the mode back to DEFAULT (the source sets
 * `v_currentUIMode = OL_UIMode.DEFAULT` right there).
 *
 * OWNER-APPROVED DEVIATION (2026-07-17, recorded in `CapacitySharingEffects`): the source hit-tests
 * `pop_GIS_Buildings.gisRegion.contains(x, y)` inside AnyLogic. That is presentation, not physics, so it was not
 * ported; the frontend owns the shapes and supplies `p_gridConnectionID` directly. A pand with several
 * connections resolves to its first — the dropdown next to the map picks any of them precisely.
 *
 * @returns 'receiving' | 'sending' | 'ignored' — 'sending' means the caller must go back to DEFAULT.
 */
export function pickCapacitySharingGc(
    id: string | null,
): "receiving" | "sending" | "ignored" {
    if (!id) {
        return "ignored"
    }
    if (!ehubState.recievingGC) {
        ehubState.recievingGC = id
        ehubState.error = null
        return "receiving"
    }
    if (id === ehubState.recievingGC) {
        ehubState.error = { key: "ehub.error.sameGc" }
        return "ignored"
    }
    ehubState.sendingGC = id
    ehubState.error = null
    return "sending"
}
