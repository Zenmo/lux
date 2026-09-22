<script lang="ts">
    // -- THE MENU BAR: WHAT AM I LOOKING AT ------------------------------------------------------------------
    // Four cells and a search box: Soort, Grafiek, Drager, Periode. Press one and its options open in the flow
    // underneath; hover an option and the picture behind changes to show it; click and it stays. Leave the list
    // without clicking and the picture goes back. That preview-then-commit is the whole idea of this component,
    // and it is why it does NOT own the selection: `sel` is what is being previewed, `committed` is what was
    // chosen, and both live with whoever owns the picture.
    //
    // WHICH OPTIONS EXIST is `resultsBar.ts`; WHAT THEY ARE CALLED is `resultsCells.ts`; this file is the
    // affordance in between, and holds only what is genuinely the bar's own: which cell is open, what is typed
    // in the search box, and where the keyboard is.
    //
    // TWO SCREENS USE IT (issue #197). The results column changes what the column is showing; the
    // Bedrijfsportaal's chart board changes what the focused card is showing. Same bar, same option
    // combinations, because the reader is choosing the same thing.
    import { tick } from "svelte"
    import { servedAssetKeys } from "../../capexAssets"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import { chartById, reachableCharts } from "../../results"
    import { icon } from "../../resultsIcons"
    import {
        cellAria,
        cellHow,
        cellIcon,
        cellValue,
        optLabel,
    } from "../../resultsCells"
    import {
        DIM_ORDER,
        DIM_WORD,
        DIM_PANEL,
        MODE_OFF,
        type Dim,
        type Sel,
        type DimCtx,
        optionsOf,
        pick,
        pickPage,
        pickViewPage,
        sameSel,
        modeOptions,
        stateOf,
        chartOptions,
        optDead,
        viewOptionsFor,
        viewOptId,
    } from "../../resultsBar"
    import type { ResultsMode } from "../../results"
    import type { UiData } from "../../resultsUi"

    const EMPTY: ReadonlySet<string> = new Set()

    let {
        sel,
        committed,
        ctx,
        data,
        scopeDead = EMPTY,
        legendRows = [],
        shortcuts = true,
        modesOff = MODE_OFF,
        extra = undefined,
        onpreview,
        oncommit,
        onrestore,
        onlayout = undefined,
    }: {
        /** What is being previewed right now -- the hovered option, or `committed` when nothing is hovered. */
        sel: Sel
        /** What the reader actually chose. The ticks and the `on` states are read off this, never off `sel`. */
        committed: Sel
        ctx: DimCtx
        /** The payload -- read only to decide which key figures the search has somewhere to send you to. */
        data: UiData
        scopeDead?: ReadonlySet<string>
        /** The series on the picture in front of the reader, so the search can offer them as rows. */
        legendRows?: ReadonlyArray<{
            label: string
            colorVar?: string
            cls?: string
        }>
        /** Ctrl+K opens this bar's search. Off for a second bar on the same screen. */
        shortcuts?: boolean
        /** Show this selection (a hover). */
        onpreview: (next: Sel) => void
        /** Land on this selection (a click). */
        oncommit: (next: Sel) => void
        /** Put `committed` back (the pointer left the list). */
        onrestore: () => void
        /** The bar changed height -- whatever is underneath may need re-fitting. */
        onlayout?: (() => void) | undefined
        /**
         * One more cell at the end of the row. The chart board's `+` lives here rather than beside the bar:
         * adding a chart is the fifth thing you do with these four dimensions, not a separate control.
         */
        extra?: import("svelte").Snippet | undefined
        /**
         * Which Soort buttons are out of service on THIS screen. The area screen keeps Financieel and
         * Duurzaamheid struck through (feedback batch 1); the Bedrijfsportaal has drawn this connection's cost
         * charts since G4 and passes an empty set, so it does not lose them to a resemblance.
         */
        modesOff?: ReadonlySet<ResultsMode>
    } = $props()

    let openDim = $state<Dim | "search" | null>(null)
    let barEl = $state<HTMLDivElement | undefined>(undefined)
    const chartDef = $derived(chartById(sel.chart))

    // The payload reads the SEARCH index needs to know whether a key figure exists to jump to. What the search
    // offers must not depend on which chart happens to be on screen, so they come off `data` and not off the
    // picture's own state.
    const ecCarriers = $derived<string[]>(
        (data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ""),
    )
    const co2Carriers = $derived<string[]>(
        (data.co2?.carriers ?? []).map((c) => c.carrier ?? ""),
    )
    const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
    const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
    const capexServed = $derived<string[]>(
        servedAssetKeys(data.costs?.capexOpex?.assets),
    )

    // ---- preview-then-commit -----------------------------------------------------------------------------

    function preview(dim: Dim, id: string): void {
        const next = pick(dim, id, sel, ctx, modesOff)
        if (!sameSel(next, sel)) {
            onpreview(next)
        }
    }
    function restore(): void {
        if (!sameSel(sel, committed)) {
            onrestore()
        }
    }
    /**
     * PICKING AN OPTION DOES NOT CLOSE THE PANEL (Auke).
     *
     * It used to: click an option and the list folded shut under your hand. That reads as a dialog you have
     * been dismissed from, and it costs a reopen every time the answer is “not that one either” — which is
     * most of what choosing between readings of a picture is. So a click commits, the picture behind changes,
     * the tick moves to what was chosen, and the list stays open.
     *
     * THE CELL IS THE SWITCH, and the only one: pressing the same cell again closes the panel
     * (`onCellClick`). Escape and a click outside the bar still close it too — neither is picking an option.
     */
    function commitOption(dim: Dim, id: string): void {
        oncommit(pick(dim, id, sel, ctx, modesOff))
        onlayout?.()
    }
    /**
     * A CHART IS PICKED IN TWO BREATHS NOW, OR ONE (issue #154).
     *
     * Weergave lost its cell on the bar, so the views of the chart you just picked are the second section of
     * this same panel: the click commits the chart — the picture behind changes at once, on the view `ensure`
     * resolves for it — and the view row underneath is what you read next.
     *
     * It used to close the panel when that row would be empty, and asked `viewsFor` whether it would be. That
     * was the wrong list: the row is drawn from `viewOptionsFor`, and Profielen's two readings —
     * Consumptie/Productie and Import/Export — live there and in `viewsFor` do not, so picking Profielen shut
     * the panel in the reader's face with its two rows never seen. Nothing here closes the panel any more, so
     * there is no list left to ask.
     */
    function commitChart(id: string): void {
        oncommit(pick("chart", id, sel, ctx))
        onlayout?.()
    }
    /**
     * A Weergave row names a view and, where the view has pages, the page inside it — so hovering and clicking
     * one moves both halves at once. Otherwise the same preview-then-commit as every other option.
     */
    function previewViewPage(view: string | null, page: string | null): void {
        const next = pickViewPage(view, page, sel, ctx)
        if (!sameSel(next, sel)) {
            onpreview(next)
        }
    }
    function commitViewPage(view: string | null, page: string | null): void {
        oncommit(pickViewPage(view, page, sel, ctx))
        onlayout?.()
    }
    function openPanel(dim: Dim | "search"): void {
        restore()
        openDim = dim
        if (dim === "search") {
            searchQ = ""
            searchHi = 0
        }
        onlayout?.()
    }
    function closePanel(): void {
        openDim = null
        onlayout?.()
    }
    function onCellClick(dim: Dim | "search"): void {
        if (dim !== "search" && stateOf(dim, sel, ctx) !== "free") {
            return
        }
        if (openDim === dim) {
            restore()
            closePanel()
            return
        }
        openPanel(dim)
    }

    // ---- the panels ----------------------------------------------------------------------------------------
    const paneOpts = $derived.by<
        Array<{
            id: string
            label: string
            iconName: string
            on: boolean
            dead: boolean
            overflow: boolean
        }>
    >(() => {
        if (openDim === null || openDim === "search") {
            return []
        }
        if (openDim === "mode") {
            return modeOptions(modesOff).map((m) => ({
                id: m.id,
                label: t(m.labelKey),
                iconName: m.icon,
                on: committed.mode === m.id,
                dead: m.dead,
                overflow: false,
            }))
        }
        if (openDim === "chart") {
            return chartOptions(sel.mode, scopeDead).map((c) => ({
                id: c.id,
                label: t(c.labelKey),
                iconName: c.icon,
                on: committed.chart === c.id,
                dead: c.dead,
                overflow: c.overflow,
            }))
        }
        const cur =
            openDim === "view"
                ? committed.view
                : openDim === "carrier"
                  ? committed.carrier
                  : committed.period
        const dim = openDim
        return optionsOf(dim, sel, ctx).map((o) => ({
            id: o.id,
            label: optLabel(o),
            iconName: o.icon,
            on: cur === o.id,
            dead: optDead(dim, o.id),
            overflow: false,
        }))
    })
    const paneHeading = $derived.by<string>(() => {
        if (openDim === null || openDim === "search") {
            return ""
        }
        let h = t(DIM_PANEL[openDim])
        if (openDim === "chart") {
            h +=
                " — "
                + t(
                    sel.mode === "energy"
                        ? "results.mode.energy"
                        : sel.mode === "economic"
                          ? "results.mode.economic"
                          : "results.mode.sustainability",
                )
        }
        if (openDim === "view" && chartDef) {
            h += " — " + t(chartDef.labelKey)
        }
        return h
    })
    const paneOverflowAt = $derived(paneOpts.findIndex((o) => o.overflow))
    /**
     * THE SECOND SECTION OF THE CHART PANEL — the views of the chart the reader is standing on.
     *
     * Built from `sel`, not from `committed`, and that is the point: hovering a chart above previews it, and
     * this row follows, so you can see what a chart offers to read it AS before choosing it. Both sections
     * share one hover fence in the markup (`.rc-secs`), so walking down from a hovered chart into its views
     * does not snap the preview back — click a view there and chart plus view commit together.
     *
     * Empty for every chart that offers no view at all; the markup then renders nothing, and `commitChart`
     * has already closed the panel.
     *
     * ONE BUTTON PER THING YOU CAN BE LOOKING AT. Profielen's two readings — the consumption/production pair
     * and the net import/export line — are the whole list now: two rows, "Consumptie/Productie" and
     * "Import/Export", named by themselves because that chart has no view left to qualify them with (Live
     * became a period). A chart that does have views still names both halves, joined here the way
     * `paneHeading` joins its two.
     */
    const viewOpts = $derived.by<
        Array<{
            id: string
            view: string | null
            page: string | null
            label: string
            iconName: string
            on: boolean
            dead: boolean
        }>
    >(() => {
        if (openDim !== "chart") {
            return []
        }
        const here = viewOptId(sel)
        return viewOptionsFor(sel, ctx).map((o) => ({
            id: o.id,
            view: o.view,
            page: o.page,
            label: o.labelKeys.map((k) => t(k)).join(" - "),
            iconName: o.icon,
            on: here === o.id,
            dead: o.dead,
        }))
    })
    const viewHeading = $derived(
        t(DIM_PANEL.view) + (chartDef ? " — " + t(chartDef.labelKey) : ""),
    )

    // ---- search ------------------------------------------------------------------------------------------------
    let searchQ = $state("")
    let searchHi = $state(0)
    interface SearchItem {
        label: string
        type: string
        iconName?: string
        colorVar?: string
        cls?: string
        on: boolean
        act: (() => void) | null
    }
    interface KfHome {
        labelKey: LabelKey
        chart: string
        view: string | null
        page?: string
        whereKey: LabelKey
        when: () => boolean
    }
    const kfHomes = $derived.by<KfHome[]>(() => {
        const capsOk =
            (capDel != null && capDel > 0) || (capFeed != null && capFeed > 0)
        // A grid node has no Consumptie/Productie page (issue #149), so the search must not send the reader to
        // the figures that live on it.
        const hasConsProdPage = () => !ctx.netOnly
        return [
            {
                labelKey: "results.kpi.consumption",
                chart: "profielen",
                view: null,
                page: "consprod",
                whereKey: "rc.view.consprod",
                when: hasConsProdPage,
            },
            {
                labelKey: "results.kpi.production",
                chart: "profielen",
                view: null,
                page: "consprod",
                whereKey: "rc.view.consprod",
                when: hasConsProdPage,
            },
            {
                labelKey: "results.kpi.selfConsumption",
                chart: "profielen",
                view: null,
                page: "consprod",
                whereKey: "rc.view.consprod",
                when: hasConsProdPage,
            },
            {
                labelKey: "results.kpi.selfSufficiency",
                chart: "profielen",
                view: null,
                page: "consprod",
                whereKey: "rc.view.consprod",
                when: hasConsProdPage,
            },
            // Import/Export's four kengetallen are off the screen (issue #218), so they are off this list too: a
            // search row sends the reader TO a figure, and there is no sending anyone to one that is no longer
            // printed. The two peaks stay reachable — the Duurkromme prints them, and its own rows below say so.
            {
                labelKey: "rc.grid.importLimit",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capDel != null && capDel > 0,
            },
            {
                labelKey: "rc.grid.exportLimit",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capFeed != null && capFeed > 0,
            },
            {
                labelKey: "rc.grid.importLimitUsed",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capDel != null && capDel > 0,
            },
            {
                labelKey: "rc.grid.exportLimitUsed",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capFeed != null && capFeed > 0,
            },
            {
                labelKey: "rc.grid.timeOverImport",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capDel != null && capDel > 0,
            },
            {
                labelKey: "rc.grid.timeOverExport",
                chart: "netbelasting",
                view: "duurkromme",
                whereKey: "results.chart.netbelasting",
                when: () => capFeed != null && capFeed > 0,
            },
            {
                labelKey: "results.bat.capacity",
                chart: "batteries",
                view: null,
                whereKey: "results.chart.batteries",
                when: () => (data.batteries?.capacity_MWh ?? 0) > 0,
            },
            {
                labelKey: "results.bat.cycles",
                chart: "batteries",
                view: null,
                whereKey: "results.chart.batteries",
                when: () => (data.batteries?.capacity_MWh ?? 0) > 0,
            },
            {
                labelKey: "common.lifetime",
                chart: "batteries",
                view: null,
                whereKey: "results.chart.batteries",
                when: () => (data.batteries?.capacity_MWh ?? 0) > 0,
            },
            {
                labelKey: "results.gto.delivery",
                chart: "gto",
                view: null,
                whereKey: "results.chart.gto",
                when: () => !!data.gto,
            },
            {
                labelKey: "results.gto.saving",
                chart: "gto",
                view: null,
                whereKey: "results.chart.gto",
                when: () => !!data.gto,
            },
            {
                labelKey: "results.costs.importCosts",
                chart: "energyCosts",
                view: null,
                whereKey: "results.chart.energyCosts",
                when: () => ecCarriers.length > 0,
            },
            {
                labelKey: "results.costs.exportRevenue",
                chart: "energyCosts",
                view: null,
                whereKey: "results.chart.energyCosts",
                when: () => ecCarriers.length > 0,
            },
            {
                labelKey: "results.costs.netEnergy",
                chart: "energyCosts",
                view: null,
                whereKey: "results.chart.energyCosts",
                when: () => ecCarriers.length > 0,
            },
            {
                labelKey: "results.capex.lifetime",
                chart: "capexOpex",
                view: null,
                whereKey: "results.chart.capexOpex",
                when: () => capexServed.length > 0,
            },
            {
                labelKey: "results.co2.kpiLabel",
                chart: "co2",
                view: null,
                whereKey: "results.chart.co2",
                when: () => co2Carriers.length > 0,
            },
        ]
    })
    /**
     * The View rows of Profiles, as places the search can send you — all four combinations, named the way
     * the buttons name them. Built from the same `viewOptionsFor` the panel draws, so a row can never
     * appear here that is not on that list, and the dead ones (Live) are left out: the search sends you
     * somewhere, and there is no sending you to a view that is inert.
     */
    const viewHomes = $derived(
        viewOptionsFor({ ...committed, chart: "profielen" }, ctx)
            .filter((o) => !o.dead)
            .map((o) => ({
                chart: "profielen",
                view: o.view,
                page: o.page ?? undefined,
                label: o.labelKeys.map((k) => t(k)).join(" - "),
                icon: o.icon,
            })),
    )
    /** Land on chart + view + page in one committed step, from wherever the column is standing. */
    function goTo(
        chart: string,
        view: string | null,
        page: string | undefined,
    ): void {
        let next = pick("chart", chart, committed, ctx)
        if (view) {
            next = pick("view", view, next, ctx)
        }
        if (page) {
            next = pickPage(page, next, ctx)
        }
        oncommit(next)
    }
    function reachableAvailable(chartId: string): boolean {
        const def = chartById(chartId)
        if (!def || !def.available || !def.mode) {
            return false
        }
        // The scope's own veto belongs HERE, at the one place the search row is built — a scope veto that the
        // selector honours but the search does not would let search reach a chart the scope can't answer.
        if (scopeDead.has(chartId)) {
            return false
        }
        return reachableCharts(def.mode).some((c) => c.id === chartId)
    }
    const searchItems = $derived.by<SearchItem[]>(() => {
        const items: SearchItem[] = []
        for (const c of chartOptions(sel.mode, scopeDead)) {
            if (c.dead) {
                continue
            }
            items.push({
                label: t(c.labelKey),
                type: t("rc.search.typeChart"),
                iconName: c.icon,
                on: committed.chart === c.id,
                act: () => commitOption("chart", c.id),
            })
        }
        for (const h of viewHomes) {
            if (!reachableAvailable(h.chart)) {
                continue
            }
            items.push({
                label: h.label,
                type: t(DIM_WORD.view),
                iconName: h.icon,
                on:
                    committed.chart === h.chart
                    && committed.view === h.view
                    && committed.page === (h.page ?? null),
                act: () => goTo(h.chart, h.view, h.page),
            })
        }
        for (const h of kfHomes) {
            if (!h.when() || !reachableAvailable(h.chart)) {
                continue
            }
            items.push({
                label: t(h.labelKey),
                type: tf("rc.search.typeKf", { where: t(h.whereKey) }),
                iconName: chartOptions(
                    chartById(h.chart)?.mode ?? sel.mode,
                    scopeDead,
                ).find((c) => c.id === h.chart)?.icon,
                on:
                    committed.chart === h.chart
                    && (!h.view || committed.view === h.view)
                    && (!h.page || committed.page === h.page),
                act: () => goTo(h.chart, h.view, h.page),
            })
        }
        for (const r of legendRows) {
            items.push({
                label: r.label,
                type: t("rc.search.typeSeries"),
                colorVar: r.colorVar,
                cls: r.cls,
                on: true,
                act: null,
            })
        }
        const q = searchQ.trim().toLowerCase()
        if (!q) {
            return items
        }
        return items.filter((it) => it.label.toLowerCase().includes(q))
    })
    const searchShown = $derived(searchItems)
    // THE ONE PICK THAT STILL CLOSES. The search is not a setting on the bar but a jump to somewhere else,
    // and the query typed to get there means nothing once you have arrived — so it closes behind you, where
    // an option in a panel now stays put.
    function commitSearch(i: number): void {
        const it = searchShown[i]
        if (!it) {
            return
        }
        it.act?.()
        closePanel()
    }

    // ---- global listeners: outside click closes, Ctrl+K opens search ------------------------------------------
    $effect(() => {
        const onDown = (e: PointerEvent): void => {
            if (!openDim) {
                return
            }
            if (barEl && e.target instanceof Node && barEl.contains(e.target)) {
                return
            }
            restore()
            closePanel()
        }
        const onKey = (e: KeyboardEvent): void => {
            if (!shortcuts) {
                return
            }
            if (
                (e.ctrlKey || e.metaKey)
                && !e.altKey
                && (e.key === "k" || e.key === "K")
            ) {
                e.preventDefault()
                if (openDim === "search") {
                    ;(
                        barEl?.querySelector(
                            ".rc-input",
                        ) as HTMLInputElement | null
                    )?.focus()
                } else {
                    openPanel("search")
                    tick().then(() =>
                        (
                            barEl?.querySelector(
                                ".rc-input",
                            ) as HTMLInputElement | null
                        )?.focus(),
                    )
                }
            }
        }
        document.addEventListener("pointerdown", onDown)
        document.addEventListener("keydown", onKey)
        return () => {
            document.removeEventListener("pointerdown", onDown)
            document.removeEventListener("keydown", onKey)
        }
    })
    function onTopKeydown(e: KeyboardEvent): void {
        if (e.key === "Escape" && openDim) {
            e.preventDefault()
            restore()
            closePanel()
            return
        }
        const cell = (e.target as HTMLElement).closest?.(".rc-cell")
        if (cell && barEl) {
            const cells = Array.from(
                barEl.querySelectorAll<HTMLButtonElement>(".rc-cell"),
            )
            const i = cells.indexOf(cell as HTMLButtonElement)
            let n: HTMLButtonElement | undefined
            if (e.key === "ArrowRight") {
                n = cells[(i + 1) % cells.length]
            } else if (e.key === "ArrowLeft") {
                n = cells[(i + cells.length - 1) % cells.length]
            } else if (e.key === "Home") {
                n = cells[0]
            } else if (e.key === "End") {
                n = cells[cells.length - 1]
            }
            if (n) {
                e.preventDefault()
                cells.forEach((c) => (c.tabIndex = c === n ? 0 : -1))
                n.focus()
            }
            return
        }
        if (
            openDim === "search"
            && (e.target as HTMLElement).classList?.contains("rc-input")
        ) {
            if (e.key === "ArrowDown") {
                e.preventDefault()
                searchHi = (searchHi + 1) % Math.max(1, searchShown.length)
            } else if (e.key === "ArrowUp") {
                e.preventDefault()
                searchHi =
                    (searchHi - 1 + Math.max(1, searchShown.length))
                    % Math.max(1, searchShown.length)
            } else if (e.key === "Enter") {
                e.preventDefault()
                commitSearch(searchHi)
            }
            return
        }
        if (openDim && openDim !== "search") {
            const opt = (e.target as HTMLElement).closest?.("[data-opt]")
            if (opt && barEl) {
                const list = Array.from(
                    barEl.querySelectorAll<HTMLButtonElement>("[data-opt]"),
                )
                const j = list.indexOf(opt as HTMLButtonElement)
                let nx: HTMLButtonElement | undefined
                if (e.key === "ArrowRight" || e.key === "ArrowDown") {
                    nx = list[(j + 1) % list.length]
                } else if (e.key === "ArrowLeft" || e.key === "ArrowUp") {
                    nx = list[(j + list.length - 1) % list.length]
                } else if (e.key === "Home") {
                    nx = list[0]
                } else if (e.key === "End") {
                    nx = list[list.length - 1]
                }
                if (nx) {
                    e.preventDefault()
                    list.forEach((f) => (f.tabIndex = -1))
                    nx.tabIndex = 0
                    nx.focus()
                }
            }
        }
    }
    function onOptsLeave(): void {
        restore()
    }
    function onOptsFocusOut(e: FocusEvent): void {
        const to = e.relatedTarget as HTMLElement | null
        if (!to || !to.closest?.("[data-opt]")) {
            restore()
        }
    }
