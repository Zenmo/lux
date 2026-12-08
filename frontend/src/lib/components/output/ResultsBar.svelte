<script lang="ts">
    // -- THE MENU OF THE RESULTS COLUMN ------------------------------------------------------------------------
    // One tab per category and one tab for the search. A category tab opens the menu under it. The menu has a
    // row for each choice: chart, view, carrier and period. Resting on an option for half a second previews it
    // in the picture behind. A click keeps it. Leaving the option without a click puts the picture back.
    //
    // This component does not own the selection. `sel` is what is previewed and `committed` is what was
    // chosen. Both live with whoever owns the picture: the results column, or the Bedrijfsportaal's board
    // (issue #197).
    //
    // WHICH OPTIONS EXIST is `resultsBar.ts`; WHAT THEY ARE CALLED is `resultsCells.ts`.
    import { eventOrigin } from "../../uiRoot"
    import { tick } from "svelte"
    import { slide } from "svelte/transition"
    import { servedAssetKeys } from "../../capexAssets"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import { chartById, reachableCharts, type ResultsMode } from "../../results"
    import { icon } from "../../resultsIcons"
    import { chartIconOf, optLabel } from "../../resultsCells"
    import { periodShape } from "../../resultsData"
    import {
        DIM_WORD,
        type Dim,
        type Sel,
        type DimCtx,
        type Opt,
        type PeriodButton,
        optionsOf,
        periodButtonsFor,
        pick,
        pickPage,
        pickViewPage,
        returnToMode,
        sameSel,
        modeOptions,
        stateOf,
        chartOptions,
        optDead,
        pagesFor,
        pagesInOwnRow,
        viewOptionsFor,
        viewOptId,
    } from "../../resultsBar"
    import type { ResultsView } from "../../resultsUi"

    let {
        sel,
        committed,
        ctx,
        data,
        legendRows = [],
        shortcuts = true,
        startOpen = false,
        extra = undefined,
        onpreview,
        oncommit,
        onrestore,
        onlayout = undefined,
    }: {
        /** What is being previewed right now -- the hovered option, or `committed` when nothing is hovered. */
        sel: Sel
        /** What the reader actually chose. The ticks and the selected tab are read off this, never off `sel`. */
        committed: Sel
        ctx: DimCtx
        /** The payload -- read only to decide which key figures the search has somewhere to send you to. */
        data: ResultsView
        scopeDead?: ReadonlySet<string>
        /** The series on the picture in front of the reader, so the search can offer them as rows. */
        legendRows?: ReadonlyArray<{
            label: string
            colorVar?: string
            cls?: string
        }>
        /** Ctrl+K and "/" open this bar's search. Off for a second bar on the same screen. */
        shortcuts?: boolean
        startOpen?: boolean
        /** One more cell at the end of the row. The chart board's add and close buttons live here. */
        extra?: import("svelte").Snippet | undefined
        /** Show this selection (a hover). */
        onpreview: (next: Sel) => void
        /** Land on this selection (a click). */
        oncommit: (next: Sel) => void
        /** Put `committed` back (the pointer left the option). */
        onrestore: () => void
        /** The bar changed height -- whatever is underneath may need re-fitting. */
        onlayout?: (() => void) | undefined
    } = $props()

    const uid = $props.id()
    // svelte-ignore state_referenced_locally -- only where the menu starts
    let panel = $state<"menu" | "search" | null>(startOpen ? "menu" : null)
    let barEl = $state<HTMLDivElement | undefined>(undefined)
    let searchInput = $state<HTMLInputElement | undefined>(undefined)

    // The menu, the search and the rows of the menu slide open and closed. That is motion, so it follows the
    // computer's own setting for motion.
    const SLIDE_MS =
        typeof matchMedia === "function"
        && matchMedia("(prefers-reduced-motion: reduce)").matches
            ? 0
            : 320
    // The bar keeps its open shape until the panel under it has slid away.
    let closing = $state(false)
    function fold(): void {
        closing = SLIDE_MS > 0 && panel !== null
        panel = null
    }
    // A slide has ended, so the height is final and whatever is underneath can be fitted to it.
    function settled(): void {
        closing = false
        onlayout?.()
    }

    // The payload reads the SEARCH index needs to know whether a key figure exists to jump to. What the search
    // offers must not depend on which chart happens to be on screen, so they come off `data` and not off the
    // picture's own state.
    const ecCarriers = $derived<string[]>(
        (data.costs?.energy?.carriers ?? []).map((c) => c.carrier),
    )
    const co2Carriers = $derived<string[]>(
        (data.co2?.carriers ?? []).map((c) => c.carrier ?? ""),
    )
    const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
    const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
    const capexServed = $derived<string[]>(
        servedAssetKeys(data.costs?.capexMaintenance?.assets),
    )

    // ---- preview-then-commit -----------------------------------------------------------------------------

    // A pointer that only passes over an option on its way somewhere else must not change the picture.
    const PREVIEW_DELAY_MS = 500
    let previewTimer: ReturnType<typeof setTimeout> | undefined
    function cancelPreview(): void {
        clearTimeout(previewTimer)
    }
    $effect(() => cancelPreview)
    function preview(next: Sel): void {
        if (!sameSel(next, sel)) {
            onpreview(next)
        }
    }
    // The option the mouse came to rest on. Only a mouse that moved onto an option counts: when a row slides
    // away under a mouse that lies still, the option that ends up under it is not previewed.
    let rested: EventTarget | null = null
    function rest(option: EventTarget | null, next: () => Sel): void {
        if (rested === option) {
            return
        }
        rested = option
        cancelPreview()
        previewTimer = setTimeout(() => preview(next()), PREVIEW_DELAY_MS)
    }
    function restore(): void {
        rested = null
        cancelPreview()
        if (!sameSel(sel, committed)) {
            onrestore()
        }
    }
    // Picking an option does not close the menu. The reader can try the next option straight away.
    function commit(next: Sel): void {
        cancelPreview()
        oncommit(next)
        onlayout?.()
    }

    // ---- the tabs ------------------------------------------------------------------------------------------
    const tabs = $derived(modeOptions(ctx))
    const isTabOn = (mode: ResultsMode): boolean =>
        panel !== "search" && committed.mode === mode

    // The last choice made in each category. Coming back to a category opens on it.
    const lastByMode: Partial<Record<ResultsMode, Sel>> = {}
    $effect(() => {
        lastByMode[committed.mode] = { ...committed }
    })

    function onTabClick(mode: ResultsMode): void {
        restore()
        if (isTabOn(mode)) {
            if (panel === "menu") {
                fold()
            } else {
                panel = "menu"
            }
        } else {
            oncommit(returnToMode(mode, lastByMode[mode], committed, ctx))
            panel = "menu"
        }
        onlayout?.()
    }
    function openSearch(): void {
        restore()
        panel = "search"
        searchQ = ""
        searchHi = 0
        onlayout?.()
        tick().then(() => searchInput?.focus())
    }
    function closePanel(): void {
        restore()
        fold()
        onlayout?.()
    }
    function onSearchTabClick(): void {
        if (panel === "search") {
            closePanel()
        } else {
            openSearch()
        }
    }

    // ---- the menu ------------------------------------------------------------------------------------------
    // A second press on the chosen group of periods folds its row in, and the next press folds it out again.
    // That is not a choice: the chosen period and the picture stay as they are. Choosing a group anew opens
    // its row.
    let groupFolded = $state(false)
    function press(option: MenuOpt): void {
        if (option.dead) {
            return
        }
        if (option.group && option.on) {
            groupFolded = !groupFolded
            onlayout?.()
            return
        }
        if (option.group) {
            groupFolded = false
        }
        commit(option.next())
    }
    interface MenuOpt {
        id: string
        label: string
        iconName: string
        on: boolean
        dead: boolean
        /** A button that stands for several periods. Chosen, it has a row of its own under the period row. */
        group?: boolean
        /** A chosen group whose row is folded out. */
        open?: boolean
        next: () => Sel
    }
    interface MenuRow {
        /** Which row this is: the choice it holds, or the group of periods it shows. */
        key: string
        dim: Dim
        /** What a screen reader calls the row. */
        label: string
        /**
         * Four options that stand as two pairs, so the row never breaks as three and one. "fit": the pairs
         * share one line when there is room, otherwise each has a line of its own. "rows": each pair always
         * has a line of its own.
         */
        pairs?: "fit" | "rows"
        opts: MenuOpt[]
    }
    // Four periods stand as two pairs. Two weeks followed by two days are always two rows: the weeks on top
    // and the days below. Any other four share one line when they fit.
    const pairsOf = (periods: readonly Opt[]): MenuRow["pairs"] => {
        if (periods.length !== 4) {
            return undefined
        }
        const weeksThenDays = periods.every((period, i) => {
            const shape = periodShape(period.id)
            return shape.week != null && shape.day === i >= 2
        })
        return weeksThenDays ? "rows" : "fit"
    }
    // Built from what was chosen, not from what is previewed: a preview changes the picture and leaves the
    // menu as it is, so nothing moves under the pointer. A row is only drawn when it holds a real choice; a
    // fixed carrier or period is still named in the chart's sub-line. The rows are also there while the menu
    // is closed, so they stay in view while it slides away.
    const rows = $derived.by<MenuRow[]>(() => {
        const charts = chartOptions(committed.mode, ctx)
        const out: MenuRow[] = [
            {
                key: "chart",
                dim: "chart",
                label: t(DIM_WORD.chart),
                // Four charts stand as two pairs too, so a row of long names never breaks as three and one.
                pairs: charts.length === 4 ? "fit" : undefined,
                opts: charts.map((c) => ({
                    id: c.id,
                    label: t(c.labelKey),
                    iconName: c.icon,
                    on: committed.chart === c.id,
                    dead: c.dead,
                    next: () => pick("chart", c.id, committed, ctx),
                })),
            },
        ]
        const views = viewOptionsFor(committed, ctx)
        if (views.length > 1) {
            const here = viewOptId(committed)
            out.push({
                key: "view",
                dim: "view",
                label: t(DIM_WORD.view),
                opts: views.map((o) => ({
                    id: o.id,
                    label: o.labelKeys.map((k) => t(k)).join(" - "),
                    iconName: o.icon,
                    on: here === o.id,
                    dead: o.dead,
                    next: () => pickViewPage(o.view, o.page, committed, ctx),
                })),
            })
        }
        const pages = pagesInOwnRow(committed.chart) ? pagesFor(committed, ctx) : []
        if (pages.length > 1) {
            out.push({
                key: "page",
                dim: "view",
                label: t("results.conn.calculation"),
                opts: pages.map((o) => ({
                    id: o.id,
                    label: optLabel(o),
                    iconName: o.icon,
                    on: committed.page === o.id,
                    dead: false,
                    next: () => pickPage(o.id, committed, ctx),
                })),
            })
        }
        if (stateOf("carrier", committed, ctx) === "free") {
            out.push({
                key: "carrier",
                dim: "carrier",
                label: t(DIM_WORD.carrier),
                opts: optionsOf("carrier", committed, ctx).map((o) => ({
                    id: o.id,
                    label: optLabel(o),
                    iconName: o.icon,
                    on: committed.carrier === o.id,
                    dead: optDead("carrier", o.id, committed, ctx),
                    next: () => pick("carrier", o.id, committed, ctx),
                })),
            })
        }
        if (stateOf("period", committed, ctx) === "free") {
            const periodOpt = (o: Opt): MenuOpt => ({
                id: o.id,
                label: optLabel(o),
                iconName: o.icon,
                on: committed.period === o.id,
                dead: optDead("period", o.id, committed, ctx),
                next: () => pick("period", o.id, committed, ctx),
            })
            const buttons = periodButtonsFor(committed, ctx)
            const holds = (button: PeriodButton): boolean =>
                button.members.some((member) => member.id === committed.period)
            out.push({
                key: "period",
                dim: "period",
                label: t(DIM_WORD.period),
                pairs: pairsOf(buttons.map((button) => button.opt)),
                opts: buttons.map((button) =>
                    button.members.length === 0
                        ? periodOpt(button.opt)
                        : {
                              id: button.opt.id,
                              label: optLabel(button.opt),
                              iconName: button.opt.icon,
                              on: holds(button),
                              dead: false,
                              group: true,
                              open: holds(button) && !groupFolded,
                              // The button lands on the first of its periods. Inside the group it changes nothing.
                              next: () =>
                                  holds(button)
                                      ? committed
                                      : pick(
                                            "period",
                                            button.members[0].id,
                                            committed,
                                            ctx,
                                        ),
                          },
                ),
            })
            // The group that holds the chosen period shows its periods in a row of its own, unless the reader
            // folded that row in.
            const open = buttons.find(holds)
            if (open && !groupFolded) {
                out.push({
                    key: `period-${open.opt.id}`,
                    dim: "period",
                    label: optLabel(open.opt),
                    pairs: pairsOf(open.members),
                    opts: open.members.map(periodOpt),
                })
            }
        }
        return out
    })
    const deadLabel = (dim: Dim, label: string): string =>
        tf(dim === "carrier" ? "rc.opt.noData" : "rc.opt.deadView", { label })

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
                labelKey: "results.capex.investment",
                chart: "capexMaintenance",
                view: null,
                whereKey: "results.chart.capexMaintenance",
                when: () => capexServed.length > 0,
            },
            {
                labelKey: "results.capex.lifetime",
                chart: "capexMaintenance",
                view: null,
                whereKey: "results.chart.capexMaintenance",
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
        return reachableCharts(def.mode, ctx.chartSelection).some(
            (c) => c.id === chartId,
        )
    }
    const searchItems = $derived.by<SearchItem[]>(() => {
        const items: SearchItem[] = []
        for (const m of tabs) {
            if (m.dead) {
                continue
            }
            for (const c of chartOptions(m.id, ctx)) {
                if (c.dead) {
                    continue
                }
                items.push({
                    label: `${t(m.labelKey)} · ${t(c.labelKey)}`,
                    type: t("rc.search.typeChart"),
                    iconName: c.icon,
                    on: committed.chart === c.id,
                    act: () => goTo(c.id, null, undefined),
                })
            }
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
                iconName: chartIconOf(h.chart),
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
    // The search is a jump to somewhere else, so it closes behind you once you arrive.
    function commitSearch(i: number): void {
        const it = searchItems[i]
        if (!it) {
            return
        }
        it.act?.()
        closePanel()
    }

    // ---- global listeners: outside click closes, Ctrl+K and "/" open the search --------------------------------
    const isTyping = (target: EventTarget | null): boolean => {
        const el = target instanceof HTMLElement ? target : null
        return (
            !!el
            && (el.isContentEditable
                || el.tagName === "INPUT"
                || el.tagName === "TEXTAREA"
                || el.tagName === "SELECT")
        )
    }
    $effect(() => {
        const onDown = (e: PointerEvent): void => {
            if (!panel) {
                return
            }
            const origin = eventOrigin(e)
            if (barEl && origin instanceof Node && barEl.contains(origin)) {
                return
            }
            closePanel()
        }
        const onKey = (e: KeyboardEvent): void => {
            if (!shortcuts) {
                return
            }
            const ctrlK =
                (e.ctrlKey || e.metaKey)
                && !e.altKey
                && (e.key.toLowerCase() === "k" || e.code === "KeyK")
            const slash =
                e.key === "/"
                && !e.ctrlKey
                && !e.metaKey
                && !e.altKey
                && !isTyping(eventOrigin(e))
            if (!ctrlK && !slash) {
                return
            }
            e.preventDefault()
            if (panel === "search") {
                searchInput?.focus()
            } else {
                openSearch()
            }
        }
        document.addEventListener("pointerdown", onDown)
        document.addEventListener("keydown", onKey, { capture: true })
        return () => {
            document.removeEventListener("pointerdown", onDown)
            document.removeEventListener("keydown", onKey, { capture: true })
        }
    })
    function moveFocus(
        e: KeyboardEvent,
        list: HTMLElement[],
        current: HTMLElement,
        back: readonly string[],
        forward: readonly string[],
    ): void {
        const i = list.indexOf(current)
        let next: HTMLElement | undefined
        if (forward.includes(e.key)) {
            next = list[(i + 1) % list.length]
        } else if (back.includes(e.key)) {
            next = list[(i + list.length - 1) % list.length]
        } else if (e.key === "Home") {
            next = list[0]
        } else if (e.key === "End") {
            next = list[list.length - 1]
        }
        if (!next) {
            return
        }
        e.preventDefault()
        list.forEach((el) => (el.tabIndex = el === next ? 0 : -1))
        next.focus()
    }
    function onTopKeydown(e: KeyboardEvent): void {
        if (e.key === "Escape" && panel) {
            e.preventDefault()
            closePanel()
            return
        }
        const target = e.target as HTMLElement
        const tab = target.closest?.<HTMLElement>(".rc-tab")
        if (tab && barEl) {
            moveFocus(
                e,
                Array.from(barEl.querySelectorAll<HTMLElement>(".rc-tab")),
                tab,
                ["ArrowLeft"],
                ["ArrowRight"],
            )
            return
        }
        if (panel === "search" && target.classList?.contains("rc-input")) {
            const n = Math.max(1, searchItems.length)
            if (e.key === "ArrowDown") {
                e.preventDefault()
                searchHi = (searchHi + 1) % n
            } else if (e.key === "ArrowUp") {
                e.preventDefault()
                searchHi = (searchHi - 1 + n) % n
            } else if (e.key === "Enter") {
                e.preventDefault()
                commitSearch(searchHi)
            }
            return
        }
        const opt = target.closest?.<HTMLElement>("[data-opt]")
        if (panel === "menu" && opt && barEl) {
            moveFocus(
                e,
                Array.from(barEl.querySelectorAll<HTMLElement>("[data-opt]")),
                opt,
                ["ArrowLeft", "ArrowUp"],
                ["ArrowRight", "ArrowDown"],
            )
        }
    }
    function onRowsFocusOut(e: FocusEvent): void {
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
        class:is-folded={panel === null && !closing}
        role="toolbar"
        aria-label={t("results.header.modeGroup")}
        data-testid="rc-bar"
    >
        {#each tabs as m (m.id)}
            {@const on = isTabOn(m.id)}
            <button
                type="button"
                class="rc-tab"
                class:is-on={on}
                data-mode={m.id}
                aria-current={on ? "true" : undefined}
                aria-expanded={on ? panel === "menu" : undefined}
                aria-controls={on && panel === "menu"
                    ? `${uid}-menu`
                    : undefined}
                aria-disabled={m.dead ? "true" : undefined}
                aria-label={m.dead
                    ? tf("rc.mode.dead", { label: t(m.labelKey) })
                    : t(m.labelKey)}
                title={m.dead
                    ? tf("common.unavailable", { name: t(m.labelKey) })
                    : t(m.labelKey)}
                tabindex={on ? 0 : -1}
                onclick={() => {
                    if (!m.dead) {
                        onTabClick(m.id)
                    }
                }}
            >
                <span class="rc-tab__ic">{@html icon(m.icon, 20)}</span>
                <span class="rc-tab__word">
                    {t(m.labelKey)}
                    {#if on}
                        <span
                            class="rc-tab__chev"
                            class:is-open={panel === "menu"}
                            aria-hidden="true"
                        >
                            {@html icon("chevron", 12)}
                        </span>
                    {/if}
                </span>
            </button>
        {/each}
        <button
            type="button"
            class="rc-tab rc-tab--search"
            class:is-on={panel === "search"}
            data-mode="search"
            aria-expanded={panel === "search"}
            aria-label={t("rc.search.tip")}
            title={t(DIM_WORD.search)}
            tabindex={panel === "search" ? 0 : -1}
            onclick={onSearchTabClick}
        >
            <span class="rc-tab__ic">{@html icon("search", 20)}</span>
            <span class="rc-tab__word">{t(DIM_WORD.search)}</span>
        </button>
        {@render extra?.()}
    </div>

    {#snippet option(dim: Dim, o: MenuOpt)}
        <button
            type="button"
            class="rc-opt"
            role="option"
            data-opt={o.id}
            data-off={o.dead ? "yes" : undefined}
            aria-selected={o.on}
            aria-disabled={o.dead ? "true" : undefined}
            aria-label={o.dead ? deadLabel(dim, o.label) : o.label}
            title={o.dead
                ? tf("common.unavailable", { name: o.label })
                : o.label}
            tabindex="-1"
            onmousemove={(e) => {
                if (!o.dead) {
                    rest(e.currentTarget, o.next)
                }
            }}
            onmouseleave={restore}
            onfocus={(e) => {
                if (!o.dead && e.currentTarget.matches(":focus-visible")) {
                    preview(o.next())
                }
            }}
            onclick={() => press(o)}
        >
            <span class="rc-opt__ic">
                {@html icon(o.iconName, 20)}
            </span>
            <span class="rc-opt__w">
                {o.label}{#if o.on}<span
                        class="rc-opt__check"
                        class:is-open={o.open}
                    >
                        {@html icon(o.group ? "chevron" : "check", 12)}
                    </span>{/if}
            </span>
        </button>
    {/snippet}

    {#if panel === "menu"}
        <div
            class="rc-panelbox"
            data-kind="menu"
            id={`${uid}-menu`}
            transition:slide={{ duration: SLIDE_MS }}
            onintroend={settled}
            onoutroend={settled}
        >
            <div
                class="rc-rows"
                role="presentation"
                onfocusout={onRowsFocusOut}
            >
                {#each rows as row, i (row.key)}
                    <div
                        class="rc-opts"
                        class:is-shaded={i % 2 === 1}
                        class:is-rows={row.pairs === "rows"}
                        role="listbox"
                        tabindex="-1"
                        aria-label={row.label}
                        data-dim={row.dim}
                        transition:slide={{ duration: SLIDE_MS }}
                        onintroend={() => onlayout?.()}
                        onoutroend={() => onlayout?.()}
                    >
                        {#if row.pairs}
                            {#each [row.opts.slice(0, 2), row.opts.slice(2)] as pair, p (p)}
                                <div class="rc-pair" role="presentation">
                                    {#each pair as o (o.id)}
                                        {@render option(row.dim, o)}
                                    {/each}
                                </div>
                            {/each}
                        {:else}
                            {#each row.opts as o (o.id)}
                                {@render option(row.dim, o)}
                            {/each}
                        {/if}
                    </div>
                {/each}
            </div>
        </div>
    {:else if panel === "search"}
        <div
            class="rc-panelbox"
            data-kind="search"
            transition:slide={{ duration: SLIDE_MS }}
            onintroend={settled}
            onoutroend={settled}
        >
            <div class="rc-field">
                {@html icon("search", 16)}
                <input
                    class="rc-input"
                    type="text"
                    role="combobox"
                    aria-expanded="true"
                    aria-autocomplete="list"
                    aria-controls={`${uid}-slist`}
                    aria-label={t("rc.search.aria")}
                    placeholder={t("rc.search.placeholder")}
                    autocomplete="off"
                    spellcheck="false"
                    bind:this={searchInput}
                    bind:value={searchQ}
                    oninput={() => (searchHi = 0)}
                />
            </div>
            <div
                class="rc-slist"
                id={`${uid}-slist`}
                role="listbox"
                aria-label={t("rc.search.results")}
            >
                {#if searchItems.length === 0}
                    <p class="rc-snone">{t("rc.search.none")}</p>
                {:else}
                    {#each searchItems as it, i (it.type + it.label)}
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
                                {#if it.iconName}{@html icon(it.iconName, 16)}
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
    {/if}
</div>

<style>
    /* The button reset the column applies to everything inside it -- repeated because Svelte scopes styles
     per component, and every tab and every option in here is a <button>. */
    .rc-top button {
        font: inherit;
        cursor: pointer;
        background: none;
        border: 0;
        padding: 0;
        color: inherit;
    }
    .rc-top {
        font-family: var(--lux-font-heading);
        background: var(--lux-surface);
        border: 1px solid var(--lux-border-overlay);
        background-clip: padding-box;
        /* Teal under the tab row's rounded corners, so the card's white can't show through their soft edge. */
        background-image: linear-gradient(
            var(--lux-tabrow-bg) 14px,
            transparent 14px
        );
        /* corner-audit: exempt — the results column keeps plain rounded corners. */
        border-radius: 14px;
        box-shadow: var(--lux-elevation-overlay);
        overflow: hidden;
        /* LOAD-BEARING. Both screens put this bar in a flex COLUMN (the results column, and the chart board
       of the Bedrijfsportaal), and `overflow: hidden` costs a flex item its automatic minimum size — so
       in the portal the bar was being squeezed and CLIPPED. The bar is the same height on every screen;
       it never shrinks to make room for the picture. */
        flex: none;
    }
    .rc-bar {
        display: grid;
        grid-auto-flow: column;
        grid-auto-columns: 1fr;
        align-items: end;
        gap: 4px;
        padding: 6px 6px 0;
        /* The head band: the menu and the chart below stay white, so the chart palette keeps a neutral
           ground. */
        background: var(--lux-tabrow-bg);
        border-bottom: 1px solid var(--lux-border);
    }
    /* Folded, the tab row is the whole card, so its bottom corners need teal under them too. */
    .rc-top:has(.rc-bar.is-folded) {
        background-color: var(--lux-tabrow-bg);
    }
    /* With the menu folded, the bar has the same room below the tabs as above them. The card's own border
     closes it. */
    .rc-bar.is-folded {
        padding-bottom: 6px;
        border-bottom: 0;
    }
    /* `.rc-bar .rc-tab`, not a bare `.rc-tab`: the button reset above has more weight than one class. */
    .rc-bar .rc-tab {
        position: relative;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 2px;
        min-height: 46px;
        min-width: 0;
        margin-bottom: -1px;
        padding: 5px 2px 6px;
        border: 1px solid transparent;
        border-bottom: 0;
        /* corner-audit: exempt — a tab rounds both top corners and opens onto the menu below. */
        border-radius: 10px 10px 0 0;
        color: var(--lux-tabrow-fg-muted);
        transition:
            background var(--lux-transition),
            color var(--lux-transition);
    }
    .rc-bar .rc-tab:hover {
        background: color-mix(in srgb, var(--lux-tabrow-fg) 8%, transparent);
        color: var(--lux-tabrow-fg);
    }
    /* The selected tab has the same surface as the menu or chart under it, and covers the line between
     them. Like a selected browser tab, it reads as one piece with what it opened. */
    .rc-bar .rc-tab.is-on {
        z-index: 1;
        background: var(--lux-surface);
        border-color: var(--lux-border);
        color: var(--lux-accent-strong);
    }
    /* Folded, a tab is a button of its own, with the bar visible above and below it. */
    .rc-bar.is-folded .rc-tab {
        margin-bottom: 0;
        border-bottom: 1px solid transparent;
        /* corner-audit: exempt — the same plain rounded corners as the tab when the menu is open. */
        border-radius: 10px;
    }
    .rc-bar.is-folded .rc-tab.is-on {
        border-color: var(--lux-border);
    }
    .rc-bar .rc-tab[aria-disabled="true"] {
        cursor: not-allowed;
        opacity: 0.5;
    }
    .rc-tab__ic {
        display: inline-flex;
    }
    .rc-tab__word {
        display: inline-flex;
        align-items: center;
        gap: 3px;
        max-width: 100%;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.15;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .rc-tab.is-on .rc-tab__word {
        font-weight: 800;
    }
    .rc-tab__chev {
        display: inline-flex;
        flex: none;
        transition: transform var(--lux-transition);
    }
    .rc-tab__chev.is-open {
        transform: rotate(180deg);
    }
    .rc-tab:focus-visible {
        outline: 2px solid var(--lux-tabrow-focus);
        outline-offset: -3px;
    }
    /* The open tab is the menu's surface, cut out of the band, so it takes the theme's own ring. */
    .rc-tab.is-on:focus-visible {
        outline-color: var(--lux-focus);
    }

    /* ---- the menu, opened in the flow ------------------------------------------------------------------------ */
    .rc-panelbox {
        padding: 10px;
    }
    /* The rows of the menu reach the edges of the card, so the box around them has no padding of its own. */
    .rc-panelbox[data-kind="menu"] {
        padding: 0;
    }
    .rc-rows {
        display: flex;
        flex-direction: column;
    }
    /* Each row is a band from edge to edge. Horizontal pills (icon, label, trailing check when chosen): each
     sizes to its own content and the row wraps, so a long label never has to break mid-word. */
    .rc-opts {
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
        padding: 8px 10px;
        transition: background var(--lux-transition);
    }
    /* Every other row is shaded, and a thin line lies between two rows. That keeps the rows apart. */
    .rc-opts.is-shaded {
        background: var(--lux-tabrow-row-bg);
    }
    /* Four options as two pairs, each option the same width. The two pairs share a line when both fit.
     Otherwise each pair has a line of its own, so the row never breaks as three and one. */
    .rc-pair {
        display: flex;
        flex: 1 1 0;
        gap: 6px;
    }
    .rc-opts .rc-pair .rc-opt {
        flex: 1 1 0;
    }
    /* Here each pair always has a line of its own. */
    .rc-opts.is-rows .rc-pair {
        flex-basis: 100%;
    }
    .rc-rows > .rc-opts + .rc-opts {
        border-top: 1px solid var(--lux-border);
    }
    /* `.rc-opts .rc-opt`, not a bare `.rc-opt`: same reason as `.rc-bar .rc-tab` above. */
    .rc-opts .rc-opt {
        display: flex;
        flex: fit-content;
        flex-direction: row;
        align-items: center;
        justify-content: center;
        gap: 6px;
        padding: 6px 12px;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — a small pill chip. */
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
    /* On a shaded row that fill is the row's own colour, so there it is a step darker. */
    .rc-opts.is-shaded .rc-opt:not([data-off="yes"]):hover {
        background: color-mix(
            in srgb,
            var(--lux-border) 55%,
            var(--lux-surface-2)
        );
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
        transition: transform var(--lux-transition);
    }
    /* The arrow of a group points up while its row is folded out, like the arrow of a tab. */
    .rc-opt__check.is-open {
        transform: rotate(180deg);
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
        margin: 8px -10px 0;
    }
    .rc-srow {
        display: grid;
        grid-template-columns: 18px 1fr auto 14px;
        align-items: center;
        gap: 8px;
        min-height: 30px;
        /* left padding is 3px short of the right, so the border-left below makes up the difference and
       the row's text still lines up with the search field above it */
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
</style>
