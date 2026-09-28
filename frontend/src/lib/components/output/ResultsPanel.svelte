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
    // between them IS the hover preview -- hover an option in the bar and the picture changes, leave the list
    // and it changes back.
    import ChartView from "./ChartView.svelte"
    import ResultsBar from "./ResultsBar.svelte"
    import StaleChrome from "./stale/StaleChrome.svelte"
    import { t, tf } from "../../i18n/labels"
    import { chartsNotApplicable } from "../../results"
    import { icon } from "../../resultsIcons"
    import {
        DEFAULT_SEL,
        type Sel,
        type DimCtx,
        ensure,
        pick,
        sameSel,
        chartOptions,
    } from "../../resultsBar"
    import { ctxOf, nodeTypeName, type UiData } from "../../resultsUi"

    let {
        data,
        busy = false,
        highlightId = null,
        scenarioName = null,
        dataset = "",
        live = false,
        unrun = 0,
        hubCoopId = null,
        onportal = undefined,
    }: {
        data: UiData
        busy?: boolean
        highlightId?: string | null
        scenarioName?: string | null
        dataset?: string
        live?: boolean
        /** #213 — App's `unrun`: edits this picture has not been through a year run with. The same count
         *  that feeds the Calculate bar, so the two can never say different things. */ unrun?: number
        /**
         * The energy hub's own coop id while a hub stands, else null. When the column shows that coop, the band
         * names the hub instead of counting its connections.
         */
        hubCoopId?: string | null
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
    /** Charts this scope structurally cannot answer -- struck through, exactly like a chart with no data yet. */
    const scopeDead = $derived<ReadonlySet<string>>(
        chartsNotApplicable(data.scope?.notApplicable ?? []),
    )
    // The hub's total is named after the hub, without a count. A count would also include the hub's own solar,
    // wind and battery connections, which are not buildings the user picked.
    const isHubScope = $derived(
        scopeKind === "coop" && hubCoopId != null && scopeId === hubCoopId,
    )
    const scopeTitle = $derived<string>(
        scopeKind === "gc"
            ? tf("rc.scope.connection", { id: scopeId })
            : isHubScope
              ? t("rc.scope.ehub")
              : scopeKind === "coop"
                ? tf("rc.scope.building", { count: String(scopeMembers) })
                : // A transformer is named by its kind and its id ("MS/LS-transformator SF-TR1"). The id on its own
                  // is a code off the grid data, and which layer of the grid you are standing on is the first thing
                  // the numbers below depend on (issue #149).
                  scopeKind === "node"
                  ? tf("rc.scope.node", {
                        type: nodeTypeName(data.scope?.nodeType ?? ""),
                        id: scopeId,
                    })
                  : "",
    )
    const isFullYear = $derived(
        (data.timeParameters?.steps ?? 0)
            * (data.timeParameters?.timeStep_h ?? 0)
            >= 8760,
    )
    const ctx = $derived<DimCtx>(ctxOf(data))

    // ---- the selection this column is standing on ------------------------------------------------------------
    let sel = $state<Sel>({ ...DEFAULT_SEL })
    let committed = $state<Sel>({ ...DEFAULT_SEL })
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

    // Clicking a building while looking at GTO would otherwise leave the column parked on a chart this scope
    // cannot answer. Step to the mode's first live chart instead -- the selection follows the scope, and the
    // struck-through button stays visible so it is clear WHY it moved.
    $effect(() => {
        const dead = scopeDead
        if (!dead.has(sel.chart) && !dead.has(committed.chart)) {
            return
        }
        const alive = chartOptions(sel.mode, dead).find((c) => !c.dead)
        if (!alive) {
            return
        }
        if (dead.has(sel.chart)) {
            sel = pick("chart", alive.id, sel, ctx)
        }
        if (dead.has(committed.chart)) {
            committed = pick("chart", alive.id, committed, ctx)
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
        {scopeDead}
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
       went with it, straight from App.svelte, so nothing about running a year passes through here.
       The two banners below stayed, and inherited the `live` guard the button used to give them by
       standing in front of them: without an engine there is no button, and these are then the only
       things that can say what the column is waiting for. -->
    {#if !live}
        {#if busy}
            <div class="rc-band rc-band--busy" role="status" aria-live="polite">
                <span class="rc-spinner" aria-hidden="true"></span>
                <span>
                    {tf("results.banner.simulating", {
                        status: t("results.header.recomputing"),
                    })}
                </span>
            </div>
        {:else if !isFullYear}
            <div class="rc-band">
                <span class="rc-band__mark" aria-hidden="true">
                    {@html icon("play", 18)}
                </span>
                <span>
                    {t("results.banner.clickToRun")}
                    <span class="rc-band__note">
                        {t("results.banner.clickToRunNote")}
                    </span>
                </span>
            </div>
        {/if}
    {/if}

    <!-- ONE PICTURE, drawn by the component the Bedrijfsportaal's board also draws its cards with. `outerEl`
       is this whole column: in `dock` mode the graphs are fitted to the rail, and everything above them --
       the bar, the open panel, the bands -- is what they have to fit around.

       #213 — the ONLY place the outdated-results design touches this column. What StaleChrome draws around
       the picture lives in components/output/stale/; this column passes the count on and does not know what
       the result looks like. The Calculate bar of #160 counts the same number, at the top of the screen.
       It went around `.rc-result` before the picture left this file for ChartView (#197); it goes around
       the picture either way. -->
    <StaleChrome count={unrun} {busy}>
        <ChartView
            {data}
            {sel}
            {ctx}
            {busy}
            {previewing}
            {scenarioName}
            {dataset}
            {live}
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
    /* ---- the banners, welded into the slab ---------------------------------------------------------------------- */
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
    .rc-band__note {
        display: block;
        margin-top: 2px;
        font-size: var(--lux-text-xs);
        opacity: 0.75;
    }
    .rc-band--busy {
        justify-content: center;
    }
    /* The scope band reads as a statement about the column, not a call to action, so it drops the CTA fill and
     sits on the panel's own surface. The way into the portal is the only interactive thing in it. */
    .rc-band--scope {
        background: var(--lux-surface-2);
        color: var(--lux-text);
        gap: var(--lux-space-2);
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
    .rc-spinner {
        flex: none;
        width: 16px;
        height: 16px;
        border: 2px solid var(--lux-border-strong);
        border-top-color: var(--lux-accent-fill);
        border-radius: var(--lux-radius-full);
        animation: rc-spin 900ms linear infinite;
    }
    @keyframes rc-spin {
        to {
            transform: rotate(360deg);
        }
    }
    @media (prefers-reduced-motion: reduce) {
        .rc-spinner {
            animation-duration: 0.01ms;
        }
    }
</style>
