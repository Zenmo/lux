// The remake's CENTRAL UI contract, as a minimal store: `OL_UIMode` (7 values) + the single map-click router.
//
// Source: REMAKE_SPEC - Zero_Interface shell.md §7 ("UIMode state machine — THE central contract"). In the
// AnyLogic remake `v_currentUIMode` (initial `DEFAULT`) replaced the deleted booleans `b_inEnergyHubMode` /
// `b_inEnergyHubSelectionMode` / `b_inCapacitySharingSelectionMode`, and EVERY map click runs through one
// `switch (v_currentUIMode)` in `f_clickOnMap(clickx, clicky)` — 6 case labels over 7 enum values (EHUB has no
// case: in EHUB the map is re-parented into the EHub dashboard and clicks here are inert).
//
// ALL SEVEN ARE BUILT since issue #156. They arrived one at a time and every single one cost the same two
// things: one `registerMapClickHandler(…)` call and one `implemented` flag — because the routing is a HANDLER
// LOOKUP, not a switch. Nothing in the map or the app branches on a mode literal (issue #5's constraint:
// registry-driven, never hardcoded against a future mode). The order was DEFAULT (G4-②), FILTER (G4-③), the
// hub configurator's three (G4-⑤) and finally ADD_CUSTOMGC / REMOVE_CUSTOMGC, the tabElectricity slice that
// lets a user draw an energy asset onto the map. EHUB needed no handler at all: `handlesMapClick: false`
// already routed it to 'inert', which is the source's own "no case label" behaviour, so implementing EHUB
// meant flipping the flag and nothing else.
//
// Deliberate deviation from the original, for the record: the Java version throws nothing when a mode has no
// case — it silently falls through. Here an unhandled mode is *visible*: `dispatchMapClick` returns
// 'unhandled', so a half-wired mode shows up in the console instead of looking like a dead map.

/** `OL_UIMode` — the enum, in the remake's literal order (REMAKE_DELTA - interface.md §1). */
export const UI_MODES = [
    "DEFAULT",
    "FILTER",
    "EHUB",
    "EHUBSELECTION",
    "CAPACITY_SHARING_SELECTION",
    "ADD_CUSTOMGC",
    "REMOVE_CUSTOMGC",
] as const

export type UiMode = (typeof UI_MODES)[number]

export interface UiModeDef {
    readonly id: UiMode
    /** Does a map click do anything in this mode? EHUB is deliberately inert (spec §7.1). */
    readonly handlesMapClick: boolean
    /** Is the behaviour built in this frontend yet? */
    readonly implemented: boolean
    /** Which slice of the remake owns the behaviour — the session that will implement it. */
    readonly owner: string
    /** One line: what the mode does, from the spec. */
    readonly note: string
}

/**
 * The mode registry — spec §7.1, one row per enum value. `handlesMapClick` mirrors the 6 case labels of
 * `f_clickOnMap`; EHUB is the single value without one.
 */
export const UI_MODE_REGISTRY: readonly UiModeDef[] = [
    {
        id: "DEFAULT",
        handlesMapClick: true,
        implemented: true,
        owner: "Zero_Interface",
        note: "Klik selecteert een gridnode of een gebouw (en binnen een pand met meerdere aansluitingen: de adres-keuze).",
    },
    {
        id: "FILTER",
        handlesMapClick: true,
        implemented: true,
        owner: "G4-3 (GC filter/groups)",
        note: "Handmatige selectie / lus- of buurtkeuze op de kaart; deelt de switch-case met EHUBSELECTION.",
    },
    {
        id: "EHUB",
        handlesMapClick: false,
        implemented: true,
        owner: "G4-5 (hub configurator)",
        note: "Geen kaart-case: de kaart hangt in het EHub-dashboard, UI_EnergyHub bezit de interacties.",
    },
    {
        id: "EHUBSELECTION",
        handlesMapClick: true,
        implemented: true,
        owner: "G4-5 (hub configurator)",
        note: "Panden aanwijzen voor een energiehub; zelfde klikroutering als FILTER.",
    },
    {
        id: "CAPACITY_SHARING_SELECTION",
        handlesMapClick: true,
        implemented: true,
        owner: "G4-5 (hub configurator)",
        note: "Klik gaat naar tabEHub.f_checkGISRegion; tabEHub zet de modus zelf terug op DEFAULT.",
    },
    {
        id: "ADD_CUSTOMGC",
        handlesMapClick: true,
        implemented: true,
        owner: "issue #156 (custom energy assets)",
        note: "Twee fasen: polygoonpunten verzamelen, daarna een trafo aanwijzen.",
    },
    {
        id: "REMOVE_CUSTOMGC",
        handlesMapClick: true,
        implemented: true,
        owner: "issue #156 (custom energy assets)",
        note: "Klik verwijdert een custom-aansluiting; klikken op iets anders beëindigt de modus.",
    },
] as const

