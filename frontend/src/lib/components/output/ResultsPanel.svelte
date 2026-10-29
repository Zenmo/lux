<script module lang="ts">
    // The column opens on Live the first time the model opens, and on the year after that.
    let openedBefore = false
</script>

<script lang="ts">
    // -- THE RESULTS COLUMN -----------------------------------------------------------------------------------
    // The right-hand column of the main dashboard, and now only the joinery: a menu bar that decides WHAT you
    // are looking at (`ResultsBar`), the two bands that say what the column is about and what it is waiting
    // for, and one picture (`ChartView`).
    //
    // Both halves left this file for issue #197: the Bedrijfsportaal's chart board shows the same pictures with
    // the same bar over them, and the issue asks for exactly the same UI and the same option combinations. One
    // component each, two screens.
    //
    // WHAT STAYED HERE is what this column owns: which connection or building it is describing, and the
    // selection itself. `sel` is what is being previewed, `committed` is what was chosen, and the difference
    // between them IS the hover preview -- hover an option in the bar and the picture changes, leave the
    // option and it changes back.
    import ChartView from "./ChartView.svelte"
    import ResultsBar from "./ResultsBar.svelte"
    import StaleChrome from "./stale/StaleChrome.svelte"
    import { t, tf } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"
    import {
        DEFAULT_SEL,
        type Sel,
        type DimCtx,
        ensure,
        isLivePeriod,
        sameSel,
    } from "../../resultsBar"
    import { ctxOf, nodeTypeName, type ResultsView } from "../../resultsUi"
    import type { ResolvedChartSelection } from "../../results"

    let {
        data,
        busy = false,
        highlightId = null,
        scenarioName = null,
        dataset = "",
        unrun = 0,
        hubCoopId = null,
        hubSelecting = false,
        onportal = undefined,
        chartSelection,
    }: {
        data: ResultsView
        busy?: boolean
        highlightId?: string | null
        scenarioName?: string | null
        dataset?: string
        /** Which charts this column offers, resolved by App from the project's options. */
        chartSelection: ResolvedChartSelection
        /** #213 — App's `unrun`: edits this picture has not been through a year run with. The same count
         *  that feeds the Calculate bar, so the two can never say different things. */ unrun?: number
        /**
         * The energy hub's own coop id while a hub stands, else null. When the column shows that coop, the band
         * names the hub instead of counting its connections.
         */
        hubCoopId?: string | null
        /** True when these results were read while an energy hub was being put together: a group is that hub. */
        hubSelecting?: boolean
        /**
         * THE WAY INTO THE BEDRIJFSPORTAAL, and the only one. It is handed in only when this scope IS a
         * company connection, so the band shows it exactly when there is a portal to go to.
         *
         * What used to stand here was "Terug naar het hele gebied". That is gone on purpose (both for
         * companies and for houses): clicking the map away from a building already drops the selection,
         * so the band spent its one line of chrome on the move you get for free and had nowhere to put
         * the one you cannot make anywhere else.
         */
        onportal?: (() => void) | undefined
    } = $props()

    // ---- the scope this column is describing ---------------------------------------------------------------
    const scopeKind = $derived<string>(data.scope?.kind ?? "model")
    const isAreaScope = $derived(scopeKind === "model")
    const scopeId = $derived<string>(data.scope?.id ?? "")
    const scopeMembers = $derived<number>(data.scope?.memberIds?.length ?? 0)
    // The hub's total is named after the hub, without a count. A count would also include the hub's own solar,
    // wind and battery connections, which are not buildings the user picked. A hub that is still being put
    // together is named the same way.
    const isHubScope = $derived(
        scopeKind === "coop"
            && (hubSelecting || (hubCoopId != null && scopeId === hubCoopId)),
    )
    const scopeTitle = $derived<string>(
        scopeKind === "gc"
            ? tf("rc.scope.connection", { name: data.scope?.name || scopeId })
            : isHubScope
              ? t("rc.scope.ehub")
              : scopeKind === "coop"
                ? tf("rc.scope.building", { count: String(scopeMembers) })
                : scopeKind === "node"
                  ? tf("rc.scope.node", {
                        type: nodeTypeName(data.scope?.nodeType ?? ""),
                        id: scopeId,
                    })
                    // Region model: who runs it and at what voltage, from the national capacity map.
                    + (data.scope?.operator ? ` · ${data.scope.operator}` : "")
                    + (data.scope?.voltage_kV ? ` · ${data.scope.voltage_kV} kV` : "")
                  : "",
    )
    const ctx = $derived<DimCtx>(ctxOf(data, chartSelection))

    // ---- the selection this column is standing on ------------------------------------------------------------
    const startSel: Sel = openedBefore
        ? DEFAULT_SEL
        : { ...DEFAULT_SEL, period: "liveWeek" }
    openedBefore = true
    let sel = $state<Sel>({ ...startSel })
    let committed = $state<Sel>({ ...startSel })
    const previewing = $derived(!sameSel(sel, committed))

    $effect(() => {
        const c = ctx
        const s2 = ensure(sel, c)
        if (!sameSel(s2, sel)) {
            sel = s2
        }
        const c2 = ensure(committed, c)
        if (!sameSel(c2, committed)) {
            committed = c2
        }
    })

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
        {sel}
        {committed}
        {ctx}
        {data}
        {legendRows}
        onpreview={(next) => (sel = next)}
        oncommit={(next) => {
            sel = next
            committed = { ...next }
        }}
        onrestore={() => (sel = { ...committed })}
        onlayout={() => reflow++}
    />

    <!-- The scope band. Only when the column is describing something other than the whole area, because the
       area is the resting state and does not need announcing. It says WHAT these numbers are about and is
       the way back — the affordance the old detail panel had, kept. It sits ABOVE the Calculate band: what
       the column is about outranks what it is waiting for. -->
    {#if !isAreaScope}
        <div class="rc-band rc-band--scope">
            <span class="rc-band__mark" aria-hidden="true">
                {@html icon(
                    scopeKind === "coop"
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
        count={sel.chart === "profielen" && isLivePeriod(sel.period)
            ? 0
            : unrun}
        {busy}
    >
        <ChartView
            {data}
            {sel}
            {ctx}
            {busy}
            {previewing}
            {scenarioName}
            {dataset}
            {reflow}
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
        border-top: 1px solid var(--lux-border);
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
        border: 1px solid var(--lux-border);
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
     sits on the panel's own surface. The way into the portal is the only interactive thing in it. It is the
     top strip of the chart card. */
    .rc-band--scope {
        background: var(--lux-surface-2);
        color: var(--lux-text);
        gap: var(--lux-space-2);
        border-top: 1px solid var(--lux-border);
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
        color: var(--lux-accent);
        font: inherit;
        text-decoration: underline;
        text-underline-offset: 2px;
        cursor: pointer;
    }
    .rc-scope__portal:hover {
        color: var(--lux-accent-strong);
    }
    .rc-scope__portal:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
</style>
