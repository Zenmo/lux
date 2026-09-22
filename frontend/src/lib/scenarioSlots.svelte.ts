// R5 — SAVE AND LOAD A SLIDER SCENARIO, in this browser, on THIS device (26 Jul).
// (A-16 sweep, 27 Jul: the seven refusal sentences read from the string table.)
//
// WHAT THE ORIGINAL DOES, and what this is instead
// ------------------------------------------------
// The AnyLogic app has `gr_saveAndLoadScenarios` on the e-hub dashboard: a two-tab panel with an edit box
// (`eb_scenarioName` → `f_saveScenario`) and a combo box (`combobox_selectScenario` → `f_loadScenario`), plus
// the pre-hub button `gr_scenarioLoadingButton` ("Scenario laden"). Behind them sit AnyLogic USER FILES: the
// save writes a model snapshot server-side, and `f_loadScenario(int)` restores a whole saved MODEL on a
// background thread behind a loading screen. That layer is not ported and this is not a port of it.
//
// This module is a deliberately smaller, honest thing: it writes the CURRENT SLIDER VALUES (and, as
// provenance only, the name of the scenario that was selected at save time) into this browser's localStorage
// under a name the user types. Nothing leaves the machine, nothing reaches the engine, and no model state
// (hub members, capacity-sharing contracts, map, simulation clock) is in a slot. Every screen that offers it
// says so in words — see EHubCard.svelte.
//
// WHY THE SOURCE IS REGISTERED INSTEAD OF PASSED
// ----------------------------------------------
// The live values live in App.svelte (`sliderValues`) and are handed to ControlPanel with `bind:sliderValues`.
// ControlPanel is therefore the one component that can both READ them and WRITE them back through the app's
// own path (assign + `oninput(id, value)`, which App debounces into one POST /values → one recompute). So
// ControlPanel registers itself here as the source, and the e-hub card — which has no slider props at all —
// talks to this module only. No component reaches into another component's state.
//
// The catalog knowledge (which ids exist, what min/max they have today) stays in ControlPanel too: this
// module never decides whether a saved value is still valid, it only stores and returns what it was given.

/** One saved slot, exactly as it sits in localStorage. */
import { t, tf } from "./i18n/labels"

export type ScenarioSlot = {
    /** The name the user typed. Also the identity of the slot: saving the same name overwrites it. */
    name: string
    /** ISO 8601, from the browser clock at save time. */
    savedAt: string
    /** The scenario that was selected when this was saved. PROVENANCE ONLY — loading never replays it. */
    scenario: string | null
    /** slider id → value. Numbers throughout (a checkbox is 0/1, an ENUM is its option index). */
    values: Record<string, number>
}

/** What actually happened when a slot was pushed back into the controls. Counted, never guessed. */
export type ApplyReport = {
    /** Ids that were set and posted. */
    applied: number
    /** Ids in the slot that this catalog does not serve any more. */
    missing: string[]
    /** Ids whose saved value falls outside today's min/max, so they were left alone. */
    outOfRange: string[]
}

/** The live-values end of the wire. ControlPanel supplies this; nobody else may. */
export type ScenarioSource = {
    read: () => { scenario: string | null; values: Record<string, number> }
    write: (values: Record<string, number>) => ApplyReport
}

type Store = { version: 1; slots: ScenarioSlot[] }

const KEY = "lux-scenario-slots.v1" // same convention as theme.svelte.js ('lux-theme')
const NAME_MAX = 40
const SLOT_MAX = 24 // localStorage is ~5 MB and a slot is a few hundred bytes; this cap is about a readable list

/**
 * What the screens read. `slots` is newest-first. `error` is the last storage-level refusal in Dutch, shown
 * verbatim next to the button that caused it — never swallowed, because a save that silently did not happen
 * is the one failure mode that would make this feature a lie.
 */
export const slotState = $state({
    slots: [] as ScenarioSlot[],
    /** false until ControlPanel has registered: saving is impossible without live values, and the UI says so. */
    connected: false,
    error: "",
})

let source: ScenarioSource | null = null

/** ControlPanel calls this on mount and passes null on teardown. */
export function registerScenarioSource(newSource: ScenarioSource | null): void {
    source = newSource
    slotState.connected = !!newSource
    if (newSource) {
        refreshSlots()
    }
}

