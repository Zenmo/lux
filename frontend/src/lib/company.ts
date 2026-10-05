// G4-④ — the per-company screen's data layer (the remake's UI_company, "select a connection").
//
// The screen is REGISTRY-DRIVEN, and the registry lives on the SERVER: `GET /company?dataset=..&id=..` returns
// all 43 controls of the AnyLogic screen, each with `served: true` + a live value, or `served: false` + the
// reason it cannot be served yet. The shared `CompanyResponse` DTO carries that document; this file adds the
// two derived facts the panel needs (which GC types the screen applies to, and the control list). No control
// is named in markup — flipping a row's `served` flag on the server is the whole change when a gap closes
// (issue #5's constraint).

import type { CompanyControl, CompanyResponse } from "lux-shared"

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
export function allControls(
    doc: CompanyResponse | null,
): readonly CompanyControl[] {
    if (!doc) {
        return []
    }
    return doc.groupsArray.flatMap((group) => group.controlsArray)
}

/** The ids the panel may actually send — a blocked control has no door on the server either. */
export function liveControlIds(doc: CompanyResponse | null): readonly string[] {
    return allControls(doc)
        .filter((control) => control.served)
        .map((control) => control.id)
}