</script>

<div
    class="rc-top"
    onkeydown={onTopKeydown}
    role="presentation"
    bind:this={barEl}
>
    <div
        class="rc-bar"
        role="toolbar"
        aria-label={t("results.header.modeGroup")}
        data-testid="rc-bar"
    >
        {#each DIM_ORDER as d (d)}
            {@const how = cellHow(d, sel, ctx)}
            <button
                type="button"
                class="rc-cell"
                class:is-open={openDim === d}
                data-dim={d}
                data-how={how}
                aria-haspopup={how === "free" ? "true" : undefined}
                aria-expanded={how === "free" ? openDim === d : undefined}
                aria-disabled={how !== "free" ? "true" : undefined}
                aria-label={cellAria(d, sel, ctx)}
                title={cellAria(d, sel, ctx)}
                tabindex={d === "mode" ? 0 : -1}
                onclick={() => onCellClick(d)}
            >
                <span class="rc-cell__ic">
                    {#if how !== "off"}{@html cellIcon(
                            d,
                            sel,
                            ctx,
                            scopeDead,
                        )}{/if}
                </span>
                <span class="rc-cell__word">{t(DIM_WORD[d])}</span>
            </button>
        {/each}
        <button
            type="button"
            class="rc-cell rc-cell--search"
            class:is-open={openDim === "search"}
            data-dim="search"
            aria-haspopup="true"
            aria-expanded={openDim === "search"}
            aria-label={t("rc.search.tip")}
            title={t("rc.search.tip")}
            tabindex="0"
            onclick={() => onCellClick("search")}
        >
            <span class="rc-cell__ic">{@html icon("search", 20)}</span>
            <span class="rc-cell__word">{t(DIM_WORD.search)}</span>
        </button>
        {@render extra?.()}
    </div>

    {#if openDim && openDim !== "search"}
        <div class="rc-panelbox">
            <div class="rc-pane">
                <h3 class="rc-pane__h">{paneHeading}</h3>
                <!-- ONE HOVER FENCE AROUND BOTH SECTIONS (issue #154). `restore()` on leaving is what undoes a
               hover preview, and the Chart panel now has a SECOND section under the first: fencing each
               section on its own would snap the preview back the moment the pointer crossed the gap between
               them, which is exactly the move "pick a chart, then pick how to read it" is made of. -->
                <div
                    class="rc-secs"
                    role="presentation"
                    onmouseleave={onOptsLeave}
                    onfocusout={onOptsFocusOut}
                >
                    <div
                        class="rc-opts"
                        role="listbox"
                        tabindex="-1"
                        aria-label={paneHeading}
                    >
                        {#each paneOpts as o, i (o.id)}
                            {#if i === paneOverflowAt && paneOverflowAt > 0}
                                <h4 class="rc-pane__sub rc-pane__sub--overflow">
                                    {t("results.overflow.title")}
                                </h4>
                            {/if}
                            <button
                                type="button"
                                class="rc-opt"
                                role="option"
                                data-opt={o.id}
                                data-off={o.dead ? "yes" : undefined}
                                aria-selected={o.on}
                                aria-disabled={o.dead ? "true" : undefined}
                                aria-label={o.dead
                                    ? tf(
                                          openDim === "mode"
                                              ? "rc.mode.dead"
                                              : openDim === "carrier"
                                                ? "rc.opt.noData"
                                                : "rc.opt.deadView",
                                          { label: o.label },
                                      )
                                    : o.label}
                                title={o.dead
                                    ? t("rc.opt.notAvailable")
                                    : o.label}
                                tabindex="-1"
                                onmouseenter={() => {
                                    if (
                                        !o.dead
                                        && openDim
                                        && openDim !== "search"
                                    ) {
                                        preview(openDim, o.id)
                                    }
                                }}
                                onfocus={() => {
                                    if (
                                        !o.dead
                                        && openDim
                                        && openDim !== "search"
                                    ) {
                                        preview(openDim, o.id)
                                    }
                                }}
                                onclick={() => {
                                    if (
                                        o.dead
                                        || !openDim
                                        || openDim === "search"
                                    ) {
                                        return
                                    }
                                    if (openDim === "chart") {
                                        commitChart(o.id)
                                    } else {
                                        commitOption(openDim, o.id)
                                    }
                                }}
                            >
                                <span class="rc-opt__ic">
                                    {@html icon(o.iconName, 20)}
                                </span>
                                <span class="rc-opt__w">
                                    {o.label}{#if o.on}<span
                                            class="rc-opt__check"
                                        >
                                            {@html icon("check", 12)}
                                        </span>{/if}
                                </span>
                            </button>
                        {/each}
                    </div>
                    <!-- WEERGAVE, WHERE IT BELONGS: under the chart it belongs to. It was a cell of its own on the
                 bar, switched off on every chart that offers no view — which is most of them.

                 Drawn only when there is more than one row: one option is not a choice, the same rule the
                 bar's own cells follow (`stateOf`). A grid node's Profielen is the first chart to have a
                 single reading (issue #149), and a list of one would be a control that does nothing. -->
                    {#if openDim === "chart" && viewOpts.length > 1}
                        <h4
                            class="rc-pane__sub rc-pane__sub--views"
                            data-testid="rc-view-section"
                        >
                            {viewHeading}
                        </h4>
                        <div
                            class="rc-opts"
                            role="listbox"
                            tabindex="-1"
                            aria-label={viewHeading}
                        >
                            {#each viewOpts as o (o.id)}
                                <button
                                    type="button"
                                    class="rc-opt"
                                    role="option"
                                    data-opt={o.id}
                                    data-off={o.dead ? "yes" : undefined}
                                    aria-selected={o.on}
                                    aria-disabled={o.dead ? "true" : undefined}
                                    aria-label={o.dead
                                        ? tf("rc.opt.deadView", {
                                              label: o.label,
                                          })
                                        : o.label}
                                    title={o.dead
                                        ? t("rc.opt.notAvailable")
                                        : o.label}
                                    tabindex="-1"
                                    onmouseenter={() => {
                                        if (!o.dead) {
                                            previewViewPage(o.view, o.page)
                                        }
                                    }}
                                    onfocus={() => {
                                        if (!o.dead) {
                                            previewViewPage(o.view, o.page)
                                        }
                                    }}
                                    onclick={() => {
                                        if (!o.dead) {
                                            commitViewPage(o.view, o.page)
                                        }
                                    }}
                                >
                                    <span class="rc-opt__ic">
                                        {@html icon(o.iconName, 20)}
                                    </span>
                                    <span class="rc-opt__w">
                                        {o.label}{#if o.on}<span
                                                class="rc-opt__check"
                                            >
                                                {@html icon("check", 12)}
                                            </span>{/if}
                                    </span>
                                </button>
                            {/each}
                        </div>
                    {/if}
                </div>
            </div>
        </div>
    {:else if openDim === "search"}
        <div class="rc-panelbox">
            <div class="rc-pane" data-kind="search">
                <h3 class="rc-pane__h">{t("rc.search.title")}</h3>
                <div class="rc-field">
                    {@html icon("search", 16)}
                    <input
                        class="rc-input"
                        type="text"
                        role="combobox"
                        aria-expanded="true"
                        aria-autocomplete="list"
                        aria-controls="rc-slist"
                        aria-label={t("rc.search.aria")}
                        placeholder={t("rc.search.placeholder")}
                        autocomplete="off"
                        spellcheck="false"
                        bind:value={searchQ}
                        oninput={() => (searchHi = 0)}
                    />
                </div>
                <h4 class="rc-pane__sub">{t("rc.search.results")}</h4>
                <div
                    class="rc-slist"
                    id="rc-slist"
                    role="listbox"
                    aria-label={t("rc.search.results")}
                >
                    {#if searchShown.length === 0}
                        <p class="rc-snone">{t("rc.search.none")}</p>
                    {:else}
                        {#each searchShown as it, i (it.type + it.label)}
                            <div
                                class="rc-srow"
                                role="option"
                                tabindex="-1"
                                data-hi={i === searchHi ? "yes" : "no"}
                                data-committed={it.on ? "yes" : "no"}
                                aria-selected={i === searchHi}
                                onmouseenter={() => (searchHi = i)}
                                onpointerdown={(e) => e.preventDefault()}
                                onclick={() => commitSearch(i)}
                                onkeydown={(e) => {
                                    if (e.key === "Enter") {
                                        commitSearch(i)
                                    }
                                }}
                            >
                                <span class="rc-srow__ic">
                                    {#if it.iconName}{@html icon(
                                            it.iconName,
                                            16,
                                        )}
                                    {:else}<span
                                            class="rc-mark {it.cls ?? ''}"
                                            style={it.colorVar
                                                ? `background:var(${it.colorVar})`
                                                : ""}
                                            aria-hidden="true"
                                        ></span>{/if}
                                </span>
                                <span class="rc-srow__name">{it.label}</span>
                                <span class="rc-srow__type">{it.type}</span>
                                <span class="rc-srow__check">
                                    {#if it.on}{@html icon("check", 13)}{/if}
                                </span>
                            </div>
                        {/each}
                    {/if}
                </div>
            </div>
        </div>
    {/if}
</div>

<style>
    /* The button reset the column applies to everything inside it -- repeated because Svelte scopes styles
     per component, and every cell and every option in here is a <button>. */
    .rc-top button {
        font: inherit;
        cursor: pointer;
        background: none;
        border: 0;
        padding: 0;
        color: inherit;
    }
    /* ---- the header card: bar + panel + sentence, welded into the slab top --------------------------------- */
    .rc-top {
        font-family: var(--lux-font-heading);
        background: var(--lux-surface);
        border: 1px solid var(--lux-border);
        border-radius: 14px 14px 0 0;
        overflow: hidden;
        /* LOAD-BEARING. Both screens put this bar in a flex COLUMN (the results column, and the chart board
       of the Bedrijfsportaal), and `overflow: hidden` costs a flex item its automatic minimum size — so
       in the portal the 49 px bar was being squeezed to 30 and CLIPPED: the words under the icons were
       cut off and the bottom of every cell stopped taking clicks, which is a menu bar you cannot use.
       The bar is the same height on every screen; it never shrinks to make room for the picture. */
        flex: none;
    }
    .rc-bar {
        display: grid;
        grid-auto-flow: column;
        grid-auto-columns: 1fr;
        gap: 2px;
        padding: 6px;
        background: var(--lux-surface-2);
        border-bottom: 1px solid var(--lux-border);
    }
    /* `.rc-bar .rc-cell`, not a bare `.rc-cell`: the column-wide button reset (`.rc-top button`, above)
     has higher specificity (one class + one element) than a lone class and would otherwise win,
     leaving every cell with zero padding/border/background regardless of what's written below — the
     same trap `.cv .rc-tool` documents in ChartView.svelte. Two classes beats one class + one element. */
    .rc-bar .rc-cell {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 2px;
        min-height: 44px;
        min-width: 0;
        padding: 5px 1px;
        border-radius: var(--lux-radius-sm);
        color: var(--lux-text-muted);
        transition:
            background var(--lux-transition),
            color var(--lux-transition),
            box-shadow var(--lux-transition);
    }
    .rc-bar .rc-cell:hover {
        background: var(--lux-surface);
        color: var(--lux-text);
    }
    /* Active tab: white card lifted out of the grey track, same pair of cues as the header's segmented
     controls (fill swap + weight), just no accent fill here — the icon/label colour carries it instead. */
    .rc-bar .rc-cell.is-open {
        background: var(--lux-surface);
        color: var(--lux-accent-strong);
        box-shadow: 0 1px 3px rgba(0, 0, 0, 0.15);
    }
    .rc-cell.is-open .rc-cell__word {
        font-weight: 800;
    }
    .rc-bar .rc-cell[data-how="locked"] {
        cursor: not-allowed;
        color: var(--lux-text-faint);
        border-bottom: 3px dashed var(--lux-border-strong);
    }
    .rc-bar .rc-cell[data-how="locked"]:hover {
        background: none;
        color: var(--lux-text-faint);
    }
    .rc-bar .rc-cell[data-how="off"] {
        cursor: not-allowed;
        color: var(--lux-text-faint);
        opacity: 0.72;
    }
    .rc-bar .rc-cell[data-how="off"]:hover {
        background: none;
        color: var(--lux-text-faint);
    }
    .rc-cell[data-how="off"] .rc-cell__ic {
        width: 20px;
        height: 20px;
    }
    .rc-cell__ic {
        display: inline-flex;
    }
    .rc-cell__word {
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.15;
        max-width: 100%;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .rc-cell:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -3px;
    }

    /* ---- the option panel, opened in the flow --------------------------------------------------------------- */
    .rc-panelbox {
        padding: 10px;
        border-bottom: 1px solid var(--lux-border);
    }
    .rc-pane__h {
        margin: 0 0 8px;
        font: 700 var(--lux-text-xs)/1 var(--lux-font-heading);
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--lux-text-faint);
    }
    /* Horizontal pills (icon, label, trailing check when chosen) — matching the left panel's chip
     language — instead of the old icon-over-label mini-cards. Each sizes to its own content and the
     row wraps, so a long label never has to break mid-word inside a fixed-width card. */
    .rc-opts {
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
    }
    /* `.rc-opts .rc-opt`, not a bare `.rc-opt` — same specificity trap as `.rc-bar .rc-cell` above: the
     column-wide button reset otherwise wins and every unselected chip renders with zero border/padding/
     background, leaving only `[aria-selected='true']` (two classes' worth of specificity) looking right. */
    .rc-opts .rc-opt {
        display: flex;
        flex: fit-content;
        flex-direction: row;
        align-items: center;
        justify-content: center;
        gap: 6px;
        padding: 6px 12px;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — a small pill chip, same flat-corner direction as the tab groove above. */
        border-radius: 7px;
        background: var(--lux-surface);
        color: var(--lux-text-muted);
        transition:
            background var(--lux-transition),
            color var(--lux-transition),
            border-color var(--lux-transition);
    }
    .rc-opts .rc-opt:hover {
        background: var(--lux-surface-2);
        color: var(--lux-text);
        border-color: var(--lux-border-strong);
    }
    .rc-opts .rc-opt[aria-selected="true"] {
        background: var(--lux-accent-subtle);
        border-color: var(--lux-accent-fill);
        color: var(--lux-accent-fill);
    }
    .rc-opt[aria-selected="true"] .rc-opt__w {
        font-weight: 700;
    }
    .rc-opt:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 1px;
    }
    .rc-opt__ic {
        display: inline-flex;
        flex: none;
    }
    .rc-opt__w {
        display: inline-flex;
        align-items: center;
        gap: 5px;
        font-size: var(--lux-text-xs);
        line-height: 1.2;
        white-space: nowrap;
        /* HOLONline2 reserves more descent than its glyphs ever use, so centring the line box (what align-items
       does) still leaves the visible letterforms riding high of the icon beside them. Nudge the ink down to
       match. */
        margin-top: 3px;
    }
    .rc-opt__check {
        display: inline-flex;
        flex: none;
        align-self: center;
    }
    .rc-opt[data-off="yes"] {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .rc-opt[data-off="yes"]:hover {
        background: var(--lux-surface-2);
        color: inherit;
    }
    .rc-opt[data-off="yes"] .rc-opt__w {
        text-decoration: line-through;
    }
    .rc-pane__sub {
        margin: 10px 0 4px;
        font: 700 var(--lux-text-xs)/1 var(--lux-font-heading);
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--lux-text-faint);
    }
    /* Bled out of `.rc-panelbox`'s own 10px padding the same way `.rc-slist` is below, so the rule touches
     the panel's true left/right edge. */
    .rc-pane__sub--overflow {
        flex-basis: 100%;
        margin: 10px -10px 4px;
        padding: 6px 10px 0;
        border-top: 1px dashed var(--lux-border-strong);
    }
    /* The Weergave section of the Chart panel. A solid rule rather than the overflow row's dashed one: that
     one marks charts the six-slot rule pushed out, this one starts a second question. */
    .rc-pane__sub--views {
        margin: 10px -10px 4px;
        padding: 8px 10px 0;
        border-top: 1px solid var(--lux-border);
    }

    /* ---- the search pane -------------------------------------------------------------------------------------- */
    .rc-field {
        display: flex;
        align-items: center;
        gap: 7px;
        padding: 6px 10px;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — a small pill-adjacent field, same flat-corner direction as the chips above. */
        border-radius: 7px;
        background: var(--lux-surface);
        color: var(--lux-text-faint);
    }
    .rc-field:focus-within {
        border-color: var(--lux-accent-border);
        box-shadow: 0 0 0 2px var(--lux-accent-subtle);
    }
    .rc-input {
        flex: 1;
        min-width: 0;
        min-height: 24px;
        border: 0;
        background: none;
        color: var(--lux-text);
        font: 400 var(--lux-text-sm)/1.4 var(--lux-font-heading);
    }
    .rc-input::placeholder {
        color: var(--lux-text-faint);
    }
    .rc-input:focus-visible {
        outline: none;
    }
    /* Bled out of `.rc-panelbox`'s own 10px padding so a selected row's tint and left rail reach the
     card's true edge */
    .rc-slist {
        max-height: 208px;
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        scrollbar-width: thin;
        margin: 0 -10px;
    }
    .rc-srow {
        display: grid;
        grid-template-columns: 18px 1fr auto 14px;
        align-items: center;
        gap: 8px;
        min-height: 30px;
        /* left padding is 3px short of the right, so the border-left below makes up the difference and
       the row's text still lines up under the heading above it */
        padding: 4px 10px 4px 7px;
        border-left: 3px solid transparent;
        font-size: var(--lux-text-sm);
        color: var(--lux-text);
        cursor: pointer;
    }
    .rc-srow:not(:last-child) {
        border-bottom: 1px solid var(--lux-border);
    }
    .rc-srow[data-hi="yes"] {
        background: var(--lux-surface-2);
        border-left-color: var(--lux-accent);
    }
    /* A row already picked (the tick shown by `.rc-srow__check`) reads as chosen at rest, not only while
     the keyboard/mouse happens to be hovering it — this rule comes after `[data-hi='yes']` so a row
     that's both wins the same tint (there's nothing to add for "chosen and briefly hovered too"). */
    .rc-srow[data-committed="yes"] {
        background: var(--lux-accent-subtle);
        border-left-color: var(--lux-accent-fill);
    }
    .rc-srow[data-committed="yes"] .rc-srow__name {
        color: var(--lux-accent-fill);
        font-weight: 700;
    }
    .rc-srow__ic {
        display: inline-flex;
        justify-content: center;
        color: var(--lux-text-muted);
    }
    .rc-srow__name {
        min-width: 0;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .rc-srow__type {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .rc-srow__check {
        display: inline-flex;
        color: var(--lux-accent);
    }
    .rc-snone {
        margin: 4px 0;
        padding: 0 10px;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }

    /* ---- the sentence, which is the chart's sub-line: see `.rc-sub` in the result card ----------------------- */

    /* `.rc-calc` stood here — the full-width slab that ran the engine. It is the Pill under the header
     now; its styling went with it to components/calcbar/CalcBarPill.svelte. */
</style>
