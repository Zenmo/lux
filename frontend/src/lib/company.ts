// G4-④ — the per-company screen's data layer (the remake's UI_company, "select a connection").
//
// The screen is REGISTRY-DRIVEN, and the registry lives on the SERVER: `GET /company?dataset=..&id=..` returns
// all 43 controls of the AnyLogic screen, each with `served: true` + a live value, or `served: false` + the
// reason it cannot be served yet. This file only types that document and adds the two derived facts the panel
// needs (which GC types the screen applies to, and the coverage sentence). No control is named in markup —
// flipping a row's `served` flag on the server is the whole change when a gap closes (issue #5's constraint).

/** Control kinds the server emits. `composite` = a hand-drawn control of the AnyLogic screen, not a native one. */
export type CompanyControlKind =
    | "slider"
    | "checkbox"
    | "radio"
    | "combo"
    | "button"
    | "editbox"
    | "composite"

export interface CompanyControl {
    /** The SOURCE control name (e.g. `sl_GCCapacityCompany`) — greppable in the AnyLogic XML. */
    readonly id: string
    readonly kind: CompanyControlKind
    readonly labelDutch: string
    readonly labelEnglish: string
    /** True = wired to the engine. False = rendered, disabled, with `reason` on screen. */
    readonly served: boolean
    /** Why this control cannot be used yet. Present exactly when `served` is false. */
    readonly reason?: string
    /** The source function / ActionCode this row stands for — shown in the audit view. */
    readonly source: string
    readonly unit?: string
    readonly min?: number
    readonly max?: number
    readonly step?: number
    readonly value?: number | null
    readonly options?: readonly string[]
    // ── G5-B3/B4/B5: a control can be live AND still refuse one of its options ─────────────────────────────────
    /** Option indices this control cannot apply, even though the control itself is wired. */
    readonly disabledOptions?: readonly number[]
    /** Why those options are refused — rendered next to them, never colour-only. */
    readonly optionReason?: string
    /** The ⓘ text of each option, in the order of `options`. */
    readonly optionInfoDutch?: readonly string[]
    readonly optionInfoEnglish?: readonly string[]
    /** The ⓘ text of this control. */
    readonly infoDutch?: string | null
    readonly infoEnglish?: string | null
    /** G5-B4: whether a vehicle slider's range came from the project's scenario record or from the live fleet. */
    readonly boundsSource?: string
    /** G5-B3: does this connection have a per-company scenario record at all? */
    readonly scenarioTracked?: boolean
    /** G5-B5: which vehicle class an "open the configurator" button belongs to. */
    readonly vehicleType?: string
    /** G5-B5: how many vehicles of that class the connection owns. */
    readonly vehicleCount?: number
    /** G5-B5: the stored week grid for that class, or null when none was configured. */
    readonly stored?: StoredTripConfig | null
}

/** G5-B5 — one saved trip configuration, as the server hands it back. */
export interface StoredTripConfig {
    readonly matrix: readonly (readonly boolean[])[]
    readonly weeklyTravelDistance_km: number
    readonly dailyDistinctionEnabled: boolean
    readonly activeDays: readonly string[]
}

export interface CompanyGroup {
    readonly id: string
    readonly label: string
    readonly controls: readonly CompanyControl[]
}

export interface OwnedConnection {
    readonly id: string
    readonly label: string
    readonly selected: boolean
}

export interface CompanyCoverage {
    readonly total: number
    readonly emitted: number
    readonly live: number
    readonly blocked: number
}

export interface CompanyDoc {
    readonly id: string
    readonly type: string
    readonly active: boolean
    readonly address: string | null
    readonly owner: string | null
    readonly physicalCapacity_kW: number
    readonly contractedDelivery_kW: number
    readonly contractedFeedin_kW: number
    readonly ownedConnections: readonly OwnedConnection[]
    readonly groups: readonly CompanyGroup[]
    readonly coverage: CompanyCoverage
}

/**
 * Which connections the company screen applies to. `GCUtility` is the engine's company connection — the class
 * name `/results` and `/scope` serve as `type` since G3-U6. Houses, chargers, batteries and the synthetic
 * slider GCs are other screens' subjects, so the company screen simply is not offered for them.
 */
export const COMPANY_GC_TYPE = "GCUtility"

export function isCompanyGc(type: string | null | undefined): boolean {
    return type === COMPANY_GC_TYPE
}

/** Every control of the document, flattened out of its groups (for counting and for the audit list). */
export function allControls(doc: CompanyDoc | null): readonly CompanyControl[] {
    if (!doc) {
        return []
    }
    return doc.groups.flatMap((group) => group.controls)
}

/** The ids the panel may actually send — a blocked control has no door on the server either. */
export function liveControlIds(doc: CompanyDoc | null): readonly string[] {
    return allControls(doc)
        .filter((control) => control.served)
        .map((control) => control.id)
}