function readStore(): Store {
    try {
        const raw = localStorage.getItem(KEY)
        if (!raw) {
            return { version: 1, slots: [] }
        }
        const parsed = JSON.parse(raw) as unknown
        if (!parsed || typeof parsed !== "object") {
            return { version: 1, slots: [] }
        }
        const slots = (parsed as { slots?: unknown }).slots
        if (!Array.isArray(slots)) {
            return { version: 1, slots: [] }
        }
        // Keep only rows that still have the shape we promise the UI; a hand-edited or half-written key
        // degrades to "that slot is gone", never to a crash or a made-up value.
        const clean = slots.filter((slot): slot is ScenarioSlot => {
            if (!slot || typeof slot !== "object") {
                return false
            }
            const candidate = slot as Record<string, unknown>
            if (typeof candidate.name !== "string" || !candidate.name) {
                return false
            }
            if (typeof candidate.savedAt !== "string") {
                return false
            }
            if (!candidate.values || typeof candidate.values !== "object") {
                return false
            }
            return Object.values(
                candidate.values as Record<string, unknown>,
            ).every(
                (value) => typeof value === "number" && Number.isFinite(value),
            )
        })
        return { version: 1, slots: clean }
    } catch {
        // Private mode, a disabled store, or unparseable JSON. Empty list + the sentence on screen.
        return { version: 1, slots: [] }
    }
}

function writeStore(store: Store): boolean {
    try {
        localStorage.setItem(KEY, JSON.stringify(store))
        return true
    } catch {
        slotState.error = t("slots.err.noStorage")
        return false
    }
}

function sortNewestFirst(slots: ScenarioSlot[]): ScenarioSlot[] {
    return [...slots].sort((slotA, slotB) =>
        slotB.savedAt.localeCompare(slotA.savedAt),
    )
}

/** Re-read localStorage into `slotState.slots`. Cheap; called after every write and on registration. */
export function refreshSlots(): void {
    slotState.slots = sortNewestFirst(readStore().slots)
}

/** Is there already a slot under this name? Drives the "Overschrijf" wording on the save button. */
export function slotExists(name: string): boolean {
    const key = name.trim()
    return slotState.slots.some((slot) => slot.name === key)
}

/**
 * Write the live values under `name`. Returns the saved slot, or null with `slotState.error` set.
 * Same name = overwrite, which is what the original's edit box does too (it keys on the typed name).
 */
export function saveSlot(name: string): ScenarioSlot | null {
    slotState.error = ""
    const clean = name.trim().slice(0, NAME_MAX)
    if (!clean) {
        slotState.error = t("slots.err.noName")
        return null
    }
    if (!source) {
        slotState.error = t("slots.err.notLoadedSave")
        return null
    }
    const live = source.read()
    const ids = Object.keys(live.values)
    if (ids.length === 0) {
        slotState.error = t("slots.err.noSliders")
        return null
    }
    const slot: ScenarioSlot = {
        name: clean,
        savedAt: new Date().toISOString(),
        scenario: live.scenario,
        values: { ...live.values },
    }
    const store = readStore()
    const kept = store.slots.filter((s) => s.name !== clean)
    if (kept.length >= SLOT_MAX) {
        slotState.error = tf("slots.err.full", { max: SLOT_MAX })
        return null
    }
    if (!writeStore({ version: 1, slots: [...kept, slot] })) {
        return null
    }
    refreshSlots()
    return slot
}

/**
 * Push a slot back into the controls. Returns what was actually set, or null when the slot is gone or the
 * sliders are not connected. The engine recompute rides on ControlPanel's `oninput` calls, debounced by App.
 */
export function loadSlot(name: string): ApplyReport | null {
    slotState.error = ""
    if (!source) {
        slotState.error = t("slots.err.notLoadedLoad")
        return null
    }
    const slot = slotState.slots.find((existing) => existing.name === name)
    if (!slot) {
        slotState.error = t("slots.err.gone")
        return null
    }
    return source.write(slot.values)
}

/** Remove one slot. Not in the original — added because on-device slots need housekeeping somewhere. */
export function deleteSlot(name: string): void {
    slotState.error = ""
    const store = readStore()
    if (
        !writeStore({
            version: 1,
            slots: store.slots.filter((slot) => slot.name !== name),
        })
    ) {
        return
    }
    refreshSlots()
}

/** "26-07-2026 23:14" in the user's own locale; the stored value stays ISO. */
export function slotWhen(slot: ScenarioSlot): string {
    const date = new Date(slot.savedAt)
    if (Number.isNaN(date.getTime())) {
        return slot.savedAt
    }
    return date.toLocaleString("nl-NL", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
    })
}

/** How many sliders a slot carries — a measured count off the stored object, not a stored number. */
export function slotSize(slot: ScenarioSlot): number {
    return Object.keys(slot.values).length
}

export const SCENARIO_SLOT_NAME_MAX = NAME_MAX
