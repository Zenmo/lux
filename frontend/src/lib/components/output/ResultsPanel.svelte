<script lang="ts">
    // The right-hand column of the main dashboard: a menu bar that decides what is shown (`ResultsBar`),
    // the two bands that describe the active scope and stale status, and one chart view (`ChartView`).
    import ChartView from "./ChartView.svelte"
    import ResultsBar from "./ResultsBar.svelte"
    import StaleChrome from "./stale/StaleChrome.svelte"
    import { t, tf } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"
    import { isLivePeriod } from "../../resultsBar"
    import { nodeTypeName, type ResultsView } from "../../resultsUi"
    import type { ResultsViewState } from "../../state/results.svelte"

    let {
        results,
        busy = false,
        highlightId = null,
        scenarioName = null,
        dataset = "",
        unrun = 0,
        hubCoopId = null,
        hubSelecting = false,
        buildingOf = new Map(),
        buildingConns = new Map(),
        onportal = undefined,
    }: {
        results: ResultsViewState
        busy?: boolean
        highlightId?: string | null
        scenarioName?: string | null
        dataset?: string
        /** Edits this picture has not been through a year run with. The same count
         *  that feeds the Calculate bar, so the two can never say different things. */
        unrun?: number
        /**
         * The energy hub's own coop id while a hub stands, else null. When the column shows that coop, the band
         * names the hub instead of counting its connections.
         */
        hubCoopId?: string | null
        /** True when these results were read while an energy hub was being put together: a group is that hub. */
        hubSelecting?: boolean
        buildingOf?: ReadonlyMap<string, string>
        buildingConns?: ReadonlyMap<string, readonly string[]>
        /**
         * Open the company portal. Handed in only when the active scope is a company connection,
         * so the band shows the button only when there is a portal to open.
         */
        onportal?: (() => void) | undefined
    } = $props()

    const data = $derived<ResultsView>(results.scopedResults!)
    const ctx = $derived(results.barContext!)
    const panelBusy = $derived(busy || results.resultsPending)
    /**
     * The connections that take part in the run, read off the area's own list of connections. Null while that
     * list is empty: an empty list says nothing about which connections are switched on.
     */
    const activeIds = $derived<ReadonlySet<string> | null>(
        results.resultsReady
            ? new Set(
                  [...results.gcRows.values()]
                      .filter((row) => row.active)
                      .map((row) => row.id),
              )
            : null,
    )

    // ---- the scope this column is describing ---------------------------------------------------------------
    const scopeKind = $derived<string>(data.scope?.kind ?? "model")
    // A whole model the project looks at as one of its groups (like the GDS of a campus) is named, so the band
    // says whose numbers these are. The area itself has no name and is not announced.
    const modelName = $derived<string>(scopeKind === "model" ? (data.scope?.name ?? "") : "")
    const isAreaScope = $derived(scopeKind === "model" && !modelName)
    const scopeId = $derived<string>(data.scope?.id ?? "")
    const scopeMembers = $derived<number>(data.scope?.memberIds?.length ?? 0)
    // The hub's total is named after the hub, without a count. A count would also include the hub's own solar,
    // wind and battery connections, which are not buildings the user picked. A hub that is still being put
    // together is named the same way.
    const isHubScope = $derived(
        scopeKind === "coop"
            && (hubSelecting || (hubCoopId != null && scopeId === hubCoopId)),
    )
    const wholeBuilding = $derived.by<boolean>(() => {
        const members = data.scope?.memberIds ?? []
        const building = members.length > 0 ? buildingOf.get(members[0]) : undefined
        const inBuilding = building == null ? undefined : buildingConns.get(building)
        return inBuilding != null && members.every((id) => buildingOf.get(id) === building) && new Set(members).size === new Set(inBuilding).size
    })
    const scopeTitle = $derived<string>(
        scopeKind === "gc"
            ? tf(
                  data.scope?.largeConnection == null
                      ? "rc.scope.connection"
                      : data.scope.largeConnection
                        ? "rc.scope.connection.large"
                        : "rc.scope.connection.small",
                  { name: data.scope?.name || scopeId },
              )
            : isHubScope
              ? t("rc.scope.ehub")
              : scopeKind === "coop"
                ? tf(wholeBuilding ? "rc.scope.building" : "rc.scope.selection", { count: String(scopeMembers) })
                : scopeKind === "node"
                  ? tf("rc.scope.node", {
                        type: nodeTypeName(data.scope?.nodeType ?? ""),
                        id: scopeId,
                    })
                  : modelName,
    )

    /** The series on screen, handed up by ChartView, so the bar's search can offer them as rows. */
    let legendRows = $state<
        ReadonlyArray<{ label: string; colorVar?: string; cls?: string }>
    >([])

    /**
     * WHAT CHANGED HEIGHT ABOVE THE PICTURE. Opening or closing the option panel makes this column's header
     * taller or shorter, which is exactly the kind of change the graphs have to be re-fitted to -- and the one
     * kind no `resize` event fires for. The counter is the signal; `ChartView` re-runs its fit on it.
     */
    let reflow = $state(0)
    let rootEl = $state<HTMLDivElement | undefined>(undefined)
</script>

