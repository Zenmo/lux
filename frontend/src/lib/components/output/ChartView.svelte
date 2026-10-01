<script lang="ts">
    // -- ONE CHART, AND EVERYTHING NEEDED TO READ IT ----------------------------------------------------------
    // The picture the results column shows, lifted out of it so there is exactly one of them. Given a payload
    // and a `Sel` -- mode, chart, view, page, carrier, period -- this draws the title, the sub-line that says
    // what you are looking at, its Kengetallen, the reading tools (aflezen/zoomen/verschuiven, the shared
    // y-axis, the CSV export, the info button), the chart itself and its legends.
    //
    // WHY IT IS ITS OWN COMPONENT (issue #197). The Bedrijfsportaal's chart board puts several of these side
    // by side, and the issue asks for "the exact same chart/view UI/UX as the results section of the main
    // dashboard". Two implementations of that could only drift; this is the one.
    //
    // WHAT IT DOES NOT OWN: the selection. `sel` comes in, and nothing here writes it -- the bar above
    // (ResultsBar.svelte) is the one way to change what is being looked at. The state that IS this picture's
    // own stays here: which legend rows are switched off, the pointer mode, the zoom window, the y-lock and
    // the CAPEX asset dialog. Those belong to the picture in front of the reader and are dropped whenever it
    // is replaced.
    //
    // HOW TALL THE GRAPHS ARE -- `fit`:
    //   'dock'   the results column: the window is fixed and the graphs give, so the fit solves for the rail
    //            (`outerEl`, which is the whole column and not just this card) and the panels take exactly
    //            the height the rest of the column leaves.
    //   'width'  a card on the portal's board: there is no rail to fit against, so height is width x ratio
    //            with the same floors, and nothing above the card is measured.
    import { tick, untrack } from "svelte"
    import ChartPanel from "./ChartPanel.svelte"
    import ChartLegend from "./ChartLegend.svelte"
    import KeyFigures from "./KeyFigures.svelte"
    import type { KeyFigureRow } from "./keyFigures"
    import InfoPopover from "../common/InfoPopover.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import CapexConfigModal from "../input/CapexConfigModal.svelte"
    import ProfileExportDialog from "./ProfileExportDialog.svelte"
    import NetloadHeatmap from "../map/NetloadHeatmap.svelte"
    import { HEAT_SCALES, type HeatScaleId } from "../../netloadHeatmap.js"
    import {
        defaultIncludedAssets,
        filterCapexOpex,
        includedAssetTypes,
        servedAssetKeys,
    } from "../../capexAssets"
    import { CHART_INFO } from "../../chartInfo.js"
    import {
        sunClock,
        toggleSun,
        setLiveView,
        formatSpeed,
        SHADOW_MAX_SPEED,
    } from "../../map/sunClock.svelte.js"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import { langState } from "../../i18n/lang.svelte"
    import {
        yearBalanceOption,
        windowBalanceOption,
        weekSeriesOption,
        daySeriesOption,
        sankeyOption,
        netLoadOption,
        batterySocOption,
        batteryWeekLoadOption,
        batteryCapacityText,
        co2MonthlyOption,
        co2PieOption,
        co2TotalKg,
        co2CarrierColorVar,
        ecName,
        assetName,
        energyCostsOption,
        energyCostsTotals,
        capexOpexKpis,
        connectionCostsOption,
        totalCostsOption,
        monthlyBalanceOption,
        assetFlowsOption,
        hasAssetFlows,
        weekDaySlice,
        gtoOption,
        gelijktijdigheidOption,
        gtoSaving,
        seriesName,
        weekMembersOption,
        dayMembersOption,
        yearFlowsOption,
        yearFlowSeries,
        hasYearFlows,
        hasYearFlowsDaily,
        yearFlowsZoomable,
        timeBarRoom,
        assetFlowLabel,
        assetFlowColorVar,
        weekFlowsOption,
        dayFlowsOption,
        weekFlowSeries,
        hasWeekFlows,
        type NetLoadMode,
        type WeekSlice,
        type TotalsCarrier,
        type CostsData,
        type BatteryMode,
        type MemberSeries,
    } from "../../charts.js"
    import { fmtMWh, fmt1, fmt1f, fmt2f, fmtEur } from "../../format.js"
    import { monthsShort } from "../../charts.js"
    import { chartById, chartsNotApplicable } from "../../results"
    import { icon } from "../../resultsIcons"
    import {
        cellHow,
        cellValue,
        chartIconOf,
        optLabel,
    } from "../../resultsCells"
    import {
        PERIOD_OPTS,
        pageOpt,
        type Dim,
        type Sel,
        type DimCtx,
    } from "../../resultsBar"
    import {
        resolveWin,
        maskFor,
        netStats,
        hoursOverLimits,
        peakDayStart,
        selfconsBars,
        deviceBars,
        carrierBars,
        windowBars,
        flowLegendRows,
        gridCurveRows,
        gridMasksFor,
        periodShape,
        fixedWeeksOf,
        fixedDayIndex,
        type BarSpec,
    } from "../../resultsData"
    import type { UiData } from "../../resultsUi"

    let {
        data,
        sel,
        ctx,
        busy = false,
        previewing = false,
        scenarioName = null,
        dataset = "",
        fit = "dock",
        outerEl = undefined,
        reflow = 0,
        onlegend = undefined,
    }: {
        data: UiData
        /** What is being looked at. Read-only here: the bar owns it. */
        sel: Sel
        ctx: DimCtx
        busy?: boolean
        /** The bar is showing a hovered option that has not been committed -- the sub-line says so. */
        previewing?: boolean
        /** Display name of the scenario on screen, for export filenames. Null on Custom and while unknown. */
        scenarioName?: string | null
        /** Which dataset the export reads a group's members from. */
        dataset?: string
        fit?: "dock" | "width"
        /** `fit="dock"` only: the element whose height the graphs are fitted into (the whole column). */
        outerEl?: HTMLElement | undefined
        /** Bumped by the parent when something ABOVE this card changed height, so the fit runs again. */
        reflow?: number
        /** The legend rows of the picture on screen, handed up for the bar's search index. */
        onlegend?:
            | ((
                  rows: ReadonlyArray<{
                      label: string
                      colorVar?: string
                      cls?: string
                  }>,
              ) => void)
            | undefined
    } = $props()

    // ---- what the payload says about itself ------------------------------------------------------------------
    const scopeKind = $derived<string>(data.scope?.kind ?? "model")
    const isAreaScope = $derived(scopeKind === "model")
    const scopeId = $derived<string>(data.scope?.id ?? "")
    /** Charts this scope cannot answer. They say what to select instead of drawing a chart. */
    const scopeDead = $derived<ReadonlySet<string>>(
        chartsNotApplicable(data.scope?.notApplicable ?? []),
    )
    // The two cost charts of one connection say it in their own branch below.
    const scopeGap = $derived<{ title: LabelKey; note: LabelKey } | null>(
        !scopeDead.has(sel.chart)
            ? null
            : scopeKind === "node"
              ? {
                    title: "rc.scopeDead.nodeTitle",
                    note: "rc.scopeDead.nodeNote",
                }
              : sel.chart === "gto"
                ? {
                      title: "rc.scopeDead.groupTitle",
                      note: "rc.scopeDead.groupNote",
                  }
                : null,
    )
    const chartDef = $derived(chartById(sel.chart))
    const k = $derived(data.kpis)
    const timeStep = $derived(data.timeParameters?.timeStep_h ?? 0.25)
    const isFullYear = $derived(
        (data.timeParameters?.steps ?? 0)
            * (data.timeParameters?.timeStep_h ?? 0)
            >= 8760,
    )
    const bal = $derived(data.yearBalance_kW ?? [])
    const ecCarriers = $derived<string[]>(
        (data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ""),
    )
    const co2Carriers = $derived<string[]>(
        (data.co2?.carriers ?? []).map((c) => c.carrier ?? ""),
    )
    const fixedWeeks = $derived(fixedWeeksOf(data.batteries))

    /**
     * What this card is actually drawing, for a chart whose view may have pages. On Profiles this is always
     * the page -- the consumption/production pair or the net line, since both its views are paged and chosen
     * together on one View button. On every other chart there are no pages and it is the view id itself, so
     * every branch below asks this one question rather than picking apart a view and a page.
     */
    const profPage = $derived<string | null>(sel.page ?? sel.view)
    const pageLabel = (id: string): string => {
        const o = pageOpt(id)
        return o ? optLabel(o) : id
    }

    // ---- data windows for the current selection ------------------------------------------------------------
    // The range comes from the chart's own time bar. yearBalanceOption ships a dataZoom slider under its
    // axis; that bar is the control, and ChartPanel reports where its handles stand. Everything the column
    // prints for Import/Export — the key figures and the Showing sentence — reads that range, so the
    // numbers can never describe a different stretch than the picture.
    let chartRange = $state<{ min: number; max: number } | null>(null)
    $effect(() => {
        void sel.chart
        void sel.view
        void sel.page
        void sel.carrier
        void sel.period
        void data
        chartRange = null
    })

    const winFull = $derived(
        sel.period ? resolveWin(sel.period, bal, timeStep, fixedWeeks) : null,
    )
    // the reported range is in the axis's own units (hours of the year for the year chart)
    const winSel = $derived.by<ReturnType<typeof resolveWin>>(() => {
        if (!chartRange || !winFull) {
            return winFull
        }
        const from = Math.max(
            winFull.from,
            Math.round(chartRange.min / timeStep),
        )
        const to = Math.min(
            winFull.from + winFull.samples,
            Math.round(chartRange.max / timeStep),
        )
        return to - from >= 2 ? { from, samples: to - from } : winFull
    })
    const maskSel = $derived(sel.period ? maskFor(sel.period, timeStep) : null)
    const perDay = $derived(Math.round(24 / timeStep))
    const profShape = $derived(periodShape(sel.period))
    const profWeek = $derived<WeekSlice | undefined>(
        profShape.side === "summer" ? data.summerWeek : data.winterWeek,
    )
    const profDayIdx = $derived.by<number>(() => {
        if (!profShape.day) {
            return 0
        }
        const dir = profShape.side === "summer" ? "feedin" : "delivery"
        if (profShape.fixed) {
            const w = resolveWin(
                profShape.week ?? "",
                bal,
                timeStep,
                fixedWeeks,
            )
            return w ? fixedDayIndex(bal, timeStep, w.from, dir) : 0
        }
        const ws = resolveWin(
            dir === "delivery" ? "pwWinter" : "pwZomer",
            bal,
            timeStep,
        )
        const ds = peakDayStart(bal, timeStep, dir)
        if (ws == null || ds == null) {
            return 0
        }
        // ROUND, not floor. The peak DAY is a calendar day (peakDayStart snaps to midnight) while the week slice
        // starts wherever the peak week's own scan put it, so the peak day almost never lines up with one of the
        // slice's seven days — here it landed 2.98 days in. Flooring took day 2, which overlaps the real peak day
        // by half an hour; rounding takes day 3, which overlaps it by 23.5. Invisible while the axis said
        // "00:00..24:00"; the dates on it now name the day out loud, so it has to be the right one.
        return Math.max(0, Math.min(6, Math.round((ds - ws.from) / perDay)))
    })
    const profIsDay = $derived(profShape.day)
    /**
     * WHERE IN THE YEAR THE DRAWN WEEK SLICE STARTS, in hours — what lets the peak-week and peak-day axes name
     * a real date instead of counting "ma..zo" or "d1..d7" from their own left edge.
     *
     * The slice itself carries no timestamp: `ResultsData.summerWeek` / `winterWeek` are bare arrays. But the
     * window IS knowable, and this file already knows it — `resolveWin` finds the peak week by scanning the
     * year balance with `peakWeekStartIndex`, which reproduces the engine's own getPeakWeekStart_h rule, and
     * that same number already decides which quarter-hours the key figures above are summed over. So the date
     * on the axis and the numbers beside it describe one and the same week, by construction.
     *
     * The four peak PERIODS come in pairs: a peak day is a day inside its own peak week (see profDayIdx), so
     * both members of a pair resolve to the same week and the day index does the rest.
     */
    const profWeekStartH = $derived.by<number>(() => {
        const w = profShape.week
            ? resolveWin(profShape.week, bal, timeStep, fixedWeeks)
            : null
        return w ? w.from * timeStep : 0
    })
    // Only electricity carries a time series in the payload (charts.ts R1 header: gas, fuel, heat and hydrogen
    // have year totals and month sums, nothing per quarter hour). The carrier is choosable on all three views,
    // so the two that cannot be drawn say so instead of borrowing the electricity curve.
    //
    // Unless the scope meters ONE carrier: then its series is in that carrier, and the question is whether the
    // selection stands on it. A heat node's balance is a heat series. The `?? 'ELECTRICITY'` is what keeps this
    // from changing anything at the three scopes that span carriers.
    const profHasSeries = $derived(
        sel.carrier === (data.scope?.carrier ?? "ELECTRICITY"),
    )
    // ---- the YEAR profile -----------------------------------------------------------------------------------
    // Consumptie/Productie over a year draws from the payload's ASSET-FLOW accumulators, which the engine
    // keeps over the whole run — not from `summerWeek`/`winterWeek`, which are only ever one week each. So
    // the year panels stack the devices rather than borrow a week.
    //
    // Only CONSUMPTIE/PRODUCTIE reaches this: `periodChoicesFor` gives the year to the two reading views and
    // leaves Live on week/day, and of those two reading views only this one draws the dem/sol panels at all
    // (Import/Export draws the balance panel, off yearBalance_kW, which already worked).
    const profIsYear = $derived(sel.period === "jaar")
    /** Do the two panels draw the YEAR profile rather than a week slice? */
    const profYearPanels = $derived(profIsYear && profPage === "consprod")
    const yearFlowsAvailable = $derived(hasYearFlows(data.assetFlows))
    /** Zoom only where the engine kept the full profile — see charts.ts yearFlowsZoomable. */
    const yearZoomable = $derived(
        yearFlowsAvailable && yearFlowsZoomable(data.assetFlows),
    )
    /** The year was asked for and there is no asset-flow series to answer it with. */
    const profYearGap = $derived(profYearPanels && !yearFlowsAvailable)
    let yearQuarterHours = $state(false)
    const canSwitchYearResolution = $derived(
        sel.chart === "profielen"
            && profIsYear
            && profHasSeries
            && (profPage === "consprod"
                ? yearZoomable && hasYearFlowsDaily(data.assetFlows)
                : profPage === "imexp"
                  && (data.yearBalanceDaily_kW?.length ?? 0) > 0),
    )
    const yearDaily = $derived(canSwitchYearResolution && !yearQuarterHours)
    const panelHeading = (label: string): string =>
        yearDaily ? `${label} · ${t("rc.prof.dailyAverages")}` : label
    $effect(() => {
        if (!canSwitchYearResolution && yearQuarterHours) {
            yearQuarterHours = false
        }
    })
    const windowWord = $derived.by<string>(() => {
        if (!sel.period) {
            return t("common.year").toLowerCase()
        }
        const o = PERIOD_OPTS[sel.period]
        return o ? t(o.labelKey).toLowerCase() : sel.period
    })

    const MONTHS_NL = $derived(monthsShort())
    // A sample index as a moment, so the sentence can name the stretch the time bar is showing.
    function stampAt(idx: number): string {
        const hour = idx * timeStep
        let d = Math.floor(hour / 24)
        const LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
        let m = 0
        while (m < 11 && d >= LEN[m]) {
            d -= LEN[m]
            m++
        }
        const hh = String(Math.floor(hour % 24)).padStart(2, "0")
        return `${d + 1} ${MONTHS_NL[m]} ${hh}:00`
    }
    const rangeWords = $derived.by<string>(() => {
        if (!chartRange || !winSel) {
            return ""
        }
        return `${stampAt(winSel.from)} – ${stampAt(winSel.from + winSel.samples)}`
    })

    const sliceMean = (
        arr: number[] | null | undefined,
        day: boolean,
        dayIdx: number,
    ): number => {
        let a = arr ?? []
        if (day) {
            const s = weekDaySlice(
                { production_kW: a, consumption_kW: a },
                dayIdx,
            )
            a = s.production_kW ?? []
        }
        if (!a.length) {
            return 0
        }
        return a.reduce((x, y) => x + y, 0) / a.length
    }
    const consMean = $derived(
        sliceMean(profWeek?.consumption_kW, profIsDay, profDayIdx),
    )
    const prodMean = $derived(
        sliceMean(profWeek?.production_kW, profIsDay, profDayIdx),
    )

    // ---- per-connection split (multi-GC selection) --------------------------------------------------------
    // A selection of several connections is drawn as ONE band: the engine builds an EnergyCoop over them and
    // the profile charts read its rapid-run data. That answers "what does this group do together" and hides
    // "who inside it does it" — which for a group that exists to be compared is the more interesting half. The
    // toggle swaps the same two charts for a stack of the members' own contributions.
    //
    // The members ride along on the payload (`ResultsData.members`, COOP scope only), read off the same
    // accumulators the coop's own slices come from, so the stack and the single band are one run's numbers.
    let splitByGc = $state(false)
    /**
     * Whether the toggle is offered at all. Two connections is the floor: a "stack" of one is the aggregate
     * with extra words. It is also only offered on the two views that draw the week slices — the net-balance
     * view draws the whole year, and the payload deliberately carries no per-member year series (see
     * RapidRunSerializer.memberSlices).
     */
    // NOT on the year panels: those already stack, by device, and stacking a stack has no reading. The two
    // breakdowns answer different questions and the period picks which one is on screen.
    const canSplitGc = $derived(
        (data.members?.length ?? 0) > 1
            && profHasSeries
            && !profYearGap
            && !profYearPanels
            && sel.chart === "profielen"
            && profPage === "consprod",
    )
    /**
     * The members, each with the week slice the period picked — the same summer/winter choice `profWeek` makes
     * for the aggregate, so the stack and the total always describe the same week.
     *
     * Labels are disambiguated here rather than on the server: two connections of one owner legitimately carry
     * the same name (a survey company with two meters is "Demo bedrijf C" twice), and a legend with two
     * identical rows is unreadable. Only the duplicates get their id appended, so the common case stays clean.
     */
    const profMembers = $derived.by<MemberSeries[]>(() => {
        const src = data.members ?? []
        const seen = new Map<string, number>()
        for (const m of src) {
            seen.set(m.label, (seen.get(m.label) ?? 0) + 1)
        }
        return src.map((m) => ({
            id: m.id,
            label:
                (seen.get(m.label) ?? 0) > 1 ? `${m.label} (${m.id})` : m.label,
            week: profShape.side === "summer" ? m.summerWeek : m.winterWeek,
        }))
    })
    const splitOn = $derived(canSplitGc && splitByGc)
    /**
     * Do the WEEK and DAY panels draw the per-device stack too?
     *
     * Same breakdown as the year profile, off the engine's own week accumulators. Three things can take it
     * away, in this order: the year view has its own stack; the per-connection split is the reader ASKING for a
     * different breakdown of the same panel and wins over the default; and a scope with no active asset flows,
     * in which case `hasWeekFlows` is false and the old aggregate curve stays.
     */
    const weekFlowsOn = $derived(
        !profYearPanels && !splitOn && hasWeekFlows(profWeek),
    )
    // A selection that stops being splittable must not leave the toggle latched on behind the reader's back:
    // the next multi-GC selection would then open split without them asking for it.
    $effect(() => {
        if (!canSplitGc && splitByGc) {
            splitByGc = false
        }
    })

    // ---- Totals ---------------------------------------------------------------------------------------------
    const totSpecs = $derived.by<BarSpec[]>(() => {
        if (sel.chart !== "aansluitingen") {
            return []
        }
        if (sel.carrier === "ELECTRICITY" && sel.period !== "jaar") {
            return windowBars(netStats(bal, timeStep, winSel, maskSel))
        }
        if (sel.carrier === "HEAT" || sel.carrier === "ALL") {
            return carrierBars(data.sankey, sel.carrier as TotalsCarrier)
        }
        return sel.view === "apparaten"
            ? deviceBars(data.assetFlows)
            : selfconsBars(data.sankey)
    })
    const totMax = $derived(Math.max(1e-9, ...totSpecs.map((b) => b.total_MWh)))
    const totWindowStats = $derived(
        sel.chart === "aansluitingen" && sel.period !== "jaar"
            ? netStats(bal, timeStep, winSel, maskSel)
            : null,
    )
    function totUnit(maxMwh: number): { div: number; unit: string } {
        return maxMwh >= 1000
            ? { div: 1000, unit: "GWh" }
            : { div: 1, unit: "MWh" }
    }
    const totU = $derived(totUnit(totMax))

    // ---- Grid -----------------------------------------------------------------------------------------------
    const gridPeriod = $derived(
        sel.chart === "netbelasting" ? (sel.period ?? "jaar") : "jaar",
    )
    const gridMode = $derived<NetLoadMode>(
        gridPeriod === "weekweekend" ? "week" : (gridPeriod as NetLoadMode),
    )
    const gridCurves = $derived(
        sel.chart === "netbelasting"
            ? gridCurveRows(data.netLoad, gridPeriod)
            : [],
    )
    const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
    const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
    const capDelKnown = $derived(data.netLoad?.deliveryCapacityKnown ?? false)
    const capFeedKnown = $derived(data.netLoad?.feedinCapacityKnown ?? false)
    const gridOver = $derived.by<{ del: number; feed: number }>(() => {
        if (sel.chart !== "netbelasting") {
            return { del: 0, feed: 0 }
        }
        let del = 0,
            feed = 0
        for (const m of gridMasksFor(gridPeriod, timeStep)) {
            const w =
                "win" in m && m.win ? resolveWin(m.win, bal, timeStep) : null
            const o = hoursOverLimits(
                bal,
                timeStep,
                capDel,
                capFeed,
                w,
                "keep" in m ? m.keep : null,
            )
            del += o.overDel_h
            feed += o.overFeed_h
        }
        return { del, feed }
    })
    const gridPeakDel = $derived(
        Math.max(0, ...gridCurves.map((c) => c.peakDelivery_kW)),
    )
    const gridPeakFeed = $derived(
        Math.max(0, ...gridCurves.map((c) => c.peakFeedin_kW)),
    )
    const hDec = (v: number): string =>
        v >= 10 || v <= 0 ? fmtMWh(v) : fmt1f(v)
    let heatScale = $state<HeatScaleId>("max")

    // The two pointer tools, on the two Profielen views that draw a curve over time.
    let pointerMode = $state<"read" | "zoom" | "pan">("read")
    // The zoomed x range lives here, not in the chart, so the two panels of Consumptie/Productie show the same
    // stretch. Any change of what is being drawn drops it — a range from last week's curve means nothing here.
    let xWindow = $state<{ min: number; max: number } | null>(null)
    $effect(() => {
        void sel.chart
        void sel.view
        void sel.page
        void sel.carrier
        void sel.period
        void data
        xWindow = null
    })
    // The read/zoom/pan tools follow the picture in front of them. On the YEAR profile that means they follow
    // `storeTotalAssetFlows`: a stack of daily averages has no finer picture to zoom into, so the tools are not
    // offered rather than offered and inert.
    const hasPointerTools = $derived(
        sel.chart === "profielen"
            && (profPage === "imexp" || profPage === "consprod")
            && profHasSeries
            && !profYearGap
            && (!profYearPanels || yearZoomable),
    )

    // ---- Flows ----------------------------------------------------------------------------------------------
    const flowRows = $derived(
        sel.chart === "sankey" ? flowLegendRows(data.sankey) : [],
    )

    // ---- Batteries / balans / co2 / costs ------------------------------------------------------------------
    const batMode = $derived<BatteryMode>(
        sel.period === "pwZomer" || sel.period === "wZomer"
            ? "zomer"
            : sel.period === "pwWinter" || sel.period === "wWinter"
              ? "winter"
              : "jaar",
    )
    const batCycles = $derived.by<number | null | undefined>(() => {
        const b = data.batteries
        if (!b) {
            return null
        }
        return batMode === "jaar"
            ? b.cyclesTotal
            : batMode === "zomer"
              ? b.cyclesSummerWeek
              : b.cyclesWinterWeek
    })
    const co2Effective = $derived<string>(
        sel.carrier
            && (sel.carrier === "Totaal" || co2Carriers.includes(sel.carrier))
            ? sel.carrier
            : "ELECTRICITY",
    )
    const co2CarrierLabel = $derived(
        co2Effective === "Totaal"
            ? t("common.allCarriers")
            : ecName(co2Effective),
    )
    const ecEffective = $derived<string>(
        sel.carrier
            && (sel.carrier === "Totaal" || ecCarriers.includes(sel.carrier))
            ? sel.carrier
            : "ELECTRICITY",
    )
    let capexConfigOpen = $state(false)
    let capexIncluded = $state<string[]>(defaultIncludedAssets())
    let assetSel = $state<string>("Totaal")
    const capexServed = $derived<string[]>(
        servedAssetKeys(data.costs?.capexOpex?.assets),
    )
    const assetTypes = $derived<string[]>(
        includedAssetTypes(data.costs?.capexOpex?.assets, capexIncluded),
    )
    const capexFiltered = $derived(
        filterCapexOpex(data.costs?.capexOpex, capexIncluded),
    )
    const assetEffective = $derived<string>(
        assetSel === "Totaal" || assetTypes.includes(assetSel)
            ? assetSel
            : "Totaal",
    )

    // The two GRIDCONNECTION-scope cost charts. No fetch of their own any more: at connection scope the
    // payload already carries them, because the whole column is one read per scope. When the scope cannot
    // produce them the `scope` block says so and the chart row strikes them through, so reaching this code
    // with a null block means "connection selected, but the engine served no costs" — an honest empty state.
    const gcCosts = $derived<CostsData | null>(data.costs ?? null)

    // ---- exports (CSV; the PNG lives on every chart via ChartPanel) ------------------------------------------
    const scenarioStem = $derived(
        (scenarioName || "export")
            .replace(/[^\w.-]+/g, "-")
            .replace(/^-+|-+$/g, ""),
    )
    function downloadBlobCsv(rows: string, name: string): void {
        const BOM = String.fromCharCode(0xfeff)
        const blob = new Blob([BOM + rows], { type: "text/csv;charset=utf-8" })
        const url = URL.createObjectURL(blob)
        const a = document.createElement("a")
        a.href = url
        a.download = name
        document.body.appendChild(a)
        a.click()
        a.remove()
        URL.revokeObjectURL(url)
    }
    function csvNum(v: number, decimals = 6): string {
        if (v == null || !isFinite(v)) {
            return ""
        }
        return String(Math.round(v * 10 ** decimals) / 10 ** decimals)
    }
    function exportQuarterHourCsv(): void {
        const src = data.yearBalance_kW || []
        const step = timeStep
        const lines = new Array<string>(src.length)
        for (let i = 0; i < src.length; i++) {
            lines[i] =
                `${csvNum(i * step)},${csvNum(src[i])},${src[i] < 0 ? "teruglevering" : "afname"}`
        }
        downloadBlobCsv(
            "uur_van_jaar,netto_kW,richting\r\n" + lines.join("\r\n"),
            `lux-kwartierwaarden-balans-${scenarioStem}.csv`,
        )
    }
    function exportGcCsv(): void {
        const cols: ReadonlyArray<[string, string]> = [
            ["id", t("common.connection")],
            ["scope", t("results.gc.col.type")],
            ["produced_MWh", t("results.gc.col.productionMWh")],
            ["consumed_MWh", t("results.gc.col.consumptionMWh")],
            ["import_MWh", t("results.gc.col.importMWh")],
            ["export_MWh", t("results.gc.col.exportMWh")],
            ["peakFeedin_kW", t("results.gc.col.peakFeedinKW")],
            ["peakDelivery_kW", t("results.gc.col.peakDeliveryKW")],
        ]
        const esc = (v: unknown): string => {
            if (v == null) {
                return ""
            }
            const s = String(v)
            return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
        }
        const header = cols.map((c) => c[1]).join(",")
        const body = (data.gridConnections ?? [])
            .map((r) => cols.map((c) => esc(r[c[0]])).join(","))
            .join("\r\n")
        downloadBlobCsv(
            header + "\r\n" + body,
            `lux-aansluitingen-${scenarioStem}.csv`,
        )
    }
    const csvAction = $derived.by<{ run: () => void; title: string } | null>(
        () => {
            // Totals exports the connection table — which only the area HAS. A single connection or a building total
            // is not a table of connections, so at those scopes the same button exports what that scope does have:
            // its own quarter-hour balance. The chart itself is unaffected; it draws from `sankey`, which every
            // scope carries. (See CHART_NEEDS in results.ts for why Totals is the one chart the scope veto skips.)
            if (sel.chart === "aansluitingen") {
                return isAreaScope
                    ? { run: exportGcCsv, title: t("results.export.tableCsv") }
                    : {
                          run: exportQuarterHourCsv,
                          title: t("results.export.quarterCsv"),
                      }
            }
            if (
                sel.chart === "balans"
                || (sel.chart === "profielen" && profPage === "imexp")
            ) {
                return {
                    run: exportQuarterHourCsv,
                    title: t("results.export.quarterCsv"),
                }
            }
            return null
        },
    )

    // ---- key figures ------------------------------------------------------------------------------------------
    // `featured` marks the two to four figures that ARE the chart; `KeyFigures` gives those a card at the top
    // of the view and folds the rest away (issue #218). The mark is set here, per chart, because the choice is
    // editorial — which number a reader of THIS picture should not have to look for — and only these branches
    // know what the rows mean.
    const kfRows = $derived.by<KeyFigureRow[]>(() => {
        const c = sel.chart
        if (c === "profielen") {
            if (!profHasSeries || profYearGap) {
                return []
            }
            // NEITHER READING OF PROFIELEN PRINTS KENGETALLEN (Auke).
            //
            // Consumptie/Productie lost its four in #218: verbruik, productie, zelfconsumptie and zelfvoorziening
            // are figures about the whole model rather than about these two week pictures.
            //
            // Import/Export loses its four here for the opposite reason — not too broad but too close. Geimporteerd,
            // geexporteerd and the two peaks are the net line the panel below draws, read off as totals, and the
            // legend under that line already names import and export. The picture says it.
            return []
        }
        if (c === "netbelasting" && sel.view === "duurkromme") {
            const rows: KeyFigureRow[] = [
                {
                    label: t("common.peakOfftake"),
                    value: fmt1(gridPeakDel),
                    unit: "kW",
                    featured: true,
                },
                {
                    label: t("common.peakFeedin"),
                    value: fmt1(gridPeakFeed),
                    unit: "kW",
                    featured: true,
                },
            ]
            if (gridCurves.length > 1) {
                for (const cv of gridCurves) {
                    rows.push({
                        label: tf("rc.grid.curvePeakOfftake", {
                            curve: cv.label,
                        }),
                        value: fmt1(cv.peakDelivery_kW),
                        unit: "kW",
                    })
                    rows.push({
                        label: tf("rc.grid.curvePeakFeedin", {
                            curve: cv.label,
                        }),
                        value: fmt1(cv.peakFeedin_kW),
                        unit: "kW",
                    })
                }
            }
            // The six limit rows are PAIRED and emitted pair by pair: the block is a two-column grid that fills
            // by row, so this puts afname in the left column and teruglevering in the right one, on every period.
            const est = (known: boolean): string =>
                known ? "" : ` (${t("common.estimated")})`
            const hasDel = capDel != null && capDel > 0
            const hasFeed = capFeed != null && capFeed > 0
            if (hasDel) {
                rows.push({
                    label: t("rc.grid.importLimit") + est(capDelKnown),
                    value: fmt1(capDel),
                    unit: "kW",
                })
            }
            if (hasFeed) {
                rows.push({
                    label: t("rc.grid.exportLimit") + est(capFeedKnown),
                    value: fmt1(capFeed),
                    unit: "kW",
                })
            }
            if (hasDel) {
                rows.push({
                    label: t("rc.grid.importLimitUsed"),
                    value: fmt1((gridPeakDel / capDel) * 100),
                    unit: "%",
                })
            }
            if (hasFeed) {
                rows.push({
                    label: t("rc.grid.exportLimitUsed"),
                    value: fmt1((gridPeakFeed / capFeed) * 100),
                    unit: "%",
                })
            }
            if (hasDel) {
                rows.push({
                    label: t("rc.grid.timeOverImport"),
                    value: hDec(gridOver.del),
                    unit: t("chart.ldc.hourSuffix"),
                })
            }
            if (hasFeed) {
                rows.push({
                    label: t("rc.grid.timeOverExport"),
                    value: hDec(gridOver.feed),
                    unit: t("chart.ldc.hourSuffix"),
                })
            }
            return rows
        }
        if (
            c === "batteries"
            && data.batteries
            && (data.batteries.capacity_MWh ?? 0) > 0
        ) {
            const cap = batteryCapacityText(data.batteries.capacity_MWh)
            return [
                {
                    label: t("results.bat.capacity"),
                    value: cap.value,
                    unit: cap.unit,
                    featured: true,
                },
                {
                    label: t("results.bat.cycles"),
                    value: fmt1f(batCycles),
                    featured: true,
                },
                {
                    label: t("common.lifetime"),
                    value: fmt2f(data.batteries.lifetime_yr),
                    unit: t("results.unit.year"),
                    featured: true,
                },
            ]
        }
        if (c === "gto" && data.gto) {
            const sv = gtoSaving(data.gto)
            return [
                {
                    label: t("results.gto.delivery"),
                    value: fmt1f(data.gto.gtoDelivery_kW),
                    unit: "kW",
                    featured: true,
                },
                {
                    label: t("chart.gto.sumIndividual"),
                    value: fmt1f(data.gto.peakIndividualDelivery_kW),
                    unit: "kW",
                    featured: true,
                },
                {
                    label: t("chart.gto.coincidentPeak"),
                    value: fmt1f(data.gto.peakCollectiveDelivery_kW),
                    unit: "kW",
                    featured: true,
                },
                {
                    label: t("results.gto.saving"),
                    value: fmt1f(sv.kW),
                    unit: "kW",
                    delta: tf("results.gto.savingContext", {
                        pct: fmt1f(sv.pct),
                    }),
                    featured: true,
                },
            ]
        }
        if (c === "co2" && co2Carriers.length > 0) {
            const kilograms = co2TotalKg(data.co2, co2Effective)
            return [
                {
                    label: t("results.co2.kpiLabel"),
                    value: fmt2f(kilograms / 1000),
                    unit: "ton",
                    featured: true,
                },
            ]
        }
        if (
            c === "energyCosts"
            && ecCarriers.length > 0
            && data.costs?.energy
        ) {
            const tot = energyCostsTotals(data.costs.energy, ecEffective)
            return [
                {
                    label: t("results.costs.importCosts"),
                    value: fmtEur(tot.imp),
                    featured: true,
                },
                {
                    label: t("results.costs.exportRevenue"),
                    value: fmtEur(tot.exp),
                    featured: true,
                },
                {
                    label: t("results.costs.netEnergy"),
                    value: fmtEur(tot.net),
                    featured: true,
                },
            ]
        }
        if (c === "capexOpex" && capexServed.length > 0) {
            const co = capexOpexKpis(capexFiltered, assetEffective)
            return [
                {
                    label: t("results.capex.lifetime"),
                    value: fmt2f(co.lifetime_yr),
                    unit: t("results.unit.year"),
                    featured: true,
                },
                {
                    label: "CAPEX",
                    value: fmtEur(co.capex_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: "OPEX",
                    value: fmtEur(co.opex_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: "CAPEX & OPEX",
                    value: fmtEur(co.combined_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
            ]
        }
        if (c === "connectionCosts" && gcCosts?.connection) {
            // The cards are the total and the two parts that MOVE with what the connection does — transport and
            // the monthly peak charge. The physical connection and the fixed contract are tariff, the same every
            // year whatever is simulated, so they read as the breakdown they are and go behind the fold.
            const cc = gcCosts.connection
            return [
                {
                    label: t("results.conn.physical"),
                    value: fmtEur(cc.physical_eurpyr),
                    unit: t("results.unit.perYear"),
                },
                {
                    label: t("results.conn.fixedContract"),
                    value: fmtEur(cc.contract_eurpyr),
                    unit: t("results.unit.perYear"),
                },
                {
                    label: t("results.conn.transport"),
                    value: fmtEur(cc.transport_eur),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: t("results.conn.monthlyPeaks"),
                    value: fmtEur(cc.peak_eur),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: t("common.total"),
                    value: fmtEur(cc.total_eur),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
            ]
        }
        if (c === "totalCosts" && gcCosts?.total) {
            const tc = gcCosts.total
            return [
                {
                    label: t("chart.totalCosts.energy"),
                    value: fmtEur(tc.energy_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: t("common.gridConnectionCosts"),
                    value: fmtEur(tc.connection_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: "CAPEX & OPEX",
                    value: fmtEur(tc.capexOpex_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
                {
                    label: t("common.totalCosts"),
                    value: fmtEur(tc.total_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                },
            ]
        }
        return []
    })
    // ---- legend rows ------------------------------------------------------------------------------------------
    /**
     * `toggle` is the name of the ECharts series this row switches on and off; a row without one is a reading,
     * not a control, and stays plain text. The Sankey's rows are the case that keeps it honest: they name FLOWS
     * inside a single series, so hiding one would change the totals the other rows print rather than take a
     * curve off a chart, and they are deliberately not clickable.
     */
    interface LegRow {
        label: string
        colorVar?: string
        cls?: string
        value?: string
        share?: string
        toggle?: string
        lap?: number
    }
    /**
     * EVERY LEGEND BELONGS TO ONE PANEL, and is drawn directly under it — never as one flat list under the
     * last chart in the column, which would put a swatch several panels away from the picture it names.
     * The rows are grouped by the panel key they name (`dem`, `sol`, `net`, `grid`,
     * `flow` — the same keys `chartH` and `PANEL_SERIES` use), and the `legendFor` snippet renders each group
     * right beneath its own chart. `legendRows` below flattens them again for the search index, which has no
     * panels and only wants the names.
     */
    const legendGroups = $derived.by<Record<string, LegRow[]>>(() => {
        const c = sel.chart
        const g: Record<string, LegRow[]> = {}
        if (c === "profielen") {
            if (!profHasSeries || profYearGap) {
                return g
            }
            if (profPage !== "imexp") {
                if (profYearPanels || weekFlowsOn) {
                    // A device stack names its DEVICES in the serializer's own (enum-ordinal) order — the same order the
                    // stack is built in, so a row's swatch is the band it names. Demand and supply are two charts, never
                    // one stack, so each side is its own group. The year and the week draw the same categories from
                    // different accumulators, so one branch serves both.
                    for (const kind of ["consumption", "production"] as const) {
                        const picked = profYearPanels
                            ? yearFlowSeries(data.assetFlows, kind)
                            : weekFlowSeries(profWeek, kind)
                        g[kind === "consumption" ? "dem" : "sol"] = picked.map(
                            (f) => ({
                                label: assetFlowLabel(f.category as string),
                                // The DEVICE's own token, not a slot — so the swatch matches the band whichever categories
                                // this model happens to have, and there is no lap to hatch: the colours never cycle.
                                colorVar: assetFlowColorVar(f.category),
                                toggle: assetFlowLabel(f.category as string),
                            }),
                        )
                    }
                } else if (splitOn) {
                    // One row per connection, in SELECTION order — the same order the stack and the palette use, so a
                    // row's swatch is the band directly above it. `lap` repeats the chart's dash cue on the swatch once
                    // the ten hues wrap, which is the only thing keeping member 1 and member 11 apart.
                    //
                    // BOTH panels draw the same members, so both carry the same rows. Printing the list twice is the
                    // price of the rule above: a legend that names the picture over it has to be under each picture.
                    const rows: LegRow[] = profMembers.map((m, i) => ({
                        label: m.label,
                        colorVar: `--dv-gc-${(i % 10) + 1}`,
                        lap: Math.floor(i / 10),
                        toggle: seriesName.member(m.id),
                    }))
                    g.dem = rows
                    g.sol = rows
                } else {
                    g.dem = [
                        {
                            label: t("common.consumption"),
                            colorVar: "--dv-cat-4",
                            toggle: seriesName.consumption(),
                        },
                    ]
                    g.sol = [
                        {
                            label: t("common.production"),
                            colorVar: "--dv-cat-1",
                            toggle: seriesName.production(),
                        },
                    ]
                }
            }
            if (profPage !== "consprod") {
                // The row's WORDING and the series' NAME are two different things and stay that way: the reader sees
                // "Geïmporteerd", the chart calls that series "afname". The row carries both.
                g.net = [
                    {
                        label: t("rc.kf.imported"),
                        cls: "rc-mark--tlimp",
                        toggle: seriesName.offtake(),
                    },
                    {
                        label: t("rc.kf.exported"),
                        cls: "rc-mark--tlexp",
                        toggle: seriesName.feedin(),
                    },
                    // The net line's mark is a solid rule, not a filled square, because that's what it is on the
                    // chart (charts.ts netLineSeries) — a line over two fills.
                    {
                        label: t("results.prof.carrier.net"),
                        cls: "rc-mark--line",
                        colorVar: "--dv-net",
                        toggle: seriesName.net(),
                    },
                ]
            }
            return g
        }
        if (c === "netbelasting" && sel.view === "duurkromme") {
            // Names only: every number here is printed under Kengetallen at the top of the view, and
            // twice-printed arithmetic is copy nobody checks against the curve.
            const rows: LegRow[] = gridCurves.map((cv) => ({
                label: cv.label,
                colorVar: cv.colorVar,
                toggle: seriesName.ldc(cv.key),
            }))
            if (capDel != null && capDel > 0) {
                rows.push({
                    label: seriesName.capDelivery(capDelKnown),
                    cls: "rc-mark--dash",
                    toggle: seriesName.capDelivery(capDelKnown),
                })
            }
            if (capFeed != null && capFeed > 0) {
                rows.push({
                    label: seriesName.capFeedin(capFeedKnown),
                    cls: "rc-mark--dash",
                    toggle: seriesName.capFeedin(capFeedKnown),
                })
            }
            g.grid = rows
            return g
        }
        if (c === "sankey") {
            // Only the absolute number — the percentage column is off. `FlowRow.sharePct` is still computed in
            // resultsData.ts but read by nothing here; cheaper to leave it than to reshape the data model for a
            // column that could come back.
            g.flow = flowRows.map((r) => ({
                label: r.label,
                colorVar: r.colorVar,
                value: `${fmtMWh(r.mwh)} MWh`,
            }))
            return g
        }
        if (c === "co2" && co2Effective === "Totaal") {
            const allCarriersKg = co2TotalKg(data.co2, "Totaal")
            g.co2 = (data.co2?.carriers ?? []).map((carrier) => {
                const name = ecName(carrier.carrier ?? "?")
                const carrierKg = carrier.total_kg ?? 0
                return {
                    label: name,
                    colorVar: co2CarrierColorVar(carrier.carrier ?? ""),
                    toggle: name,
                    value: `${fmt2f(carrierKg / 1000)} ton`,
                    share:
                        allCarriersKg > 0
                            ? `${fmt1((carrierKg / allCarriersKg) * 100)} %`
                            : "",
                }
            })
            return g
        }
        return g
    })
    /** Every row once, panels flattened away — the search index lists names, not places. */
    const legendRows = $derived.by<LegRow[]>(() => {
        const seen = new Set<string>()
        return Object.values(legendGroups)
            .flat()
            .filter((r) =>
                seen.has(r.label) ? false : (seen.add(r.label), true),
            )
    })

    // ---- what the legend has switched off ----------------------------------------------------------------------
    // A click on a legend row hides the series it names. The names live in `charts.ts seriesName`, ChartPanel
    // turns this list into ECharts' `legend.selected`, and no builder had to learn about any of it.
    let hiddenSeries = $state<string[]>([])
    const isOff = (name: string): boolean => hiddenSeries.includes(name)
    function toggleSeries(name: string): void {
        hiddenSeries = isOff(name)
            ? hiddenSeries.filter((n) => n !== name)
            : [...hiddenSeries, name]
    }
    /**
     * Which series each PROFILE panel draws. Profielen is the one chart that spreads its legend over more than
     * one panel — "Verbruik" is a whole panel of its own, not a curve inside the panel below it — so this
     * list is also what says whether a panel EXISTS at all: no names, nothing for this run to draw there.
     */
    // Split view: both week panels draw the SAME set of member series, so switching one connection off thins
    // both stacks rather than emptying either of them.
    const yearFlowNames = (kind: "consumption" | "production"): string[] =>
        yearFlowSeries(data.assetFlows, kind).map((f) =>
            assetFlowLabel(f.category as string),
        )
    const weekFlowNames = (kind: "consumption" | "production"): string[] =>
        weekFlowSeries(profWeek, kind).map((f) =>
            assetFlowLabel(f.category as string),
        )
    const PANEL_SERIES: Readonly<Record<string, readonly string[]>> = $derived({
        dem: profYearPanels
            ? yearFlowNames("consumption")
            : splitOn
              ? profMembers.map((m) => seriesName.member(m.id))
              : weekFlowsOn
                ? weekFlowNames("consumption")
                : [seriesName.consumption()],
        sol: profYearPanels
            ? yearFlowNames("production")
            : splitOn
              ? profMembers.map((m) => seriesName.member(m.id))
              : weekFlowsOn
                ? weekFlowNames("production")
                : [seriesName.production()],
        net: [seriesName.feedin(), seriesName.offtake(), seriesName.net()],
    })
    /**
     * IS THERE A PANEL HERE — not "is anything in it switched on".
     *
     * Switching off the last legend row used to take the panel down with it, and since every legend is drawn
     * inside its own panel, the legend went with it. That left the reader no row to click back on: the only
     * way out was to change chart, view or period, and nothing on screen said so. A panel therefore stays for
     * as long as it HAS series — empty frame, axes and legend and all — and ChartPanel takes the curves out
     * through `legend.selected`, which is something the reader can undo.
     *
     * AN EMPTY LIST IS STILL NO PANEL. That one is not a reader's choice but this run's answer: a year profile
     * for a model with no production devices has nothing to put in the supply panel, and an empty frame there
     * would be inventing a picture rather than emptying one.
     */
    const panelHas = (key: string): boolean =>
        (PANEL_SERIES[key] ?? []).length > 0

    // One y-axis for consumption and production, or each its own. By default each panel scales to its own
    // maximum, which reads the SHAPE of each half most sharply, but says nothing about their ratio relative
    // to each other — two equally tall peaks can represent very different numbers. Locked, both panels get
    // 0..the same maximum, so the smaller half is visibly smaller. Neither reading is "correct"; it's a
    // toggle, off by default.
    let yLock = $state(false)
    /** Only lockable when there really are two panels to line up. */
    const canLockY = $derived(
        sel.chart === "profielen"
            && profPage === "consprod"
            && panelHas("dem")
            && panelHas("sol"),
    )
    // If a change takes one of the panels away (legend off, chart switched), the lock must not stay on:
    // otherwise the pair would come back locked next time with nobody having asked for it.
    $effect(() => {
        if (!canLockY && yLock) {
            yLock = false
        }
    })

    /**
     * One profile panel's option — the chain the two panels below already used, now in one place so
     * consumption and production are guaranteed to build through the same branch. `bar` only matters on the
     * year chart, where the production half carries the time bar and consumption follows its window.
     */
    // `xWindow` is the pair's shared zoom, in the chart's own x units, so the week and day axes step down to
    // the clock on a drag exactly as the year axis does. The year branch reads `chartRange` instead: its
    // window comes from the time bar under the supply panel, not from a pinned axis.
    function profOption(
        kind: "consumption" | "production",
    ): Record<string, unknown> {
        if (profYearPanels) {
            return yearFlowsOption(
                data.assetFlows,
                kind,
                chartRange,
                kind === "production",
                yearDaily,
            )
        }
        const w0 = profWeekStartH
        if (splitOn) {
            return profIsDay
                ? dayMembersOption(profMembers, profDayIdx, kind, w0, xWindow)
                : weekMembersOption(profMembers, kind, w0, xWindow)
        }
        if (weekFlowsOn) {
            return profIsDay
                ? dayFlowsOption(profWeek, profDayIdx, kind, w0, xWindow)
                : weekFlowsOption(profWeek, kind, w0, xWindow)
        }
        return profIsDay
            ? daySeriesOption(profWeek, profDayIdx, kind, w0, xWindow)
            : weekSeriesOption(profWeek, kind, w0, xWindow)
    }

    /**
     * The highest point an option actually DRAWS — not the highest series value: these panels stack (per
     * device or per connection), so the visible top is the SUM per x, not the tallest single band. Series
     * without a `stack` count on their own. All profile series here are >= 0 (the stacking builders take
     * `Math.abs`), so the bottom is always 0 and only the top needs computing.
     */
    function optionTop(o: Record<string, unknown> | null | undefined): number {
        const series =
            (o as { series?: Array<Record<string, unknown>> } | null)?.series
            ?? []
        let top = 0
        const stacks = new Map<string, Map<number, number>>()
        for (const s of series) {
            const stack = typeof s.stack === "string" ? s.stack : null
            for (const p of (s.data as Array<[number, number] | number>)
                ?? []) {
                const x = Array.isArray(p) ? p[0] : 0
                const v = Array.isArray(p) ? p[1] : p
                if (!Number.isFinite(v)) {
                    continue
                }
                if (stack == null) {
                    if (v > top) {
                        top = v
                    }
                    continue
                }
                let m = stacks.get(stack)
                if (!m) {
                    m = new Map()
                    stacks.set(stack, m)
                }
                const sum = (m.get(x) ?? 0) + v
                m.set(x, sum)
                if (sum > top) {
                    top = sum
                }
            }
        }
        return top
    }

    /**
     * A round number above `v`, from the same family ECharts itself picks from (1 / 2 / 2.5 / 5 / 10 times
     * a power of ten). Setting `max: top` directly would produce tick labels like "287 kW"; this keeps the
     * axis readable and gives the peak a little headroom.
     */
    function niceTop(v: number): number | null {
        if (!(v > 0) || !Number.isFinite(v)) {
            return null
        }
        const pow = 10 ** Math.floor(Math.log10(v))
        const n = v / pow
        const step = n <= 1 ? 1 : n <= 2 ? 2 : n <= 2.5 ? 2.5 : n <= 5 ? 5 : 10
        return step * pow
    }

    /**
     * The two profile options as the panels draw them. Both are built here exactly once (the panels get the
     * result, not the builder), and when the lock is on, both get the same 0..max.
     */
    const profPair = $derived.by(() => {
        if (sel.chart !== "profielen" || profPage !== "consprod") {
            return null
        }
        const dem = panelHas("dem") ? profOption("consumption") : null
        const sol = panelHas("sol") ? profOption("production") : null
        if (yLock && dem && sol) {
            const max = niceTop(Math.max(optionTop(dem), optionTop(sol)))
            if (max != null) {
                for (const o of [dem, sol]) {
                    o.yAxis = {
                        ...(o.yAxis as Record<string, unknown>),
                        min: 0,
                        max,
                    }
                }
            }
        }
        return { dem, sol }
    })
    // Another chart draws other series, so a switch left standing would hide something the reader never chose to
    // hide. The toggles belong to the picture in front of them and are dropped when it is replaced.
    $effect(() => {
        void sel.chart
        void sel.view
        void sel.page
        void sel.carrier
        void splitOn
        hiddenSeries = []
    })

    // ---- the sentence, which is now the chart's sub-line ------------------------------------------------------
    //
    // Issue #154: the "Toont: … / Voorbeeld: …" paragraph under the bar is gone. It said, in a band of its own,
    // exactly what the grey line under the chart title was there to say — and the two disagreed, because the
    // sub-line only ever carried the mode and the view. So the sentence MOVED into that sub-line, minus its two
    // lead words: `Toont:` and `Voorbeeld:` are not information, they are a label on a box that no longer
    // exists. What is left of the preview state is carried the way the rest of this column carries state — by
    // how it is drawn (`data-preview`), not by a word.
    //
    // The tokens are plain text here rather than the doors they were on the band. A door in the results header
    // opened a panel one line above it; a door in the chart's own sub-line would open a panel a whole card away,
    // and Weergave — one of the five — no longer has a cell to open at all (see DIM_ORDER). The bar above is the
    // way in, and it is the one way in.
    const SHORT_KEY: Readonly<Record<string, LabelKey>> = {
        consprod: "rc.short.consprod",
        imexp: "rc.short.imexp",
        pwWinter: "rc.short.peakWeekOfftake",
        pwZomer: "rc.short.peakWeekFeedin",
        pdWinter: "rc.short.peakDayOfftake",
        pdZomer: "rc.short.peakDayFeedin",
    }
    // One size smaller than the band it came from: this is a sub-line under a title now, not a paragraph of its
    // own. Same ladder, same last rung — when even the smallest size still wraps past two lines, the six long
    // names fall back to their short forms.
    const SENT_STEPS = [
        { px: 12, short: false },
        { px: 11.5, short: false },
        { px: 11, short: false },
        { px: 11, short: true },
    ] as const
    let sentStep = $state(0)
    let sentEl = $state<HTMLElement | undefined>(undefined)
    interface SentTok {
        dim: Dim | null
        text: string
        sep?: string
    }
    const sentToks = $derived.by<SentTok[]>(() => {
        const short =
            SENT_STEPS[Math.min(sentStep, SENT_STEPS.length - 1)].short
        const word = (id: string | null, label: string): string =>
            short && id && SHORT_KEY[id] ? t(SHORT_KEY[id]) : label
        const toks: SentTok[] = []
        // The line names the View button the reader pressed, both halves of it, joined the same way the
        // button itself does: "… · Full Simulation - Import/Export, electricity, year". Since one button now
        // carries both view and page, a sub-line that dropped either half would name something on no list.
        //
        // The page keeps its own token rather than being folded into the view's text, because only the token
        // machinery can shorten it: at the last rung of SENT_STEPS the six long names fall back to their
        // short forms, and "Imp/Exp" is how this line survives a narrow rail.
        if (cellHow("view", sel, ctx) !== "off" && sel.view) {
            toks.push({
                dim: "view",
                text: word(sel.view, cellValue("view", sel, ctx)),
                sep: " · ",
            })
        }
        if (sel.page) {
            toks.push({
                dim: null,
                text: word(sel.page, pageLabel(sel.page)),
                sep: sel.view ? " - " : " · ",
            })
        }
        if (cellHow("carrier", sel, ctx) !== "off" && sel.carrier) {
            toks.push({
                dim: "carrier",
                text: cellValue("carrier", sel, ctx).toLocaleLowerCase(),
                sep: ", ",
            })
        }
        if (cellHow("period", sel, ctx) !== "off" && sel.period) {
            toks.push({
                dim: "period",
                text: word(
                    sel.period,
                    cellValue("period", sel, ctx),
                ).toLocaleLowerCase(),
                sep: ", ",
            })
        }
        // A range dragged on the time bar is part of what you are looking at, so the line carries it too.
        if (chartRange && rangeWords) {
            toks.push({ dim: null, text: rangeWords, sep: ", " })
        }
        return toks
    })
    /** The whole line as one string — the sub-line's own `title` and spoken name. No lead word (issue #154). */
    const sentTitle = $derived(
        sentToks.map((x, i) => (i ? (x.sep ?? " ") : "") + x.text).join("")
            + ".",
    )
    $effect(() => {
        void sel
        void previewing
        void langState.current
        void panelW
        sentStep = 0
    })
    $effect(() => {
        void sentToks
        void sentStep
        const el = sentEl
        if (!el) {
            return
        }
        tick().then(() => {
            if (!el.isConnected || sentStep >= SENT_STEPS.length - 1) {
                return
            }
            const cs = getComputedStyle(el)
            let lh = parseFloat(cs.lineHeight)
            if (!lh || Number.isNaN(lh)) {
                lh = parseFloat(cs.fontSize) * 1.5
            }
            const tok = el.querySelector(".rc-tok")
            if (tok) {
                lh = Math.max(lh, tok.getBoundingClientRect().height)
            }
            const pad =
                (parseFloat(cs.paddingTop) || 0)
                + (parseFloat(cs.paddingBottom) || 0)
            if (el.scrollHeight - pad > lh * 2 + 1) {
                sentStep = Math.min(sentStep + 1, SENT_STEPS.length - 1)
            }
        })
    })

    // ---- aspect caps and the window fit ------------------------------------------------------------------------
    /** This card. The `dock` fit measures `outerEl` instead — everything above the card counts against it. */
    let cardEl = $state<HTMLDivElement | undefined>(undefined)
    const rootEl = $derived<HTMLElement | undefined>(
        fit === "dock" ? (outerEl ?? cardEl) : cardEl,
    )
    let resBodyEl = $state<HTMLDivElement | undefined>(undefined)
    let panelW = $state(392)
    let growF = $state(1)
    interface PanelSpec {
        key: string
        r: number
        cap: number
    }
    /**
     * The height budget of one VIEW, as a share of the panel width, split EQUALLY over its panels.
     *
     * Sibling panels that stack the SAME quantity on the SAME x axis are read against each other, so an
     * unequal frame misleads the eye: a bigger number drawn in a shorter box reads as the smaller one.
     * Panels here therefore never get an independent height — equal frames, equal reading. The panel that also
     * carries the time bar is drawn taller by the bar's room (`timeBarRoom`), so the graphs stay equal.
     *
     * The budget is kept per view (one number, not one per panel), so its panels can never drift apart
     * from each other again; only the split between siblings changes with how many panels are shown.
     */
    const evenSpec = (
        keys: readonly string[],
        budget: number,
        cap = 0.75,
    ): PanelSpec[] => keys.map((key) => ({ key, r: budget / keys.length, cap }))
    const growSpec = $derived.by<PanelSpec[]>(() => {
        if (sel.chart === "profielen") {
            // `.filter(panelHas)`: a panel this run has no series for is not drawn, so it must not claim height
            // either - otherwise the fit keeps room for it and the panels that ARE drawn stay smaller than the
            // rail allows. A panel whose rows are all switched OFF does keep its height: it is still on screen.
            // Live had a third budget of its own, for the three panels it used to stack at once. It has the same
            // two readings as Jaarsimulatie now — the pair, or the net line — so it has the same two budgets.
            if (profPage === "imexp") {
                return evenSpec(["net"].filter(panelHas), 0.425)
            }
            return evenSpec(["dem", "sol"].filter(panelHas), 0.525)
        }
        if (sel.chart === "netbelasting" && sel.view === "duurkromme") {
            return evenSpec(["grid"], 0.525)
        }
        if (sel.chart === "sankey") {
            return evenSpec(["flow"], 0.625, 1.0)
        }
        return []
    })
    const FIXED_R: Readonly<Record<string, number>> = {
        balans: 0.52,
        apparaten: 0.52,
        gto: 0.5,
        gelijktijdigheid: 0.45,
        co2: 0.5,
        energyCosts: 0.5,
        connectionCosts: 0.5,
        totalCosts: 0.55,
        batteries: 0.38,
        heatmap: 0.6,
    }
    // THE COLUMN FITS THE WINDOW; THE GRAPHS ARE WHAT GIVES.
    //
    // The window is the fixed thing, so a graph shrinks before a scrollbar appears — but never below 0.4 of
    // the panel's own width. `.panel-dock` is `overflow-y: auto` (App.svelte), so the column scrolls to
    // whatever that floor can't fit.
    //
    // Three numbers, in the order they give way:
    //   MIN_R_SANKEY          the Sankey's own floor. Honoured whenever honouring it still fits (`tight`).
    //                         It keeps a name of its own because it is a separate rule: lowering the
    //                         general floor must not quietly take the Sankey's minimum with it.
    //   the fit itself        `growF` can go below 1; solved so the panels take exactly the height the
    //                         rest of the column leaves.
    //   MIN_R                 the one that never yields, in the column and on a board alike. Past it the
    //                         column scrolls instead — see the note on `tight` below.
    const MIN_R = 0.4
    const MIN_R_SANKEY = 0.8
    /**
     * The rail cannot carry the soft floor, so that floor is off and the graphs are on the fit alone — down
     * to MIN_R, which never switches off. Only the Sankey's soft floor sits above MIN_R, so only the Sankey
     * is changed by this.
     *
     * Read this as the honest limit of "no scrolling": the graphs can only absorb what is left after
     * everything else in the column — the bar, the title, the sub-line, the tools, the panel headings, the
     * legends and the key figures. Measured on Profielen that furniture is ~360 px, so a rail shorter than
     * that plus two graphs at MIN_R (0.8 of the panel width) scrolls. Shrinking the furniture is a separate
     * question from making the graphs adjustable.
     */
    let tight = $state(false)
    /** The soft floor for the chart on screen — the Sankey is given whichever of the two is larger. */
    const softR = $derived(
        sel.chart === "sankey" ? Math.max(MIN_R, MIN_R_SANKEY) : MIN_R,
    )
    /**
     * EVERY panel the current chart draws, growable or fixed, in one list — so the fit can see all of them.
     *
     * `growSpec` covers the charts that stack several panels of one quantity; the rest draw a single panel
     * at a fixed ratio, and used to sit outside the fit entirely, which meant they could not shrink at all.
     * A fixed chart that ever draws TWO panels needs its own `growSpec` branch the way Profielen has one;
     * none does today.
     */
    const fitSpec = $derived.by<PanelSpec[]>(() => {
        if (growSpec.length) {
            return growSpec
        }
        const key = sel.view === "heatmap" ? "heatmap" : sel.chart
        const r = FIXED_R[key]
        return r ? [{ key, r, cap: 0.75 }] : []
    })
    function chartH(key: string): number {
        const spec = fitSpec.find((s) => s.key === key)
        const r = spec ? spec.r : (FIXED_R[key] ?? 0.5)
        const cap = spec ? spec.cap : 0.75
        // A card is the design's ratio on its own (capped) width — there is no rail to solve against, so no soft
        // floor either: `softR` exists to fill a rail, and a board has none. MIN_R still holds, on that same
        // capped width, so a card widened past CARD_W_CAP does not grow taller through its floor.
        if (fit !== "dock") {
            return Math.round(
                Math.min(panelW, CARD_W_CAP)
                    * Math.max(MIN_R, Math.min(cap, r)),
            )
        }
        const want = panelW * Math.min(cap, r * growF)
        // The soft floor, then the one that never moves.
        return Math.round(
            Math.max(
                panelW * MIN_R,
                tight ? want : Math.max(panelW * softR, want),
            ),
        )
    }
    let fitTimer = 0
    function scheduleFit(): void {
        clearTimeout(fitTimer)
        fitTimer = window.setTimeout(solveFit, 60)
    }
    /**
     * A CARD ON A BOARD HAS NOTHING TO FIT INTO, so it is fitted to its own width and nothing else.
     *
     * The column's fit exists because the WINDOW is the fixed thing there: the rail cannot scroll, so the
     * graphs give. On the portal's board the opposite holds — the board scrolls and the cards are as tall as
     * they need to be — so solving for a rail height would be solving for a number nobody set. `growF` stays
     * 1, `tight` stays off, and `chartH` lands on the design's own ratio, or on MIN_R where that is higher.
     *
     * The width it uses is capped: a card widened to two columns is a wider PICTURE, not a taller one, and
     * ratio alone would make a 1100 px card 460 px tall per panel.
     */
    const CARD_W_CAP = 620
    function solveFit(): void {
        const root = rootEl
        if (!root || !root.isConnected) {
            return
        }
        const body = resBodyEl
        const w = body?.clientWidth || root.clientWidth - 26
        if (w > 60 && Math.abs(w - panelW) > 1) {
            panelW = w
        }
        if (fit !== "dock") {
            growF = 1
            tight = false
            return
        }
        const dock = root.closest(".panel-dock") as HTMLElement | null
        const railH = dock
            ? dock.clientHeight
            : Math.max(
                  420,
                  window.innerHeight - root.getBoundingClientRect().top - 12,
              )
        const spec = fitSpec
        if (!spec.length) {
            growF = 1
            tight = false
            return
        }
        // Through chartH, so the floors above are part of the sum: measuring un-floored heights here would make
        // `nonChart` too big, `avail` too small, and the panels grow short of the rail they were fitted to.
        const cur = spec.reduce((a, s) => a + chartH(s.key), 0)
        // Everything in the column that is NOT a graph, by subtraction — so it stays right whatever the graphs
        // are currently drawn at, and cannot feed back into its own measurement.
        const nonChart = root.scrollHeight - cur
        const avail = railH - nonChart
        const baseSum = spec.reduce((a, s) => a + s.r * panelW, 0)
        // Can the rail still carry the design's floor? Decided here, off `avail` alone, so it does not depend on
        // what the graphs happen to be drawn at this frame and cannot oscillate.
        tight = spec.length * panelW * softR > avail
        let f = avail / Math.max(1, baseSum)
        for (let pass = 0; pass < 4; pass++) {
            const capped = spec.filter((s) => s.r * f >= s.cap)
            const free = spec.filter((s) => s.r * f < s.cap)
            if (!free.length) {
                f = Math.max(f, ...spec.map((s) => s.cap / s.r))
                break
            }
            const f2 =
                (avail - capped.reduce((a, s) => a + s.cap * panelW, 0))
                / Math.max(
                    1,
                    free.reduce((a, s) => a + s.r * panelW, 0),
                )
            if (Math.abs(f2 - f) < 0.01) {
                f = f2
                break
            }
            f = f2
        }
        // BELOW 1 IS ALLOWED NOW, and that is the change. `Math.max(1, …)` stood here, which meant the fit could
        // grow a panel but never shrink one: on a short rail every graph sat at its floor and the column
        // overflowed by whatever was left over. The bottom of the range is MIN_R in `chartH`, not this number,
        // so f may go to 0 and the panels simply land on MIN_R.
        f = Math.max(0, Math.min(f, 40))
        if (Math.abs(f - growF) * baseSum > 3) {
            growF = f
        }
    }
    $effect(() => {
        void sel
        void data
        void reflow
        void kfRows
        void legendRows
        void langState.current
        scheduleFit()
    })
    $effect(() => {
        let tries = 0
        const poll = (): void => {
            if (!rootEl) {
                return
            }
            const w = resBodyEl?.clientWidth || 0
            if (w > 60) {
                solveFit()
            } else if (tries++ < 100) {
                setTimeout(poll, 50)
            }
        }
        poll()
        const onResize = (): void => scheduleFit()
        window.addEventListener("resize", onResize)
        // THE RAIL IS WHAT THE FIT IS AGAINST, so watch the rail and not only the window. The two are not the
        // same event: the rail also changes height when a band above it appears or goes (the scope band, the
        // engine banners), when the browser's own chrome grows, and on a zoom — and a window `resize` is not
        // fired for any of those. Without this the column keeps the height it was fitted to and scrolls, which
        // is exactly the failure MIN_R above is meant to be the only cause of.
        //
        // On a BOARD there is no rail; what changes without a window resize is the card's own width — a card
        // made wider, or the board switched from two columns to three. So the observer watches whichever of the
        // two the fit is actually against.
        const watched =
            (fit === "dock" ? rootEl?.closest(".panel-dock") : cardEl) ?? null
        const ro = watched ? new ResizeObserver(() => scheduleFit()) : null
        ro?.observe(watched as Element)
        return () => {
            window.removeEventListener("resize", onResize)
            ro?.disconnect()
            clearTimeout(fitTimer)
        }
    })

    /**
     * THE READING TOOLS — the row that used to hang off the right of the chart title.
     *
     * Issue #154 puts them where they are used: under the strip that turns the page, directly over the first
     * graph. `chartInfo` moves out of the markup's `{@const}` for the same reason the rest is derived here —
     * the row has to know in advance whether it would be empty, because an empty toolbar is a gap in the
     * column, not a toolbar.
     */
    const chartInfo = $derived(chartDef ? CHART_INFO[chartDef.id] : undefined)

    /**
     * THE SHADOW SWITCH, offered on Profielen with Periode Live and nowhere else — and only in the results
     * column, since a card on the portal's board has no map beside it to cast them on.
     *
     * Live is still struck through in the period list, so today nobody can reach this; the switch and the
     * rules behind it are ready for the day it opens. The column also tells the clock whether Live is the
     * picture on screen, because the shadows only show while it is: leave Live and they hide, come back
     * and they are as you left them. A hovered option is not a choice, so a preview writes nothing.
     */
    const liveProfile = $derived(
        sel.chart === "profielen" && sel.period === "live",
    )
    const canShadows = $derived(fit === "dock" && liveProfile)
    const shadowTitle = $derived(
        tf("rc.tool.shadows", { speed: formatSpeed(SHADOW_MAX_SPEED) }),
    )
    $effect(() => {
        if (fit !== "dock" || previewing) {
            return
        }
        const live = liveProfile
        // untrack: setLiveView reads the clock (speed, hour, the switch) to place the shadows. As reactive reads
        // they would re-run this effect on every tick of a playing year; the selection is its only dependency.
        untrack(() => setLiveView(live))
    })
    $effect(() => () => {
        if (fit === "dock") {
            setLiveView(false)
        }
    })

    /**
     * Profielen only, where the AnyLogic menu lived. Gated on there being something to write, not on the chart
     * alone: a scope with no series at all would open a dialog whose every row is disabled.
     */
    const canExportProfiles = $derived(
        sel.chart === "profielen"
            && ((data.yearBalance_kW?.length ?? 0) > 0
                || (data.carrierBalances?.length ?? 0) > 0
                || (data.assetFlows?.length ?? 0) > 0),
    )
    let exportOpen = $state(false)
    // Close on a new chart or scope — the dialog would otherwise describe the old reading. Keyed on those and
    // not on `data`, which a recompute replaces without changing what the reader is looking at.
    $effect(() => {
        void sel.chart
        void scopeKind
        void scopeId
        exportOpen = false
    })

    let toolsWidth = $state(0)
    const hasTools = $derived(
        hasPointerTools
            || canLockY
            || canSwitchYearResolution
            || csvAction != null
            || chartInfo != null
            || canShadows
            || canExportProfiles,
    )

    /** The legend of the picture on screen, handed up so the bar's search can offer its series as rows. */
    $effect(() => {
        onlegend?.(
            legendRows.map((r) => ({
                label: r.label,
                colorVar: r.colorVar,
                cls: r.cls,
            })),
        )
    })
</script>

<div class="cv rc-result" class:opacity-60={busy} bind:this={cardEl}>
    {#if chartDef}
        <header class="rc-head">
            <span class="rc-headmark" aria-hidden="true">
                {@html icon(chartIconOf(sel.chart, sel.mode), 22)}
            </span>
            <span class="rc-heads">
                <h2 class="rc-title">
                    {cellValue("mode", sel, ctx)} · {t(chartDef.labelKey)}
                </h2>
                <!-- THE SUB-LINE IS THE SENTENCE NOW (issue #154). Everything the "Toont: …" band under the bar
               used to say, minus the two words that only named the band. `data-preview` is what is left of
               "Voorbeeld:": a hovered option is shown here in the accent, italic, before it is committed. -->
                <!-- No sub-line at all when there is nothing to name, rather than a lone full stop. -->
                {#if sentToks.length}
                    <span
                        class="rc-sub"
                        bind:this={sentEl}
                        style={`font-size:${SENT_STEPS[Math.min(sentStep, SENT_STEPS.length - 1)].px}px`}
                        data-preview={previewing ? "yes" : "no"}
                        title={sentTitle}
                        aria-label={sentTitle}
                    >
                        {#each sentToks as tok, i (i)}
                            {#if i > 0 && tok.sep}<span class="rc-sub__sep">
                                    {tok.sep}
                                </span>{/if}
                            <span class="rc-tok">{tok.text}</span>
                        {/each}.
                    </span>
                {/if}
            </span>
        </header>

        <!-- THE KENGETALLEN, FIRST THING UNDER THE TITLE (issue #218). They used to close the card, below the
           graphs and their legends, where they had to be scrolled to and looked for. Above everything the
           reader passes on the way to the picture — the reading tools included — they are simply seen. What
           the tools do is act on the graphs, so nothing is lost by the numbers going in front of them.
           `scheduleFit` because the fold changes this card's height, and the graphs are fitted around it. -->
        <KeyFigures rows={kfRows} onlayout={scheduleFit} />

        <!-- THE READING TOOLS, ON THE FIRST GRAPH'S OWN TITLE LINE.
           They act on the graphs, so they belong against the graphs and not off the right of the chart
           title — but a band of their own was a band of mostly nothing. The heading of the top panel is a
           full-width flex row with its name on the left, and taking the unit off its right end (it was the
           second `kW` on that picture) left exactly the gap they needed. So the tools are lifted out of the
           flow into that gap: `.rc-canvas` below is the frame they are pinned to.

           Only when the body OPENS with a panel is there a title line to sit on. Behind an empty state or
           the per-connection split switch there is none, and the CSS says so in one `:has()` rather than
           this file guessing at what each chart renders first — get it wrong there and a lone ⓘ button
           lands on top of an empty-state heading. -->
        <div
            class="rc-canvas"
            style:--rc-tools-w={hasTools ? `${toolsWidth}px` : null}
        >
            {#if hasTools}
                <div
                    class="rc-tools"
                    data-testid="rc-tools"
                    bind:clientWidth={toolsWidth}
                >
                    {#if hasPointerTools}
                        <span
                            class="rc-modes"
                            role="group"
                            aria-label={t("rc.tool.group")}
                        >
                            <button
                                type="button"
                                class="rc-mode"
                                aria-pressed={pointerMode === "read"}
                                title={t("rc.tool.read")}
                                aria-label={t("rc.tool.read")}
                                onclick={() => (pointerMode = "read")}
                            >
                                {@html icon("read", 15)}
                            </button>
                            <button
                                type="button"
                                class="rc-mode"
                                aria-pressed={pointerMode === "zoom"}
                                title={t("rc.tool.zoom")}
                                aria-label={t("rc.tool.zoom")}
                                onclick={() => (pointerMode = "zoom")}
                            >
                                {@html icon("zoom", 15)}
                            </button>
                            <button
                                type="button"
                                class="rc-mode"
                                aria-pressed={pointerMode === "pan"}
                                title={t("rc.tool.pan")}
                                aria-label={t("rc.tool.pan")}
                                onclick={() => (pointerMode = "pan")}
                            >
                                {@html icon("pan", 15)}
                            </button>
                        </span>
                    {/if}
                    <!-- Één gedeelde y-as voor het verbruik/productie-paar. Hoort hier en niet boven de panelen: het
               is een INSTELLING VAN DE BLIK, net als aflezen/zoomen/verschuiven ernaast, en niet iets aan de
               data. `aria-pressed` draagt de stand, zoals bij de drie muisknoppen. -->
                    {#if canLockY}
                        <button
                            type="button"
                            class="rc-tool"
                            data-testid="prof-ylock-toggle"
                            aria-pressed={yLock}
                            title={t("rc.tool.ylock")}
                            aria-label={t("rc.tool.ylock")}
                            onclick={() => (yLock = !yLock)}
                        >
                            {@html icon("ylock", 15)}
                        </button>
                    {/if}
                    {#if canSwitchYearResolution}
                        <button
                            type="button"
                            class="rc-tool"
                            data-testid="prof-quarter-hour-toggle"
                            aria-pressed={yearQuarterHours}
                            title={t("rc.tool.quarterHours")}
                            aria-label={t("rc.tool.quarterHours")}
                            onclick={() =>
                                (yearQuarterHours = !yearQuarterHours)}
                        >
                            {@html icon("clock", 15)}
                        </button>
                    {/if}
                    {#if canShadows}
                        <button
                            type="button"
                            class="rc-tool"
                            data-testid="prof-shadows-toggle"
                            aria-pressed={sunClock.enabled}
                            title={shadowTitle}
                            aria-label={shadowTitle}
                            onclick={toggleSun}
                        >
                            {@html icon("sun-arc", 15)}
                        </button>
                    {/if}
                    {#if csvAction}
                        <button
                            type="button"
                            class="rc-tool"
                            title={csvAction.title}
                            aria-label={csvAction.title}
                            onclick={csvAction.run}
                        >
                            {@html icon("export", 15)}
                        </button>
                    {/if}
                    <!-- Beside the CSV button rather than replacing it: that one is a single series, this is the
               workbook the AnyLogic menu wrote. The icons and tooltips tell them apart. -->
                    {#if canExportProfiles}
                        <button
                            type="button"
                            class="rc-tool"
                            data-testid="prof-export-open"
                            title={t("export.tool")}
                            aria-label={t("export.tool")}
                            onclick={() => (exportOpen = true)}
                        >
                            {@html icon("sheet", 15)}
                        </button>
                    {/if}
                    {#if chartInfo}<InfoPopover
                            title={t(chartDef.titleKey)}
                            info={chartInfo}
                        />{/if}
                </div>
            {/if}

            <div class="rc-body" bind:this={resBodyEl}>
                {#if !chartDef.available}
                    <div class="rc-empty" data-testid="chart-blocked">
                        <p class="rc-empty__title">
                            {t(chartDef.titleKey)} — {t(
                                "results.blocked.title",
                            )}
                        </p>
                        <p class="rc-empty__note">{t(chartDef.noteKey)}</p>
                    </div>
                {:else if scopeGap}
                    <div class="rc-empty" data-testid="chart-scope-gap">
                        <p class="rc-empty__title">{t(scopeGap.title)}</p>
                        <p class="rc-empty__note">{t(scopeGap.note)}</p>
                    </div>
                {:else if sel.chart === "profielen"}
                    {#if !profHasSeries}
                        <div class="rc-empty" data-testid="prof-carrier-gap">
                            <p class="rc-empty__title">
                                {tf("rc.prof.noCarrierSeries", {
                                    carrier: cellValue("carrier", sel, ctx),
                                })}
                            </p>
                            <p class="rc-empty__note">
                                {t("rc.prof.noCarrierSeriesNote")}
                            </p>
                        </div>
                    {:else if profYearGap}
                        <div class="rc-empty" data-testid="prof-year-gap">
                            <p class="rc-empty__title">
                                {t("rc.prof.noYearSeries")}
                            </p>
                            <p class="rc-empty__note">
                                {t("rc.prof.noYearSeriesNote")}
                            </p>
                        </div>
                    {:else}
                        {#if profPage === "consprod"}
                            <!-- The split switch sits between the chart's own title and the first panel heading, so it reads
                 as belonging to BOTH week charts below it rather than to either one. Only drawn when the
                 selection has members to split (canSplitGc). -->
                            {#if canSplitGc}
                                <label
                                    class="rc-split"
                                    data-testid="prof-split-toggle"
                                >
                                    <input
                                        type="checkbox"
                                        bind:checked={splitByGc}
                                    />
                                    <span class="rc-split__txt">
                                        <span class="rc-split__lbl">
                                            {t("rc.prof.split.toggle")}
                                        </span>
                                        <span class="rc-split__hint">
                                            {t("rc.prof.split.hint")}
                                        </span>
                                    </span>
                                </label>
                                {#if splitOn && profMembers.length > 10}
                                    <p class="rc-split__note">
                                        {t("rc.prof.split.repeatNote")}
                                    </p>
                                {/if}
                            {/if}
                            <!-- The year-resolution note stood here, between the reading tools and the first picture, and is
                 off the screen on request. What it said is not gone from the app: `yearZoomable` still
                 governs whether the pointer tools are offered at all, so a run the engine kept no
                 quarter-hour profile for shows no zoom to reach for rather than a zoom that does nothing. -->
                            {#if panelHas("dem")}
                                <div class="rc-panelblock">
                                    <p class="rc-panel__h">
                                        {panelHeading(t("common.consumption"))}
                                    </p>
                                    <!-- ONE TIME BAR FOR THE PAIR. On the year profile this panel is the FOLLOWER (`bar: false`,
                   charts.ts yearFlowsOption): no slider under it, and its axis is whatever the supply panel's
                   bar below is showing. Two bars used to sit here, one per panel, and each moved only its own
                   stack — so the two halves of one year could be read against each other while showing
                   different stretches of it.
                   SLEPEN MAG HIER WEL (Auke). Dat stond uit (`zoomable={hasPointerTools && !profYearPanels}`),
                   dus op de jaargrafiek kon je alleen in de PRODUCTIE-helft slepen. Een sleep hier schrijft
                   naar het gedeelde `xWindow`, en ChartPanel zet daarmee OOK de tijdbalk van de leider
                   hieronder - anders zou die het hele jaar blijven tonen terwijl deze helft is ingezoomd.
                   De balk meldt dat venster daarna als `chartRange` terug, en dat is wat de as van deze
                   volger zet. Eén venster dus, of je nu boven of onder sleept. -->
                                    <ChartPanel
                                        build={() => profPair?.dem}
                                        height={chartH("dem")
                                            + timeBarRoom(profPair?.dem)}
                                        label={`${t("common.consumption")} ${windowWord}`}
                                        {pointerMode}
                                        zoomable={hasPointerTools}
                                        {xWindow}
                                        hidden={hiddenSeries}
                                        onwindow={(w) => (xWindow = w)}
                                    />
                                    <ChartLegend
                                        rows={legendGroups.dem ?? []}
                                        {hiddenSeries}
                                        ontoggle={toggleSeries}
                                    />
                                </div>
                            {/if}
                            {#if panelHas("sol")}
                                <div class="rc-panelblock">
                                    <p class="rc-panel__h">
                                        {panelHeading(t("common.production"))}
                                    </p>
                                    <ChartPanel
                                        build={() => profPair?.sol}
                                        height={chartH("sol")
                                            + timeBarRoom(profPair?.sol)}
                                        label={`${t("common.production")} ${windowWord}`}
                                        {pointerMode}
                                        zoomable={hasPointerTools}
                                        {xWindow}
                                        hidden={hiddenSeries}
                                        onwindow={(w) => (xWindow = w)}
                                        onrange={profYearPanels
                                            ? (r) => (chartRange = r)
                                            : undefined}
                                    />
                                    <ChartLegend
                                        rows={legendGroups.sol ?? []}
                                        {hiddenSeries}
                                        ontoggle={toggleSeries}
                                    />
                                </div>
                            {/if}
                        {/if}
                        {#if profPage === "imexp" && panelHas("net")}
                            <div class="rc-panelblock">
                                <p class="rc-panel__h">
                                    {panelHeading(
                                        t("results.prof.carrier.net"),
                                    )}
                                </p>
                                {#if profPage === "imexp" && sel.period === "jaar"}
                                    <ChartPanel
                                        build={() =>
                                            yearBalanceOption(
                                                data,
                                                data.netLoad,
                                                chartRange,
                                                yearDaily,
                                            )}
                                        height={chartH("net")}
                                        label={`${t("results.prof.carrier.net")} ${windowWord}`}
                                        {pointerMode}
                                        zoomable={hasPointerTools}
                                        {xWindow}
                                        hidden={hiddenSeries}
                                        onwindow={(w) => (xWindow = w)}
                                        onrange={(r) => (chartRange = r)}
                                    />
                                {:else if winSel}
                                    <ChartPanel
                                        build={() =>
                                            windowBalanceOption(
                                                bal,
                                                timeStep,
                                                winSel.from,
                                                winSel.samples,
                                                data.netLoad,
                                                xWindow,
                                            )}
                                        height={chartH("net")}
                                        label={`${t("results.prof.carrier.net")} ${windowWord}`}
                                        {pointerMode}
                                        zoomable={hasPointerTools}
                                        {xWindow}
                                        hidden={hiddenSeries}
                                        onwindow={(w) => (xWindow = w)}
                                    />
                                {/if}
                                <ChartLegend
                                    rows={legendGroups.net ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                />
                            </div>
                        {/if}
                    {/if}
                {:else if sel.chart === "aansluitingen"}
                    {#if sel.view === "apparaten" && !hasAssetFlows(data.assetFlows)}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.apparaten.emptyTitle")}
                            </p>
                            <p class="rc-empty__note">
                                {t("results.apparaten.emptyNote")}
                            </p>
                        </div>
                    {:else}
                        <div class="rc-tbars">
                            {#each totSpecs as barSpec (barSpec.title)}
                                <div class="rc-tbar">
                                    <div class="rc-tbar__top">
                                        <span class="rc-tbar__name">
                                            {barSpec.title}
                                        </span>
                                        <span class="rc-tbar__tot">
                                            {barSpec.total_MWh / totU.div < 10
                                                ? fmt2f(
                                                      barSpec.total_MWh
                                                          / totU.div,
                                                  )
                                                : fmt1(
                                                      barSpec.total_MWh
                                                          / totU.div,
                                                  )}
                                            {totU.unit}
                                        </span>
                                    </div>
                                    <div
                                        class="rc-tbar__track"
                                        role="img"
                                        aria-label={`${barSpec.title}: ${barSpec.parts.map((p) => `${p.label} ${fmtMWh(p.mwh)} MWh`).join(", ")}`}
                                    >
                                        {#each barSpec.parts as p (p.label)}
                                            <span
                                                class="rc-seg"
                                                style={`width:${((p.mwh / totMax) * 100).toFixed(3)}%;background:var(${p.colorVar})`}
                                                title={`${p.label} — ${fmtMWh(p.mwh)} MWh`}
                                                aria-hidden="true"
                                            ></span>
                                        {/each}
                                    </div>
                                    <div class="rc-tbar__leg">
                                        {#each barSpec.parts as p (p.label)}
                                            <div class="rc-lrow">
                                                <span
                                                    class="rc-mark"
                                                    style={`background:var(${p.colorVar})`}
                                                    aria-hidden="true"
                                                ></span>
                                                <span class="rc-lname">
                                                    {p.label}
                                                </span>
                                                <span class="rc-lval">
                                                    {fmtMWh(p.mwh)} MWh
                                                </span>
                                                <span class="rc-lshare">
                                                    {fmt1(p.shareOfBar)} %
                                                </span>
                                            </div>
                                        {/each}
                                    </div>
                                </div>
                            {/each}
                            {#if totWindowStats}
                                <p class="rc-note">
                                    {tf("rc.tot.windowNote", {
                                        what: windowWord,
                                        hours: fmtMWh(totWindowStats.hours),
                                    })}
                                </p>
                            {/if}
                        </div>
                    {/if}
                {:else if sel.chart === "netbelasting"}
                    {#if sel.view === "heatmap"}
                        <div class="rc-scale">
                            <SegmentedControl
                                size="sm"
                                ariaLabel={t("common.scale")}
                                value={heatScale}
                                onselect={(v) => (heatScale = v as HeatScaleId)}
                                options={HEAT_SCALES.map((h) => ({
                                    value: h.id,
                                    label: t(h.labelKey),
                                }))}
                            />
                        </div>
                        <NetloadHeatmap
                            series_kW={data.yearBalance_kW}
                            timeStep_h={timeStep}
                            netLoad={data.netLoad}
                            scale={heatScale}
                            scopeLabel={t("results.net.wholeArea")}
                            height={chartH("heatmap")}
                        />
                    {:else}
                        <!-- THE DUURKROMME NAMES ITSELF (Auke). Every other picture in this column carries a heading over
                 its canvas; this one had only the Grafiek cell on the bar to say what it was, and that cell
                 says "Netbelasting" — the chart, not this reading of it. The heading belongs to a
                 `.rc-panelblock`, which is also what lifts the reading tools onto its title line (.rc-canvas). -->
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">
                                {t("chart.ldc.panelTitle")}
                            </p>
                            <ChartPanel
                                build={() =>
                                    netLoadOption(
                                        data.netLoad,
                                        gridMode,
                                        hiddenSeries,
                                    )}
                                height={chartH("grid")}
                                label={`${t("chart.ldc.panelTitle")} ${windowWord}`}
                                hidden={hiddenSeries}
                            />
                            <ChartLegend
                                rows={legendGroups.grid ?? []}
                                {hiddenSeries}
                                ontoggle={toggleSeries}
                            />
                        </div>
                    {/if}
                {:else if sel.chart === "sankey"}
                    <ChartPanel
                        build={() => sankeyOption(data.sankey)}
                        height={chartH("flow")}
                        label={t("results.chartTitle.sankey")}
                    />
                    <ChartLegend
                        rows={legendGroups.flow ?? []}
                        {hiddenSeries}
                        ontoggle={toggleSeries}
                    />
                {:else if sel.chart === "batteries"}
                    {#if !data.batteries || !((data.batteries.capacity_MWh ?? 0) > 0)}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.bat.emptyTitle")}
                            </p>
                            <p class="rc-empty__note">
                                {t("results.bat.emptyNote")}
                            </p>
                        </div>
                    {:else}
                        <ChartPanel
                            build={() =>
                                batterySocOption(data.batteries, batMode)}
                            height={chartH("batteries")}
                            label={`${t("chart.batteries.soc")} ${windowWord}`}
                        />
                        {#if batMode !== "jaar"}
                            <p class="rc-note">
                                {t("results.bat.weekLoadCaption")}
                            </p>
                            <ChartPanel
                                build={() =>
                                    batteryWeekLoadOption(
                                        batMode === "zomer"
                                            ? data.batteries?.summerWeek
                                            : data.batteries?.winterWeek,
                                        data.netLoad,
                                    )}
                                height={chartH("batteries")}
                                label={`${t("asset.storageElectric")} ${windowWord}`}
                            />
                        {/if}
                    {/if}
                {:else if sel.chart === "balans"}
                    {#if sel.view === "maand"}
                        <ChartPanel
                            build={() =>
                                monthlyBalanceOption(
                                    data.yearBalance_kW,
                                    timeStep,
                                )}
                            height={chartH("balans")}
                            label={t("chart.name.monthBalance")}
                        />
                    {:else}
                        <ChartPanel
                            build={() => yearBalanceOption(data, data.netLoad)}
                            height={chartH("balans")}
                            label={t("chart.name.yearBalance")}
                        />
                    {/if}
                {:else if sel.chart === "apparaten"}
                    {#if !hasAssetFlows(data.assetFlows)}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.apparaten.emptyTitle")}
                            </p>
                            <p class="rc-empty__note">
                                {t("results.apparaten.emptyNote")}
                            </p>
                        </div>
                    {:else}
                        <ChartPanel
                            build={() => assetFlowsOption(data.assetFlows)}
                            height={chartH("apparaten")}
                            label={t("results.chartTitle.apparaten")}
                        />
                    {/if}
                {:else if sel.chart === "gto"}
                    {#if !data.gto}
                        <p class="rc-empty__note">{t("results.gto.empty")}</p>
                    {:else}
                        <ChartPanel
                            build={() => gtoOption(data.gto)}
                            height={chartH("gto")}
                            label="GTO"
                        />
                    {/if}
                {:else if sel.chart === "gelijktijdigheid"}
                    {#if !data.gelijktijdigheid}
                        <p class="rc-empty__note">
                            {t("results.gelijk.empty")}
                        </p>
                    {:else}
                        <ChartPanel
                            build={() =>
                                gelijktijdigheidOption(data.gelijktijdigheid)}
                            height={chartH("gelijktijdigheid")}
                            label={t("results.chartTitle.gelijktijdigheid")}
                        />
                        <p class="rc-note">
                            {t("results.gelijk.note")}
                            {#if data.gelijktijdigheid.batteryPresent}{t(
                                    "results.gelijk.battery",
                                )}{/if}
                        </p>
                    {/if}
                {:else if sel.chart === "co2"}
                    {#if !data.co2}
                        <p class="rc-empty__note">{t("results.co2.noData")}</p>
                    {:else if co2Carriers.length === 0}
                        <p class="rc-empty__note">
                            {t("results.co2.emptyTitle")}
                        </p>
                    {:else if co2Effective === "Totaal" && (sel.view === "verdeling" || !isFullYear)}
                        <!-- A run shorter than a year has no monthly picture, so Totaal falls back to the split across carriers. -->
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">{t("rc.view.pie")}</p>
                            <ChartPanel
                                build={() => co2PieOption(data.co2)}
                                height={chartH("co2")}
                                hidden={hiddenSeries}
                                label={`${t("results.chartTitle.co2")} ${t("common.allCarriers")}`}
                            />
                            <ChartLegend
                                rows={legendGroups.co2 ?? []}
                                {hiddenSeries}
                                ontoggle={toggleSeries}
                            />
                        </div>
                    {:else if isFullYear}
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">{t("rc.view.perMonth")}</p>
                            <ChartPanel
                                build={() =>
                                    co2MonthlyOption(data.co2, co2Effective)}
                                height={chartH("co2")}
                                hidden={hiddenSeries}
                                label={`${t("results.chartTitle.co2")} ${co2CarrierLabel}`}
                            />
                            <ChartLegend
                                rows={legendGroups.co2 ?? []}
                                {hiddenSeries}
                                ontoggle={toggleSeries}
                            />
                        </div>
                    {/if}
                {:else if sel.chart === "energyCosts"}
                    {#if !data.costs?.energy || ecCarriers.length === 0}
                        <p class="rc-empty__note">
                            {t("results.costs.noCarrierData")}
                        </p>
                    {:else if isFullYear}
                        <p class="rc-note">
                            {t("results.costs.monthlyCaption")}
                        </p>
                        <ChartPanel
                            build={() =>
                                energyCostsOption(
                                    data.costs?.energy,
                                    ecEffective,
                                )}
                            height={chartH("energyCosts")}
                            label={`${t("results.chartTitle.energyCosts")} ${ecEffective}`}
                        />
                    {/if}
                {:else if sel.chart === "capexOpex"}
                    {#if !data.costs?.capexOpex || capexServed.length === 0}
                        <p class="rc-empty__note">
                            {t("results.costs.noAssetData")}
                        </p>
                    {:else}
                        <button
                            type="button"
                            class="rc-cfg"
                            aria-expanded={capexConfigOpen}
                            onclick={() => (capexConfigOpen = !capexConfigOpen)}
                        >
                            {t("results.capex.configure")}
                        </button>
                        {#if assetTypes.length < capexServed.length}
                            <p class="rc-note" data-testid="capex-filter-note">
                                {tf("results.capex.filterNote", {
                                    on: assetTypes.length,
                                    total: capexServed.length,
                                    off: capexServed.length - assetTypes.length,
                                    verb: t(
                                        assetTypes.length === 1
                                            ? "results.capex.verbCounts"
                                            : "results.capex.verbCountsPlural",
                                    ),
                                    verb2: t(
                                        capexServed.length - assetTypes.length
                                            === 1
                                            ? "results.capex.verbStands"
                                            : "results.capex.verbStandsPlural",
                                    ),
                                })}
                            </p>
                        {/if}
                        <CapexConfigModal
                            open={capexConfigOpen}
                            assets={data.costs?.capexOpex?.assets}
                            included={capexIncluded}
                            scopeLabel={t("results.net.wholeArea")}
                            idPrefix="capexcfg-main"
                            onchange={(next) => (capexIncluded = next)}
                            onclose={() => (capexConfigOpen = false)}
                        />
                        <div class="rc-scale">
                            <SegmentedControl
                                layout="wrap"
                                size="sm"
                                ariaLabel={t("results.capex.assetGroup")}
                                value={assetEffective}
                                onselect={(v) => (assetSel = v as string)}
                                options={[...assetTypes, "Totaal"].map(
                                    (opt) => ({
                                        value: opt,
                                        label:
                                            opt === "Totaal"
                                                ? t("common.total")
                                                : assetName(opt),
                                    }),
                                )}
                            />
                        </div>
                    {/if}
                {:else if sel.chart === "connectionCosts" || sel.chart === "totalCosts"}
                    {#if data.costs?.tariffsAvailable !== true}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.conn.noTariffsTitle")}
                            </p>
                            <p class="rc-empty__note">
                                {t("results.conn.noTariffsNote")}
                            </p>
                        </div>
                        <!-- The gate is the PAYLOAD's scope, not `highlightId`: that prop is the map's highlight and can
               move independently of what this column is describing (a building total clears it while the
               column still holds a connection's numbers). Reading the payload keeps the two from disagreeing. -->
                    {:else if scopeKind !== "gc"}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.conn.needGcTitle")}
                            </p>
                            <p class="rc-empty__note">
                                {tf("results.conn.needGcNote", {
                                    what: t(
                                        sel.chart === "totalCosts"
                                            ? "results.conn.whatTotal"
                                            : "results.conn.whatConnection",
                                    ),
                                })}
                            </p>
                        </div>
                    {:else if !gcCosts || (sel.chart === "connectionCosts" ? !gcCosts.connection : !gcCosts.total)}
                        <p class="rc-empty__note">
                            {tf("results.conn.noResults", { id: scopeId })}
                        </p>
                    {:else if sel.chart === "connectionCosts"}
                        <p class="rc-note">
                            {t("results.conn.gcLabel")}
                            <span class="rc-strong">{scopeId}</span>
                        </p>
                        {#if isFullYear}
                            <ChartPanel
                                build={() =>
                                    connectionCostsOption(gcCosts?.connection)}
                                height={chartH("connectionCosts")}
                                label={`${t("results.chartTitle.connectionCosts")} ${scopeId}`}
                            />
                        {/if}
                    {:else}
                        <p class="rc-note">
                            {t("results.conn.gcLabel")}
                            <span class="rc-strong">{scopeId}</span>
                        </p>
                        <ChartPanel
                            build={() => totalCostsOption(gcCosts?.total)}
                            height={chartH("totalCosts")}
                            label={`${t("common.totalCosts")} ${scopeId}`}
                        />
                    {/if}
                {/if}
            </div>
        </div>
        <!-- .rc-canvas — deliberately not re-indenting the body it wraps, so adding the frame stayed a
                    two-line change instead of a 300-line reflow of everything inside it. -->

        <!-- Outside .rc-canvas: a modal over the page, not part of the picture. -->
        <ProfileExportDialog
            open={exportOpen}
            {data}
            {dataset}
            onclose={() => (exportOpen = false)}
        />
    {/if}
</div>

<style>
    /* The button reset the results column applies to everything inside it. Repeated here because this card is
     its own component now and Svelte scopes styles per component; the two `.cv `-prefixed rules further down
     exist for the same reason they existed as `.rc `-prefixed ones -- to out-specify this reset. */
    .cv button {
        font: inherit;
        cursor: pointer;
        background: none;
        border: 0;
        padding: 0;
        color: inherit;
    }
    /* Inherited from the column when this card sits in one; written out because on the portal's board it does
     not sit in one, and a card has to look the same wherever it is put. */
    .cv {
        font-family: var(--lux-font-body);
        color: var(--lux-text);
    }
    /* ---- the result surface: last row of the slab ---------------------------------------------------------------- */
    .rc-result {
        background: var(--lux-surface);
        border: 1px solid var(--lux-border);
        border-top: 0;
        /* corner-audit: exempt — plain rounded bottom corners, matching ResultsBar.svelte's `.rc-top`
       (flat-corner redesign, not the house-corner cut). The previous value here silently expanded to
       10 slots and was dropped by the browser — square on all four corners regardless. */
        border-radius: 0 0 14px 14px;
        padding: 10px 12px;
        display: flex;
        flex-direction: column;
        gap: 10px;
    }
    .rc-head {
        display: flex;
        align-items: flex-start;
        gap: 9px;
    }
    .rc-headmark {
        flex: none;
        display: inline-flex;
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        border-radius: var(--lux-radius-sm);
        padding: 5px;
    }
    .rc-heads {
        display: flex;
        flex-direction: column;
        gap: 1px;
        min-width: 0;
    }
    .rc-title {
        margin: 0;
        font: 700 var(--lux-text-base)/1.2 var(--lux-font-heading);
        color: var(--lux-accent);
    }
    /* The sub-line carries the whole "what you are looking at" sentence, so it has to wrap and be measured
     — the inline font-size on the element is the shrink ladder's own doing. */
    .rc-sub {
        display: block;
        min-width: 0;
        line-height: 1.45;
        color: var(--lux-text-muted);
        white-space: normal;
        overflow: hidden;
    }
    .rc-sub[data-preview="yes"] {
        color: var(--lux-accent);
        font-style: italic;
    }
    .rc-sub__sep {
        color: var(--lux-text-faint);
    }
    .rc-sub[data-preview="yes"] .rc-sub__sep {
        color: inherit;
    }
    .rc-tok {
        white-space: nowrap;
    }
    /* The reading tools, right-aligned. This is where they sit when there is no graph title to sit on —
     behind an empty state, say; `.rc-canvas` below lifts them onto that line whenever there is one. */
    .rc-tools {
        display: flex;
        align-items: center;
        justify-content: flex-end;
        gap: 4px;
        margin-top: -4px;
    }
    /* `.cv .rc-tool`, not a bare `.rc-tool`: the column-wide button reset (`.rc button { … border: 0 }`)
     has higher specificity than an unscoped `.rc-tool` and would otherwise win, leaving this border
     unrendered. Including the parent gives this rule the specificity it needs to win instead. */
    .cv .rc-tool {
        display: inline-grid;
        place-items: center;
        width: 24px;
        height: 24px;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — these small icon buttons read as one rounded family with the circular
       info button beside them; the house-corner cut would square one corner off and break that. */
        border-radius: 6px;
        color: var(--lux-text-muted);
    }
    .cv .rc-tool:hover {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    /* A rc-tool that can be toggled on (the y-axis lock) carries the same two cues as the mode buttons
     next to it: fill and ink — so the state never rides on hue alone. */
    .cv .rc-tool[aria-pressed="true"] {
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    /* Each reading tool is its own small bordered square now (not three fused into one strip) — same
     shape and spacing as `.rc-tool` beside it, so the whole row reads as one family of icons. */
    .rc-modes {
        display: inline-flex;
        gap: 4px;
    }
    .cv .rc-mode {
        display: inline-grid;
        place-items: center;
        width: 26px;
        height: 24px;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — see `.cv .rc-tool` above; same rounded-icon family. */
        border-radius: 6px;
        color: var(--lux-text-muted);
    }
    .cv .rc-mode:hover {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
        background: var(--lux-surface-2);
    }
    /* the tool in force: fill + ink + border, the same pair `.rc-tool` uses — never hue alone */
    .cv .rc-mode[aria-pressed="true"] {
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }

    /* The frame the reading tools are pinned to: everything below the chart title, tools and graphs together. */
    .rc-canvas {
        position: relative;
        display: flex;
        flex-direction: column;
        gap: 10px;
        min-width: 0;
    }
    /* ONE CONDITION, ASKED OF THE DOM ITSELF: does the body open with a panel? Only then is there a title line
     for the tools to ride on, and only then are they lifted out of the flow onto it. Behind an empty state or
     the split switch the `:has()` does not match, the tools keep their own row above, and nothing lands on
     top of a heading that was never meant to share its line. */
    .rc-canvas:has(> .rc-body > .rc-panelblock:first-child) > .rc-tools {
        position: absolute;
        top: 0;
        right: 0;
        margin-top: 0;
        z-index: 1;
    }
    /* …and the line it rides on is given the tools' own height, so the buttons sit centred against the title
     instead of hanging over the top of the picture. */
    .rc-canvas:has(> .rc-body > .rc-panelblock:first-child)
        > .rc-body
        > .rc-panelblock:first-child
        > .rc-panel__h {
        min-height: 26px;
        align-items: center;
        padding-right: calc(var(--rc-tools-w, 0px) + 8px);
    }
    .rc-body {
        display: flex;
        flex-direction: column;
        gap: 10px;
        min-width: 0;
    }
    .rc-panelblock {
        position: relative;
    }
    /* The heading used to carry the unit on its right — `Verbruik … kW` — and the chart says `kW` itself, on
     its own y axis, where a unit belongs. Twice is once too many, so the right-hand one is gone; what is
     left of that side is where the reading tools now sit. */
    .rc-panel__h {
        display: flex;
        justify-content: space-between;
        margin: 0 0 1px;
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        text-transform: uppercase;
        color: var(--lux-text-faint);
    }
    .rc-scale {
        display: flex;
    }
    /* `.rc-pages` stood here — the full-width strip that switched between Consumptie/Productie and
     Import/Export. Those two are Weergave options again, so the strip and everything that stretched it are
     gone with it. */
    .rc-strong {
        color: var(--lux-text);
        font-variant-numeric: tabular-nums;
    }

    /* ---- legends: two-up rows, marks in the colour of the thing they name ---------------------------------------- */
    /* The per-connection split switch. Sits above the first panel heading, indented to the same left edge as the
     chart bodies, so it reads as a control ON the two charts and not as a row of the panel chrome above it. */
    .rc-split {
        display: flex;
        align-items: flex-start;
        gap: 8px;
        padding: 2px 0 8px;
        cursor: pointer;
    }
    .rc-split input {
        margin: 2px 0 0;
        accent-color: var(--lux-accent-fill);
        flex: none;
        cursor: pointer;
    }
    .rc-split__txt {
        display: flex;
        flex-direction: column;
        gap: 1px;
        min-width: 0;
    }
    .rc-split__lbl {
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    .rc-split__hint {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .rc-split__note {
        margin: -4px 0 8px;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    /* Used directly by the totals bars' own inline legend below (ChartLegend.svelte owns the per-chart
     legend styling — .rc-legend, the --btn/--off modifiers, the mark variants).
     `.cv .rc-lrow`, not a bare `.rc-lrow`: the same trap as `.rc-tool` above — the column-wide button
     reset (`.rc button { font: inherit; … }`) also resets font-size and would otherwise win over an
     unscoped `.rc-lrow` for a row that is a <button>. Including the parent gives this rule the
     specificity it needs to win instead, so every row lands on the same size. */
    .cv .rc-lrow {
        display: flex;
        align-items: baseline;
        gap: 6px;
        min-width: 0;
        padding: 1px 0;
        font-size: var(--lux-text-xs);
    }
    .rc-mark {
        display: inline-block;
        width: 10px;
        height: 10px;
        border-radius: 2px;
        flex: none;
        align-self: center;
    }
    .rc-lname {
        min-width: 0;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        font-family: var(--lux-font-heading);
        color: var(--lux-text);
    }
    .rc-lval {
        margin-left: auto;
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-muted);
        white-space: nowrap;
    }
    .rc-lshare {
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-faint);
        min-width: 42px;
        text-align: right;
    }

    /* ---- Totals: two horizontal bars on one scale ----------------------------------------------------------------- */
    .rc-tbars {
        display: flex;
        flex-direction: column;
        gap: 14px;
    }
    .rc-tbar__top {
        display: flex;
        align-items: baseline;
        justify-content: space-between;
        gap: 8px;
        margin-bottom: 3px;
    }
    .rc-tbar__name {
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        text-transform: uppercase;
        color: var(--lux-text-faint);
    }
    .rc-tbar__tot {
        font: 700 var(--lux-text-sm)/1.2 var(--lux-font-body);
        font-variant-numeric: tabular-nums;
        color: var(--lux-text);
    }
    .rc-tbar__track {
        position: relative;
        display: flex;
        height: 22px;
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        background-image: repeating-linear-gradient(
            to right,
            transparent 0,
            transparent calc(20% - 1px),
            var(--lux-border) calc(20% - 1px),
            var(--lux-border) 20%
        );
        overflow: hidden;
    }
    .rc-seg {
        display: block;
        height: 100%;
        min-width: 1px;
        flex: none;
    }
    .rc-seg + .rc-seg {
        box-shadow: inset 1px 0 0 var(--lux-surface);
    }
    .rc-tbar__leg {
        margin-top: 4px;
        display: grid;
        grid-template-columns: 1fr 1fr;
        column-gap: 14px;
    }

    .rc-note {
        margin: 2px 0 0;
        font: 400 var(--lux-text-xs)/1.35 var(--lux-font-body);
        color: var(--lux-text-muted);
    }

    /* ---- states ------------------------------------------------------------------------------------------------ */
    .rc-empty {
        display: flex;
        flex-direction: column;
        gap: 4px;
        border: 1px dashed var(--lux-border-strong);
        border-radius: var(--lux-radius-md);
        padding: var(--lux-space-4);
    }
    .rc-empty__title {
        margin: 0;
        font-size: var(--lux-text-sm);
        color: var(--lux-text);
    }
    .rc-empty__note {
        margin: 0;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }

    button.rc-cfg {
        display: block;
        width: 100%;
        padding: var(--lux-space-2) var(--lux-space-3);
        background: var(--lux-cta-bg);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        color: var(--lux-brand-black);
        font: 600 var(--lux-text-xs)/1.3 var(--lux-font-body);
        text-align: left;
    }
    .rc-cfg:hover {
        border-color: var(--lux-accent-border);
    }
</style>