const byId: ReadonlyMap<UiMode, UiModeDef> = new Map(
    UI_MODE_REGISTRY.map((def) => [def.id, def]),
)

export function uiModeDef(mode: UiMode): UiModeDef {
    const def = byId.get(mode)
    if (!def) {
        throw new Error(`unknown OL_UIMode value: ${mode}`)
    }
    return def
}

/** `v_currentUIMode` — initial value `OL_UIMode.DEFAULT`, exactly as Variables.xml declares it. */
export const uiModeState = $state<{ current: UiMode }>({ current: "DEFAULT" })

export function currentUiMode(): UiMode {
    return uiModeState.current
}

/**
 * Switch modes. Refuses to enter a mode nobody has implemented yet — better a visible refusal in the console
 * than a screen that silently stops responding to clicks.
 */
export function setUiMode(mode: UiMode): boolean {
    const def = uiModeDef(mode)
    if (!def.implemented) {
        console.warn(
            `OL_UIMode.${mode} is not implemented in this frontend yet (owner: ${def.owner}) — staying in ${uiModeState.current}`,
        )
        return false
    }
    uiModeState.current = mode
    return true
}

/** What a map click carries. Kept mode-agnostic so future handlers do not need a new payload type. */
export interface MapClickPayload {
    /** map coordinates of the click (the `clickx, clicky` of `f_clickOnMap`) */
    readonly lngLat: { lng: number; lat: number }
    /** the clicked building, when the click hit a BAG footprint */
    readonly building?: { pandid: string; connIds: readonly string[] } | null
    /** the clicked grid node, when the click hit a transformer */
    readonly nodeId?: string | null
    /** the clicked grid connection, when the click hit a stand-alone connection dot */
    readonly gcId?: string | null
}

export type MapClickHandler = (payload: MapClickPayload) => void

const handlers = new Map<UiMode, MapClickHandler>()

/** Register the click behaviour of one mode. One handler per mode; re-registering replaces it. */
export function registerMapClickHandler(
    mode: UiMode,
    handler: MapClickHandler,
): () => void {
    handlers.set(mode, handler)
    return () => {
        if (handlers.get(mode) === handler) {
            handlers.delete(mode)
        }
    }
}

export type DispatchResult = "handled" | "inert" | "unhandled"

/**
 * `f_clickOnMap` — the single entry point. Looks the current mode up in the registry instead of switching on
 * it: 'inert' = the mode has no case by design (EHUB), 'unhandled' = the mode should react but nothing is
 * registered yet.
 */
export function dispatchMapClick(payload: MapClickPayload): DispatchResult {
    const mode = uiModeState.current
    const def = uiModeDef(mode)
    if (!def.handlesMapClick) {
        return "inert"
    }
    const handler = handlers.get(mode)
    if (!handler) {
        console.warn(
            `no map-click handler registered for OL_UIMode.${mode} (owner: ${def.owner})`,
        )
        return "unhandled"
    }
    handler(payload)
    return "handled"
}

/** How many of the 7 modes this frontend actually implements — the honest counter for the session report. */
export function implementedModeCount(): { total: number; implemented: number } {
    return {
        total: UI_MODE_REGISTRY.length,
        implemented: UI_MODE_REGISTRY.filter((def) => def.implemented).length,
    }
}