<div class="rc" bind:this={rootEl}>
    <ResultsBar
        sel={results.barSelection}
        committed={results.barCommitted}
        {ctx}
        {data}
        {legendRows}
        onpreview={results.previewBarSelection}
        oncommit={results.commitBarSelection}
        onrestore={results.restoreBarSelection}
        onlayout={() => reflow++}
    />

    <!-- The scope band. Only when the column is describing something other than the whole area, because the
       area is the resting state and does not need announcing. A whole model that is one named group (see
       `modelName`) is announced by that name. It says WHAT these numbers are about and is
       the way back — the affordance the old detail panel had, kept. It sits ABOVE the Calculate band: what
       the column is about outranks what it is waiting for. -->
    {#if !isAreaScope}
        <div class="rc-band rc-band--scope">
            <span class="rc-band__mark" aria-hidden="true">
                {@html icon(
                    scopeKind === "coop" || scopeKind === "model"
                        ? "totals"
                        : scopeKind === "node"
                          ? "grid"
                          : "bolt",
                    18,
                )}
            </span>
            <span class="rc-scope__what">{scopeTitle}</span>
            {#if onportal}
                <button
                    type="button"
                    class="rc-scope__portal"
                    onclick={onportal}
                    title={t("rc.scope.toPortal")}
                    aria-label={t("rc.scope.toPortal")}
                    data-testid="rc-scope-portal"
                >
                    {t("rc.scope.toPortal")}
                </button>
            {/if}
        </div>
    {/if}

    <!-- THE CALCULATE BAND HAS LEFT THIS COLUMN (issue #160, PR #164's variant 2). The one control that
       runs the engine now stands on its own, top centre of the screen under the header:
       components/calcbar/CalculateBar.svelte owns the button, its four states and the words for them.
       It is not a statement ABOUT these charts, it is what produces them. `staged` and `oncalculate`
       went with it, straight from App.svelte, so nothing about running a year passes through here. -->
    <!-- ONE PICTURE, drawn by the component the Bedrijfsportaal's board also draws its cards with. `outerEl`
       is this whole column: in `dock` mode the graphs are fitted to the rail, and everything above them --
       the bar, the open panel, the bands -- is what they have to fit around.

       #213 — the ONLY place the outdated-results design touches this column. What StaleChrome draws around
       the picture lives in components/output/stale/; this column passes the count on and does not know what
       the result looks like. The Calculate bar of #160 counts the same number, at the top of the screen.
       It went around `.rc-result` before the picture left this file for ChartView (#197); it goes around
       the picture either way. Live is never outdated: it draws the model as it runs now. -->
    <StaleChrome
        count={results.barSelection.chart === "profielen"
        && isLivePeriod(results.barSelection.period)
            ? 0
            : unrun}
        busy={panelBusy}
    >
        <ChartView
            {data}
            sel={results.barSelection}
            {ctx}
            busy={panelBusy}
            previewing={results.barPreviewing}
            {scenarioName}
            {dataset}
            {reflow}
            {activeIds}
            fit="dock"
            outerEl={rootEl}
            onlegend={(rows) => (legendRows = rows)}
        />
    </StaleChrome>
</div>

<style>
    .rc {
        display: flex;
        flex-direction: column;
        font-family: var(--lux-font-body);
        color: var(--lux-text);
    }
    .rc button {
        font: inherit;
        cursor: pointer;
        background: none;
        border: 0;
        padding: 0;
        color: inherit;
    }
    /* The menu is a card of its own, with a gap between it and the chart card below. */
    .rc > :global(.rc-top) {
        margin-bottom: var(--lux-space-3);
    }
    .rc :global(.rc-result) {
        border-top: 1px solid var(--lux-border-overlay);
        /* corner-audit: exempt — the same plain rounded corners as the menu card. */
        border-radius: 14px;
    }
    .rc-band--scope + :global(.stale-host) :global(.rc-result) {
        border-top: 0;
        border-radius: 0 0 14px 14px;
    }
    /* ---- the banners ------------------------------------------------------------------------------------------------ */
    .rc-band {
        display: flex;
        align-items: center;
        gap: var(--lux-space-3);
        min-height: 36px;
        padding: 8px 12px;
        background: var(--lux-cta-bg);
        border: 1px solid var(--lux-border-overlay);
        background-clip: padding-box;
        border-top: 0;
        color: var(--lux-brand-black);
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-sm);
        line-height: 1.35;
    }
    .rc-band__mark {
        flex: none;
        display: inline-flex;
    }
    /* The scope band reads as a statement about the column, not a call to action, so it drops the CTA fill and
     sits on the head band, the same tone as the tab row above it. The way into the portal is the only
     interactive thing in it. It is the top strip of the chart card. */
    .rc-band--scope {
        background-color: var(--lux-tabrow-bg);
        color: var(--lux-tabrow-fg);
        gap: var(--lux-space-2);
        border-top: 1px solid var(--lux-border-overlay);
        /* corner-audit: exempt — the same plain rounded corners as the menu card. */
        border-radius: 14px 14px 0 0;
    }
    .rc-scope__what {
        flex: 1 1 auto;
        min-width: 0;
    }
    .rc-scope__portal {
        flex: none;
        background: none;
        border: 0;
        padding: 2px 4px;
        margin: -2px -4px;
        border-radius: var(--lux-radius-sm);
        color: var(--lux-tabrow-accent);
        font: inherit;
        text-decoration: underline;
        text-underline-offset: 2px;
        cursor: pointer;
    }
    .rc-scope__portal:hover {
        color: var(--lux-tabrow-fg);
    }
    .rc-scope__portal:focus-visible {
        outline: 2px solid var(--lux-tabrow-focus);
        outline-offset: 2px;
    }
</style>
