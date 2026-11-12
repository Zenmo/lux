// Work out which slider tabs the control panel shows, from the preset tabs the server serves and the
// `inputTabs` list a project gives.
import type { CatalogTab } from "lux-shared"
import type { ControlEntry, InputTab } from "./render-options"

/** One button in the tab row: the preset tab the server serves for it, what the project gave for it, or both. */
export interface VisibleTab {
    readonly id: string
    readonly presetTab?: CatalogTab
    readonly projectTab?: InputTab
}

/**
 * Whether the server serves what a control needs. A project's own control needs nothing from it; a
 * built-in one needs its slider, which the server may not serve for another dataset.
 */
export function isControlServed(
    control: ControlEntry,
    servedSliderIds: Readonly<Record<string, unknown>>,
): boolean {
    const sliderId = control.props?.sliderId
    return typeof sliderId !== "string" || !!servedSliderIds[sliderId]
}

/**
 * The tab row, in the order the project lists it, or the preset row when the project gives no list.
 *
 * Drop a project tab that would break the row or draw nothing, with a console error saying why. Never
 * return a row without slider tabs: fall back to the preset row when none of the project's are left.
 */
export function visibleTabRow(
    presetTabs: readonly CatalogTab[],
    projectTabs: readonly InputTab[] | undefined,
    servedSliderIds: Readonly<Record<string, unknown>>,
): VisibleTab[] {
    const presetRow = presetTabs.map((tab) => ({
        id: tab.id,
        presetTab: tab,
    }))
    if (!projectTabs?.length) {
        return presetRow
    }

    // Start with the E-hub's id: the E-hub button sits in the same row, and two buttons can't share an id.
    const usedIds = new Set(["ehub"])
    const projectRow: VisibleTab[] = []
    for (const projectTab of projectTabs) {
        if (usedIds.has(projectTab.id)) {
            console.error(
                `inputTabs: tab id "${projectTab.id}" is already in use`,
            )
            continue
        }
        const presetTab = presetTabs.find((tab) => tab.id === projectTab.id)
        const hasAvailableControl = (projectTab.pages ?? []).some((page) =>
            page.controls.some((control) =>
                isControlServed(control, servedSliderIds),
            ),
        )
        if (!presetTab && !hasAvailableControl) {
            console.error(
                `inputTabs: tab "${projectTab.id}" has nothing to draw for the current dataset`,
            )
            continue
        }
        usedIds.add(projectTab.id)
        projectRow.push({ id: projectTab.id, presetTab, projectTab })
    }
    return projectRow.length > 0 ? projectRow : presetRow
}
