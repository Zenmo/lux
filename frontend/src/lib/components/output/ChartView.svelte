<script lang="ts">
    // -- ONE CHART, AND EVERYTHING NEEDED TO READ IT ----------------------------------------------------------
    // The picture the results column shows, lifted out of it so there is exactly one of them. Given a payload
    // and a `Sel` -- mode, chart, view, page, carrier, period -- this draws the title, the sub-line that says
    // what you are looking at, its Kengetallen, the reading tools (the shared y-axis, the CSV export, the info
    // button), the chart itself, its legends and, on a year view, the time bar.
    //
    // WHY IT IS ITS OWN COMPONENT (issue #197). The Bedrijfsportaal's chart board puts several of these side
    // by side, and the issue asks for "the exact same chart/view UI/UX as the results section of the main
    // dashboard". Two implementations of that could only drift; this is the one.
    //
    // WHAT IT DOES NOT OWN: the selection. `sel` comes in, and nothing here writes it -- the bar above
    // (ResultsBar.svelte) is the one way to change what is being looked at. The state that IS this picture's
    // own stays here: which legend rows are switched off, the zoom window, the y-lock and the CAPEX asset
    // dialog. Those belong to the picture in front of the reader and are dropped whenever it is replaced.
    //
    // HOW TALL THE GRAPHS ARE -- `fit`:
    //   'dock'   the results column: the window is fixed and the graphs give, so the fit solves for the rail
    //            (`outerEl`, which is the whole column and not just this card) and the panels take exactly
    //            the height the rest of the column leaves.
    //   'width'  a card on the portal's board: there is no rail to fit against, so height is width x ratio
    //            with the same floors, and nothing above the card is measured.
    import { tick, untrack } from "svelte"
    import { uiZoom } from "../../uiZoom.js"
    import { uiWindowRect } from "../../uiRoot"
    import ChartPanel from "./ChartPanel.svelte"
    import ChartLegend from "./ChartLegend.svelte"
    import ExportMenu from "./ExportMenu.svelte"
    import TimeBar from "./TimeBar.svelte"
    import {
        cardPhoto,
        chartsCsv,
        chartsIn,
        csvNum,
        downloadCsv,
        downloadPng,
        fileStem,
    } from "../../chartExport"
    import KeyFigures from "./KeyFigures.svelte"
    import type { KeyFigureRow } from "./keyFigures"
    import InfoPopover from "../common/InfoPopover.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import CapexConfigModal from "../input/CapexConfigModal.svelte"
    import ProfileExportDialog from "./ProfileExportDialog.svelte"
    import ScenarioExportPanel from "./ScenarioExportPanel.svelte"
    import NetloadHeatmap from "../map/NetloadHeatmap.svelte"
    import { heatScalesOf, type HeatScaleId } from "../../netloadHeatmap.js"
    import {
        defaultIncludedAssets,
        includedAssetTypes,
        servedAssetKeys,
    } from "../../capexAssets"
    import { chartInfoFor } from "../../chartInfo.js"
    import { setLiveView } from "../../map/liveClock.svelte.js"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import type { InfoText } from "../../chartInfo.js"
    import { langState } from "../../i18n/lang.svelte"
    import {
        yearBalanceOption,
        windowBalanceOption,
        profileStackOption,
        profileMembersOption,
        profileSeriesLabel,
        profileSeriesColorVar,
        sankeyOption,
        loadDurationCurveChartOf,
        netLoadOption,
        co2MonthlyOption,
        co2PieOption,
        co2TotalKg,
        kgToTon,
        co2CarrierColorVar,
        ecName,
        assetName,
        energyCostAmounts,
        energyCostsOption,
        energyCostVariant,
        capexMaintenanceOption,
        capexMaintenancePiesOption,
        capexMaintenanceVariant,
        connectionCostsOption,
        gtoComparisonOption,
        totalCostsOption,
        totalCostsSlices,
        connectionCostsVariant,
        totalCostsVariant,
        totalCostsOverTimeOption,
        totalCostsOverTimeVariants,
        totalCostsRunName,
        totalCostsLineStyle,
        totalCostsWaterfall,
        totalCostsWaterfallOption,
        WATERFALL_MAX_YEARS,
        longestAssetLifetime_yr,
        groupContractOption,
        seriesName,
        drawnYExtent,
        pinnedXWindow,
        type CostsData,
        type ProfileAxis,
    } from "../../charts.js"
    import {
        fmtMWh,
        fmt0,
        fmt1,
        fmt1f,
        fmt2f,
        fmtEur,
        fmtEurChange,
        fmtEurPrice,
        fmtPct,
    } from "../../format.js"
    import { monthsShort } from "../../charts.js"
    import { connectionCostInfo, groupContractInfo } from "../../connectionCostInfo"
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
        isLivePeriod,
        pageOpt,
        type Dim,
        type Sel,
        type DimCtx,
    } from "../../resultsBar"
    import {
        PROFILES_PERIOD_ID,
        TOTALS_PERIOD_ID,
        totalsBars,
        totalsSplitOf,
        flowLegendRows,
        gridCurveRows,
        type BarSpec,
    } from "../../resultsData"
    import type { ResultsView } from "../../resultsUi"
    import type {
        ComparedAmount,
        ConnectionCostPart,
        GridConnectionSummary,
    } from "lux-shared"
    import { CapexMaintenanceAssetType } from "lux-shared"
    import {
        liveBalanceOption,
        liveLegendRows,
        liveMemberLinesOption,
        liveRequestOf,
        liveScopeOf,
        liveStackOption,
    } from "../../liveProfiles"
    import { LiveStream } from "../../liveStream.svelte"
    import { vatState } from "../../vat.svelte"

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
        activeIds = null,
        onlegend = undefined,
    }: {
        data: ResultsView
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
        /**
         * The connections that take part in the run. A connection that is switched off is not in it, such as an
         * energy hub's own solar field while its slider is at zero. Null when unknown: then every connection of a
         * group counts.
         */
        activeIds?: ReadonlySet<string> | null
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
    /** The total-cost heading names a connection or a transformer by its id; a group's id is its coop's, which tells a reader nothing. */
    function totalCostsLabel(): string {
        return scopeKind === "coop" || !scopeId
            ? t("common.totalCosts")
            : `${t("common.totalCosts")} ${scopeId}`
    }
    /** Charts this scope cannot answer. They say what to select instead of drawing a chart. */
    const scopeDead = $derived<ReadonlySet<string>>(
        chartsNotApplicable(data.scope?.notApplicable ?? []),
    )
    // The two cost charts of one connection say it in their own branch below.
    const scopeGap = $derived.by<{ title: LabelKey; note?: LabelKey } | null>(
        () => {
            if (!scopeDead.has(sel.chart)) {
                return null
            }
            if (sel.chart === "gto") {
                return { title: "results.gto.needGroupTitle" }
            }
            return scopeKind === "node"
                ? {
                      title: "rc.scopeDead.nodeTitle",
                      note: "rc.scopeDead.nodeNote",
                  }
                : null
        },
    )
    const chartDef = $derived(chartById(sel.chart))
    const k = $derived(data.kpis)
    const timeStep = $derived(data.timeParameters?.timeStep_h ?? 0.25)
    const isFullYear = $derived(
        (data.timeParameters?.steps ?? 0)
            * (data.timeParameters?.timeStep_h ?? 0)
            >= 8760,
    )
    const ecCarriers = $derived<string[]>(
        (data.costs?.energy?.carriers ?? []).map((c) => c.carrier),
    )
    const co2Carriers = $derived<string[]>(
        (data.co2?.carriers ?? []).map((c) => c.carrier ?? ""),
    )

    /**
     * What this card is actually drawing, for a chart whose view may have pages. On Profiles this is always
     * the page -- the consumption/production pair or the net line, since both its views are paged and chosen
     * together on one View button. On every other chart there are no pages and it is the view id itself, so
     * every branch below asks this one question rather than picking apart a view and a page.
     */
    const profPage = $derived<string | null>(sel.page ?? sel.view)
    /**
     * Profielen draws one of two pictures: two stacks above each other, or the net line. Consumptie/Productie is
     * the two stacks. So is Import/Export of every carrier together: what each carrier brings in on top and what
     * it sends out below, because one net line over different carriers adds up nothing. Only electricity's
     * Import/Export is the net line.
     */
    const profStacks = $derived(
        profPage === "consprod" || (profPage === "imexp" && sel.carrier === "ALL"),
    )
    const profNet = $derived(profPage === "imexp" && !profStacks)
    /** Which of a carrier's stacks the page draws. Only every carrier together has an Import/Export stack. */
    const profReading = $derived(
        profPage === "imexp" ? "IMPORT_EXPORT" : "CONSUMPTION_PRODUCTION",
    )
    /** What the two stacks are called: what is used and produced, or for every carrier what comes in and goes out. */
    const stackNames = $derived(
        profReading === "IMPORT_EXPORT"
            ? { dem: t("common.import"), sol: t("common.export") }
            : { dem: t("common.consumption"), sol: t("common.production") },
    )
    const pageLabel = (id: string): string => {
        const o = pageOpt(id)
        return o ? optLabel(o) : id
    }

    // ---- data windows for the current selection ------------------------------------------------------------
    // The range of a year view comes from its time bar, and a zoom or pan on one of its charts moves it too.
    // Everything the column prints for Import/Export — the key figures and the Showing sentence — reads that
    // range, so the numbers can never describe a different stretch than the picture.
    let chartRange = $state<{ min: number; max: number } | null>(null)
    // Where a pan that is still going on has moved the window. The charts follow it without being rebuilt.
    let liveRange = $state<{ min: number; max: number } | null>(null)
    $effect(() => {
        void sel.chart
        void sel.view
        void sel.page
        void sel.carrier
        void sel.period
        void data
        chartRange = null
        liveRange = null
    })

    // ---- the period on screen -----------------------------------------------------------------------------------
    // Every window comes from the server: where it starts in the year, and per carrier the series it draws. A
    // peak week or day is cut out of the same year data the year chart draws, so nothing here searches for a
    // peak or cuts a day out of a week.
    const profWindow = $derived(
        (data.profiles?.windows ?? []).find(
            (window) => PROFILES_PERIOD_ID[window.period.name] === sel.period,
        ),
    )
    const profStack = $derived(
        profWindow?.stacks.find(
            (stack) =>
                stack.carrier.name === sel.carrier
                && stack.reading.name === profReading,
        ),
    )
    const profIsYear = $derived(sel.period === "jaar")
    const profAxis = $derived<ProfileAxis>({
        start_h: profWindow?.start_h ?? 0,
        hours: profWindow?.hours ?? 8760,
        resolution_h: profStack?.resolution_h ?? timeStep,
        year: profIsYear,
    })
    // Live draws the last week or day of the server's live simulation, from its own stream.
    const liveProfile = $derived(
        sel.chart === "profielen" && isLivePeriod(sel.period),
    )
    const live = new LiveStream()
    const liveWindow = $derived(sel.period === "liveDay" ? "day" : "week")
    $effect(() => {
        live.setWindow(liveWindow)
    })
    /** A transformer has only its load, so it draws the net line on both pages. */
    const liveNetOnly = $derived(profNet || data.scope?.kind === "node")
    // The stream follows WHAT is selected, not each new results answer: a run hands over a new scope object
    // for the same selection, and that must not start the stream over.
    const liveScopeKey = $derived(
        [
            data.scope?.kind ?? "model",
            data.scope?.id ?? "",
            ...(data.scope?.memberIds ?? []),
        ].join("|"),
    )
    $effect(() => {
        void liveScopeKey
        const scope = untrack(() => liveScopeOf(data.scope))
        if (!liveProfile || !dataset || !scope) {
            return
        }
        const request = liveRequestOf(
            scope,
            profPage === "imexp" ? "imexp" : "consprod",
            sel.carrier ?? "ELECTRICITY",
            liveSplit,
        )
        const id = dataset
        // A hidden tab reads nothing; coming back brings the last week again.
        const follow = () =>
            document.hidden ? live.close() : live.open(id, request)
        follow()
        document.addEventListener("visibilitychange", follow)
        return () => {
            document.removeEventListener("visibilitychange", follow)
            live.close()
        }
    })
    const liveRows = $derived.by(() => {
        void live.drawn
        return {
            consumption: liveLegendRows(live.points, "consumption"),
            production: liveLegendRows(live.points, "production"),
            net: liveLegendRows(live.points, "net"),
            count: live.points.length,
        }
    })
    /** Do the two panels draw the YEAR profile rather than a week or a day? */
    const profYearPanels = $derived(profIsYear && profStacks)
    /** The two stacks were asked for and the results hold nothing for this carrier and period. */
    const profStackGap = $derived(
        profStacks && !liveProfile && profStack == null,
    )

    // ---- per-connection split (multi-GC selection) --------------------------------------------------------
    // A selection of several connections is drawn as ONE stack: the engine builds an EnergyCoop over them and
    // the profile charts read its year results. The toggle swaps the same two charts for a stack of the members'
    // own parts of that stack — their electricity, their heat use, or their final energy and primary production —
    // which the server cuts out of the same window, so the stack and the total always describe the same stretch
    // of the year. Over the year a member's part is daily averages.
    let splitByGc = $state(false)
    /**
     * The most connections the switch is offered for. With more, the bands get too thin to read. The server
     * sends each connection's part for groups up to the same number (ProfilesChart.MAX_CONNECTIONS_APART).
     */
    const SPLIT_MAX_CONNECTIONS = 6
    /**
     * How many connections of the group count toward that limit: the ones that take part in the run. An energy
     * hub's own solar field, wind farm and battery count once their slider is raised.
     */
    const splitCount = $derived(
        (data.scope?.memberIds ?? []).filter((id) => activeIds?.has(id) ?? true)
            .length,
    )
    const splitFits = $derived(splitCount <= SPLIT_MAX_CONNECTIONS)
    /**
     * Whether the toggle is offered at all. Two connections is the floor: a "stack" of one is the aggregate with
     * extra words. More than the limit above and it is not offered either. Consumptie/Productie only, for every
     * carrier and every period: the server sends the members' parts with each stack of that page.
     */
    const canSplitGc = $derived(
        (profStack?.members.length ?? 0) > 1
            && splitFits
            && !profStackGap
            && sel.chart === "profielen"
            && profPage === "consprod",
    )
    const profMembers = $derived(profStack?.members ?? [])
    const splitOn = $derived(canSplitGc && splitByGc)
    /** The year apart per connection: the members' parts are daily averages only, so there is no quarter-hour view. */
    const splitYear = $derived(splitOn && profIsYear)
    // Live streams a group's connections apart on request under the same limit: on Consumptie/Productie for every
    // carrier, and on Import/Export as electricity's net line per connection.
    const liveCanSplit = $derived(
        liveProfile
            && (profPage === "consprod" || sel.carrier !== "ALL")
            && (data.scope?.memberIds?.length ?? 0) > 1
            && splitFits,
    )
    const liveSplit = $derived(liveCanSplit && splitByGc)
    /**
     * Whether the switch is drawn. It stands above the graphs rather than among them, so it asks here what the
     * graph area asks on its way down: a chart that can be drawn for this selection, and on live, points to split.
     */
    const splitShown = $derived(
        chartDef?.available === true
            && scopeGap == null
            && (liveProfile
                ? liveCanSplit
                  && data.scope?.kind !== "node"
                  && liveRows.count > 0
                : canSplitGc),
    )
    // A selection that stops being splittable must not leave the toggle latched on behind the reader's back:
    // the next multi-GC selection would then open split without them asking for it.
    $effect(() => {
        if (!canSplitGc && !liveCanSplit && splitByGc) {
            splitByGc = false
        }
    })

    /** Zoom only where the year is served per time step: a year of daily averages has no finer picture. */
    const yearZoomable = $derived((profStack?.resolution_h ?? 24) < 24)
    let yearQuarterHours = $state(false)
    const canSwitchYearResolution = $derived(
        sel.chart === "profielen"
            && profIsYear
            && !splitYear
            && (profStacks
                ? yearZoomable
                  && ((profStack?.consumption.totalDaily_kW.length ?? 0) > 0
                      || (profStack?.production.totalDaily_kW.length ?? 0) > 0)
                : profNet
                  && (data.yearBalanceDaily_kW?.length ?? 0) > 0),
    )
    const yearDaily = $derived(canSwitchYearResolution && !yearQuarterHours)
    // The title of a profile graph says which values it draws: daily averages, or the values per quarter
    // hour. A year that was only kept in daily averages has no switch, and its graphs are daily too.
    const drawsDaily = $derived(
        yearDaily || splitYear || (profYearPanels && !yearZoomable),
    )
    const panelHeading = (label: string): string =>
        `${label} · ${t(drawsDaily ? "rc.prof.dailyAverages" : "rc.tool.quarterHours")}`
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
    // An hour of the year as a moment, so the sentence can name the stretch the time bar is showing.
    function stampAt(hour: number): string {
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
    const rangeWords = $derived(
        chartRange
            ? `${stampAt(chartRange.min)} – ${stampAt(chartRange.max)}`
            : "",
    )

    // ---- Totals ---------------------------------------------------------------------------------------------
    // The period and split the menu stands on, as the server sends it: the two sides with their parts.
    const totalsPeriodTotal = $derived(
        sel.chart === "aansluitingen"
            ? (data.totals?.periodTotals ?? []).find(
                  (total) =>
                      TOTALS_PERIOD_ID[total.period.name] === sel.period
                      && total.split.name
                          === totalsSplitOf(sel.carrier, sel.view),
              )
            : undefined,
    )
    const totSpecs = $derived<BarSpec[]>(totalsBars(totalsPeriodTotal))
    const totMax = $derived(Math.max(1e-9, ...totSpecs.map((b) => b.total_MWh)))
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
    const gridCurves = $derived(
        sel.chart === "netbelasting"
            ? gridCurveRows(data.netLoad, gridPeriod)
            : [],
    )
    const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
    const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
    const capDelKnown = $derived(data.netLoad?.deliveryCapacityKnown ?? false)
    const capFeedKnown = $derived(data.netLoad?.feedinCapacityKnown ?? false)
    const gridFigures = $derived(
        loadDurationCurveChartOf(data.netLoad, gridPeriod),
    )
    const hDec = (v: number): string =>
        v >= 10 || v <= 0 ? fmtMWh(v) : fmt1f(v)
    let heatScale = $state<HeatScaleId>("LARGEST_PEAK")
    /** The scales the server offers this selection; a choice it does not offer falls back to the first. */
    const heatScales = $derived(heatScalesOf(data.netLoadHeatmap))
    const shownHeatScale = $derived<HeatScaleId>(
        heatScales.includes(heatScale)
            ? heatScale
            : (heatScales[0] ?? "LARGEST_PEAK"),
    )

    // The zoomed x range of a week or day view lives here, not in the chart, so the two panels of
    // Consumptie/Productie show the same stretch. Any change of what is being drawn drops it — a range from
    // last week's curve means nothing here.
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
    // Zoom and pan follow the picture in front of them. On the YEAR profile that means they follow
    // `storeTotalAssetFlows`: a stack of daily averages has no finer picture to zoom into, so there is no zoom.
    const profZoomable = $derived(
        sel.chart === "profielen"
            && (profNet || (profStacks && !profStackGap))
            && (!profYearPanels || yearZoomable),
    )
    const yearWindowed = $derived(profZoomable && profIsYear)
    const yearRange = $derived(liveRange ?? chartRange)
    // Reading a whole year of values per time step is slow, so it waits until a month or less is on screen.
    const READ_MAX_SPAN_H = 31 * 24
    const yearReading = $derived(
        !yearWindowed
            || yearDaily
            || splitYear
            || (chartRange ? chartRange.max - chartRange.min : 8760)
                <= READ_MAX_SPAN_H,
    )
    function onYearWindow(
        w: { min: number; max: number } | null,
        live: boolean,
    ): void {
        if (live) {
            liveRange = w
        } else {
            liveRange = null
            chartRange = w
        }
    }
    const onWeekWindow = (w: { min: number; max: number } | null): void => {
        xWindow = w
    }
    // The plot edges of the chart just above the time bar, so the handles line up with it.
    let barEdges = $state({ left: 90, right: 16 })

    // ---- Flows ----------------------------------------------------------------------------------------------
    const flowRows = $derived(
        sel.chart === "sankey" ? flowLegendRows(data.sankey) : [],
    )

    // ---- CO2 / costs ---------------------------------------------------------------------------------------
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
    // The energy costs of the chosen carrier, with or without VAT as the view says.
    const vatView = $derived(vatState.included ? "inclVat" : "exclVat")
    const energyAmounts = $derived(
        energyCostAmounts(
            energyCostVariant(data.costs?.energy, vatView),
            ecEffective,
        ),
    )
    let capexConfigOpen = $state(false)
    let capexIncluded = $state<string[]>(defaultIncludedAssets())
    // The ticked asset types, as the shared type takes them for its sums.
    const tickedAssets = $derived(
        capexIncluded.map((name) => CapexMaintenanceAssetType.valueOf(name)),
    )
    let assetSel = $state<string>("Totaal")
    const capexServed = $derived<string[]>(
        servedAssetKeys(data.costs?.capexMaintenance?.assets),
    )
    const assetTypes = $derived<string[]>(
        includedAssetTypes(data.costs?.capexMaintenance?.assets, capexIncluded),
    )
    const assetEffective = $derived<string>(
        assetSel === "Totaal" || assetTypes.includes(assetSel)
            ? assetSel
            : "Totaal",
    )
    // The amounts of what is chosen: one asset type, or the ticked asset types together.
    const capexShown = $derived(
        capexMaintenanceVariant(data.costs?.capexMaintenance, vatView),
    )
    const capexAmounts = $derived(
        assetEffective === "Totaal"
            ? capexShown?.tickedAssets(tickedAssets)
            : capexShown?.assets.find(
                  (asset) => asset.asset.name === assetEffective,
              )?.amounts,
    )

    // The two GRIDCONNECTION-scope cost charts. No fetch of their own any more: at connection scope the
    // payload already carries them, because the whole column is one read per scope. When the scope cannot
    // produce them the `scope` block says so and the chart row strikes them through, so reaching this code
    // with a null block means "connection selected, but the engine served no costs" — an honest empty state.
    const gcCosts = $derived<CostsData | null>(data.costs ?? null)
    const isEnergyHub = $derived(data.scope?.energyHub === true)
    const gtoShown = $derived(isEnergyHub && sel.page === "tariffGto")
    const connectionVariant = $derived(connectionCostsVariant(gcCosts?.connection, vatView) ?? null)
    const connectionGtoVariant = $derived(connectionCostsVariant(gcCosts?.connectionGto, vatView) ?? null)
    const connectionShown = $derived(gtoShown ? connectionGtoVariant : connectionVariant)
    const totalShown = $derived(
        totalCostsVariant(
            gtoShown ? gcCosts?.totalGto : gcCosts?.total,
            vatView,
        ) ?? null,
    )
    const totalRuns = $derived(
        totalCostsOverTimeVariants(gcCosts?.totalOverTime, vatView),
    )
    const currentRun = $derived(totalRuns.find((run) => run.run.name === (gtoShown ? "CURRENT_WITH_GTO" : "CURRENT")))
    const againstRun = $derived(totalRuns.find((run) => run.run.name === "ORIGINAL"))
    const comparable = $derived(currentRun !== undefined && againstRun !== undefined)
    const compareShown = $derived(sel.chart === "totalCosts" && sel.view === "costPayback" && comparable)
    const waterfallShown = $derived(sel.chart === "totalCosts" && sel.view === "costWaterfall")
    let waterfallHorizon = $state<number | null>(null)
    let waterfallStep = $state(1)
    const totalWaterfall = $derived(totalCostsWaterfall(capexShown?.assets ?? [], totalShown?.energy_eurpyr ?? 0, totalShown?.connection_eurpyr ?? 0, waterfallHorizon))
    $effect(() => {
        void sel.chart
        void sel.view
        void scopeKind
        void scopeId
        waterfallHorizon = null
        waterfallStep = 1
    })
    const comparedRuns = $derived(
        totalRuns.filter((run) => run === currentRun || run === againstRun),
    )
    const withGto_eur = $derived(
        (connectionGtoVariant?.total.scenario_eur ?? 0)
            + (connectionGtoVariant?.smallConnections_eur ?? 0),
    )
    const withoutGto_eur = $derived(
        connectionVariant?.total.scenario_eur ?? 0,
    )

    // The direction of the group contract the view picked.
    const groupContract = $derived(
        sel.view === "teruglevering"
            ? data.groupContract?.feedin
            : data.groupContract?.delivery,
    )

    // ---- exports --------------------------------------------------------------------------------------------------
    const scenarioStem = $derived(fileStem(scenarioName || "export"))
    function exportQuarterHourCsv(): void {
        const src = data.yearBalance_kW || []
        const step = timeStep
        const lines = new Array<string>(src.length)
        for (let i = 0; i < src.length; i++) {
            lines[i] =
                `${csvNum(i * step)},${csvNum(src[i])},${src[i] < 0 ? "teruglevering" : "afname"}`
        }
        downloadCsv(
            "uur_van_jaar,netto_kW,richting\r\n" + lines.join("\r\n"),
            `lux-kwartierwaarden-balans-${scenarioStem}.csv`,
        )
    }
    function exportGcCsv(): void {
        const cols: ReadonlyArray<[keyof GridConnectionSummary, string]> = [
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
        downloadCsv(
            header + "\r\n" + body,
            `lux-aansluitingen-${scenarioStem}.csv`,
        )
    }
    const exportStem = $derived(
        fileStem(
            `lux-${cellValue("mode", sel, ctx)}-${chartDef ? t(chartDef.labelKey) : sel.chart}-${scenarioName || "export"}`,
        ),
    )
    async function exportPhoto(): Promise<void> {
        const card = cardEl
        const title = chartDef
            ? `${cellValue("mode", sel, ctx)} · ${t(chartDef.labelKey)}`
            : ""
        const photo = card ? await cardPhoto(card, title, sentTitle) : null
        if (photo) {
            downloadPng(photo, `${exportStem}.png`)
        }
    }
    // Asked when the export menu opens. Totals exports the connection table, which only the area has; a single
    // connection or a building total exports its own quarter-hour balance instead.
    function exportActions(): {
        data: (() => void) | null
        photo: (() => void) | null
    } {
        const card = cardEl
        const drawn = card ? chartsIn(card).length > 0 : false
        let dataAction: (() => void) | null = null
        if (sel.chart === "profielen") {
            dataAction = canExportProfiles ? () => (exportOpen = true) : null
        } else if (sel.chart === "aansluitingen") {
            dataAction = isAreaScope ? exportGcCsv : exportQuarterHourCsv
        } else if (sel.view === "heatmap") {
            dataAction = exportQuarterHourCsv
        } else if (drawn && card) {
            dataAction = () => {
                const text = chartsCsv(card)
                if (text) {
                    downloadCsv(text, `${exportStem}.csv`)
                }
            }
        }
        return {
            data: dataAction,
            photo: drawn ? () => void exportPhoto() : null,
        }
    }

    // ---- key figures ------------------------------------------------------------------------------------------
    // `featured` marks the figures that ARE the chart; `KeyFigures` gives those a card at the top
    // of the view and folds the rest away (issue #218). The mark is set here, per chart, because the choice is
    // editorial — which number a reader of THIS picture should not have to look for — and only these branches
    // know what the rows mean.
    /** A euro amount with, where the model keeps one, the current situation and the difference with it. */
    function comparedEur(
        amount: ComparedAmount | undefined,
    ): Pick<KeyFigureRow, "value" | "reference" | "delta" | "deltaTone"> {
        if (amount?.currentSituation_eur == null) {
            return { value: fmtEur(amount?.scenario_eur) }
        }
        // A difference that shows as zero euro gets no colour.
        const showsAsZero = Math.round(amount.change_eur ?? 0) === 0
        return {
            value: fmtEur(amount.scenario_eur),
            reference: fmtEur(amount.currentSituation_eur),
            delta: fmtEurChange(amount.change_eur),
            deltaTone:
                showsAsZero || amount.changeIsFavourable == null
                    ? undefined
                    : amount.changeIsFavourable
                      ? "good"
                      : "bad",
        }
    }
    const kfRows = $derived.by<KeyFigureRow[]>(() => {
        const c = sel.chart
        if (c === "profielen") {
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
                    value: fmt1(gridFigures?.peakDelivery_kW ?? 0),
                    unit: "kW",
                    featured: true,
                },
                {
                    label: t("common.peakFeedin"),
                    value: fmt1(gridFigures?.peakFeedin_kW ?? 0),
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
                    value: fmt1(gridFigures?.deliveryLimitUsed_pct ?? 0),
                    unit: "%",
                })
            }
            if (hasFeed) {
                rows.push({
                    label: t("rc.grid.exportLimitUsed"),
                    value: fmt1(gridFigures?.feedinLimitUsed_pct ?? 0),
                    unit: "%",
                })
            }
            if (hasDel) {
                rows.push({
                    label: t("rc.grid.timeOverImport"),
                    value: hDec(gridFigures?.overDeliveryLimit_h ?? 0),
                    unit: t("chart.ldc.hourSuffix"),
                })
            }
            if (hasFeed) {
                rows.push({
                    label: t("rc.grid.timeOverExport"),
                    value: hDec(gridFigures?.overFeedinLimit_h ?? 0),
                    unit: t("chart.ldc.hourSuffix"),
                })
            }
            return rows
        }
        if (c === "co2" && co2Carriers.length > 0) {
            return [
                {
                    label: t("results.co2.kpiLabel"),
                    value: fmt2f(kgToTon(co2TotalKg(data.co2, co2Effective))),
                    unit: "ton",
                    featured: true,
                },
            ]
        }
        if (c === "energyCosts" && ecCarriers.length > 0 && energyAmounts) {
            return [
                {
                    label: t("results.costs.importCosts"),
                    ...comparedEur(energyAmounts.importCosts),
                    featured: true,
                },
                {
                    label: t("results.costs.exportRevenue"),
                    ...comparedEur(energyAmounts.exportRevenue),
                    featured: true,
                },
                {
                    label: t("results.costs.netEnergy"),
                    ...comparedEur(energyAmounts.netCosts),
                    featured: true,
                },
            ]
        }
        if (c === "capexMaintenance" && capexServed.length > 0 && capexAmounts) {
            const perYear = t("results.unit.perYear")
            const years = t("results.unit.year")
            const total = assetEffective === "Totaal"
            const asset = capexShown?.assets.find(
                (candidate) => candidate.asset.name === assetEffective,
            )
            const parts = {
                n: fmt0(assetTypes.length),
            }
            const sumOf = (
                formula: LabelKey,
                storageFormula: LabelKey,
                perAsset: number | null | undefined,
                perKW: number | null | undefined,
                perKWh: number | null | undefined,
                perKWDecimals: number,
                amount: number | null | undefined,
            ): InfoText => {
                const count = asset?.count
                const capacity = asset?.capacity_kW
                const storage = asset?.storageCapacity_kWh
                if (count == null || capacity == null || perAsset == null || perKW == null) {
                    return { what: t(formula), note: tf("info.capex.step.total", { amount: fmtEur(amount) }) }
                }
                if (storage != null && storage > 0 && perKWh != null) {
                    return {
                        what: t(storageFormula),
                        note: tf("info.capex.sumStorage", { count: fmt0(count), perAsset: fmtEurPrice(perAsset, 0), capacity: fmt1(capacity), perKW: fmtEurPrice(perKW, perKWDecimals), storage: fmt1(storage), perKWh: fmtEurPrice(perKWh, perKWDecimals), amount: fmtEur(amount) }),
                    }
                }
                return {
                    what: t(formula),
                    note: tf("info.capex.sum", { count: fmt0(count), perAsset: fmtEurPrice(perAsset, 0), capacity: fmt1(capacity), perKW: fmtEurPrice(perKW, perKWDecimals), amount: fmtEur(amount) }),
                }
            }
            const rows: KeyFigureRow[] = [
                {
                    label: t("results.capex.investment"),
                    ...comparedEur(capexAmounts.investment),
                    info: total
                        ? tf("info.capex.investment.total", {
                              ...parts,
                              amount: fmtEur(capexAmounts.investment.scenario_eur),
                          })
                        : sumOf("info.capex.investment.formula", "info.capex.investment.formulaStorage", asset?.investmentPerAsset_eur, asset?.investmentPerKW_eurpkW, asset?.investmentPerKWh_eurpkWh, 0, capexAmounts.investment.scenario_eur),
                    featured: true,
                },
                {
                    label: t("results.capex.maintenancePerYear"),
                    ...comparedEur(capexAmounts.maintenancePerYear),
                    unit: perYear,
                    info: total
                        ? tf("info.capex.maintenance.total", {
                              ...parts,
                              amount: fmtEur(capexAmounts.maintenancePerYear.scenario_eur),
                          })
                        : sumOf("info.capex.maintenance.formula", "info.capex.maintenance.formulaStorage", asset?.maintenancePerAsset_eurpyr, asset?.maintenancePerKW_eurpkWpyr, asset?.maintenancePerKWh_eurpkWhpyr, 2, capexAmounts.maintenancePerYear.scenario_eur),
                    featured: true,
                },
            ]
            if (total) {
                rows.push({
                    label: t("results.capex.costsPerYear"),
                    value: fmtEur(capexAmounts.costsPerYear_eurpyr),
                    unit: perYear,
                    info: tf("info.capex.costsPerYear.total", {
                        ...parts,
                        amount: fmtEur(capexAmounts.costsPerYear_eurpyr),
                    }),
                })
                return rows
            }
            rows.push(
                {
                    label: t("results.capex.lifetime"),
                    value: fmt1(capexAmounts.lifetime_yr),
                    unit: years,
                },
                {
                    label: t("results.capex.costsPerYear"),
                    value: fmtEur(capexAmounts.costsPerYear_eurpyr),
                    unit: perYear,
                    info: tf("info.capex.costsPerYear.one", {
                        investment: fmtEur(capexAmounts.investment.scenario_eur),
                        lifetime: fmt1(capexAmounts.lifetime_yr),
                        maintenance: fmtEur(capexAmounts.maintenancePerYear.scenario_eur),
                        amount: fmtEur(capexAmounts.costsPerYear_eurpyr),
                    }),
                },
                {
                    label: t("results.capex.costsOverLifetime"),
                    value: fmtEur(capexAmounts.costsOverLifetime_eur),
                },
            )
            return rows
        }
        if (c === "connectionCosts" && connectionShown) {
            // Standaard: the four cost parts as small cards, two by two, and the total on a row of its own. GTO:
            // the totals with and without a group contract; the small connections and the GTO itself go behind
            // the fold.
            const cc = connectionShown
            // Each cost part says behind its info icon which amounts and prices it follows from.
            const partRow = (
                part: ConnectionCostPart["name"],
                label: LabelKey,
                featured: boolean,
            ): KeyFigureRow => ({
                label: t(label),
                ...comparedEur(
                    cc.parts.find((candidate) => candidate.part.name === part)
                        ?.amount,
                ),
                unit: t("results.unit.perYear"),
                info: connectionCostInfo(cc, part),
                featured,
                compact: true,
            })
            if (cc.billing.name === "GROUP_CONTRACT") {
                const gto_eur = cc.total.scenario_eur ?? 0
                const rows: KeyFigureRow[] = [
                    {
                        label: t("results.conn.withGto"),
                        value: fmtEur(withGto_eur),
                        unit: t("results.unit.perYear"),
                        info: groupContractInfo(cc),
                        featured: true,
                    },
                    {
                        label: t("results.conn.withoutGroupContract"),
                        value: fmtEur(withoutGto_eur),
                        unit: t("results.unit.perYear"),
                        info: t("info.connCosts.group.without"),
                        featured: true,
                    },
                ]
                if (cc.smallConnectionCount != null && cc.smallConnections_eur != null) {
                    rows.push(
                        {
                            label: tf("results.conn.smallConnections", {
                                n: fmt0(cc.smallConnectionCount),
                            }),
                            value: fmtEur(cc.smallConnections_eur),
                            unit: t("results.unit.perYear"),
                            info: t("info.connCosts.group.small"),
                            featured: false,
                        },
                        {
                            label: t("results.conn.gtoTotal"),
                            value: fmtEur(gto_eur),
                            unit: t("results.unit.perYear"),
                            featured: false,
                        },
                    )
                }
                return rows
            }
            return [
                partRow("PHYSICAL_CONNECTION", "results.conn.physical", true),
                partRow("FIXED_CONTRACT", "results.conn.fixedContract", true),
                partRow("TRANSPORT", "results.conn.transport", true),
                partRow("MONTHLY_PEAKS", "results.conn.monthlyPeaks", true),
                {
                    label: t("common.total"),
                    ...comparedEur(cc.total),
                    unit: t("results.unit.perYear"),
                    featured: true,
                    wide: true,
                },
            ]
        }
        if (c === "totalCosts" && totalShown) {
            const tc = totalShown
            const perYear = t("results.unit.perYear")
            if (waterfallShown) {
                return [
                    {
                        label: tf("results.totalWaterfall.totalAfter", { years: totalWaterfall.lastYear }),
                        value: fmtEur(totalWaterfall.total_eur),
                        featured: true,
                    },
                    {
                        label: t("results.totalWaterfall.perYear"),
                        value: fmtEur(tc.total_eurpyr),
                        unit: perYear,
                        featured: true,
                    },
                ]
            }
            if (compareShown) {
                if (!currentRun || !againstRun) {
                    return []
                }
                const payback = currentRun.payback(againstRun)
                // Each figure says behind its info icon which amounts it follows from.
                const numbers = {
                    investment: fmtEur(payback.addedInvestment_eur),
                    saving: fmtEur(payback.savingPerYear_eurpyr),
                    years: fmt1(payback.paybackTime_yr),
                    lifetime: fmt0(payback.years_yr),
                }
                return [
                    {
                        label: t("results.capex.payback"),
                        value: fmt1(payback.paybackTime_yr),
                        unit: t("results.unit.year"),
                        info: tf(
                            payback.paybackTime_yr == null
                                ? "info.capex.notEarnedBack"
                                : "info.capex.payback",
                            numbers,
                        ),
                        featured: true,
                    },
                    {
                        label: t("results.capex.returnPerYear"),
                        value: fmtPct(payback.returnPerYear_fr),
                        info: tf("info.capex.returnPerYear", numbers),
                        featured: true,
                    },
                    {
                        label: t("results.capex.returnOverLifetime"),
                        value: fmtPct(payback.returnOverLifetime_fr),
                        info: tf("info.capex.returnOverLifetime", numbers),
                    },
                    {
                        label: t("results.capex.addedInvestment"),
                        value: fmtEur(payback.addedInvestment_eur),
                        info: t("info.capex.addedInvestment"),
                    },
                    {
                        label: t("results.capex.savingPerYear"),
                        value: fmtEur(payback.savingPerYear_eurpyr),
                        unit: perYear,
                        info: t("info.capex.savingPerYear"),
                    },
                ]
            }
            return [
                {
                    label: t("chart.totalCosts.energy"),
                    value: fmtEur(tc.energy_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                    compact: true,
                },
                {
                    label: t("common.gridConnectionCosts"),
                    value:
                        tc.connection_eurpyr == null
                            ? t("results.conn.unknown")
                            : fmtEur(tc.connection_eurpyr),
                    unit:
                        tc.connection_eurpyr == null
                            ? undefined
                            : t("results.unit.perYear"),
                    featured: true,
                    compact: true,
                },
                {
                    label: t("results.chartTitle.capexMaintenance"),
                    value: fmtEur(tc.capexMaintenance_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                    compact: true,
                },
                {
                    label: t("common.totalCosts"),
                    value: fmtEur(tc.total_eurpyr),
                    unit: t("results.unit.perYear"),
                    featured: true,
                    wide: true,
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
     * `flow` — the same keys `chartH` uses), and the `legendFor` snippet renders each group
     * right beneath its own chart. `legendRows` below flattens them again for the search index, which has no
     * panels and only wants the names.
     */
    const legendGroups = $derived.by<Record<string, LegRow[]>>(() => {
        const c = sel.chart
        const g: Record<string, LegRow[]> = {}
        if (c === "profielen") {
            if (profStacks && profStack) {
                if (splitOn) {
                    // One row per connection, in SELECTION order — the same order the stack and the palette use,
                    // so a row's swatch is the band directly above it. `lap` repeats the chart's dash cue on the
                    // swatch once the ten hues wrap. BOTH panels draw the same members, so both carry the rows.
                    const rows: LegRow[] = profMembers.map((m, i) => ({
                        label: m.label,
                        colorVar: `--dv-gc-${(i % 10) + 1}`,
                        lap: Math.floor(i / 10),
                        toggle: seriesName.member(m.id),
                    }))
                    g.dem = rows
                    g.sol = rows
                } else {
                    // A stack names its series in the order the server sends them — the order the stack is built
                    // in — so a row's swatch is the band it names. Demand and supply are two charts, so each side
                    // is its own group.
                    for (const kind of ["consumption", "production"] as const) {
                        const side =
                            kind === "consumption"
                                ? profStack.consumption
                                : profStack.production
                        g[kind === "consumption" ? "dem" : "sol"] =
                            side.series.map((series) => ({
                                label: profileSeriesLabel(series),
                                colorVar: profileSeriesColorVar(series),
                                toggle: profileSeriesLabel(series),
                            }))
                    }
                }
            }
            if (profNet) {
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
                toggle: seriesName.ldc(cv.period),
            }))
            // The same colour and line as the limit on the chart: solid when contracted, dashed when estimated.
            if (capDel != null && capDel > 0) {
                rows.push({
                    label: seriesName.capDelivery(capDelKnown),
                    cls: capDelKnown ? "rc-mark--line" : "rc-mark--dash",
                    colorVar: "--dv-cap",
                    toggle: seriesName.capDelivery(capDelKnown),
                })
            }
            if (capFeed != null && capFeed > 0) {
                rows.push({
                    label: seriesName.capFeedin(capFeedKnown),
                    cls: capFeedKnown ? "rc-mark--line" : "rc-mark--dash",
                    colorVar: "--dv-cap",
                    toggle: seriesName.capFeedin(capFeedKnown),
                })
            }
            g.grid = rows
            return g
        }
        if (c === "sankey") {
            // Only the absolute number — the percentage column is off.
            g.flow = flowRows.map((r) => ({
                label: r.label,
                colorVar: r.colorVar,
                value: `${fmtMWh(r.mwh)} MWh`,
            }))
            return g
        }
        if (c === "gto" && groupContract) {
            g.gto = [
                ...(groupContract.currentSituation
                    ? [
                          {
                              label: seriesName.currentSituation(),
                              colorVar: "--dv-cat-1",
                              toggle: seriesName.currentSituation(),
                          },
                      ]
                    : []),
                {
                    label: seriesName.scenario(),
                    colorVar: "--dv-cat-4",
                    toggle: seriesName.scenario(),
                },
            ]
            return g
        }
        if (c === "energyCosts") {
            const importCosts = t("results.costs.importCosts")
            const exportRevenue = t("results.costs.exportRevenue")
            const netCosts = t("chart.series.netEnergyCosts")
            g.energyCosts = [
                {
                    label: importCosts,
                    colorVar: "--dv-cat-1",
                    toggle: importCosts,
                },
                {
                    label: exportRevenue,
                    colorVar: "--dv-cat-4",
                    toggle: exportRevenue,
                },
                {
                    label: netCosts,
                    cls: "rc-mark--line",
                    colorVar: "--dv-net",
                    toggle: netCosts,
                },
            ]
            return g
        }
        if (c === "totalCosts" && !compareShown) {
            g.totalCosts = totalCostsSlices(totalShown).map((slice) => ({
                label: slice.name,
                colorVar: slice.colorVar,
                toggle: slice.name,
                share: slice.share_pct == null ? "" : `${fmt1(slice.share_pct)} %`,
            }))
            return g
        }
        if (c === "totalCosts") {
            g.totalCosts = comparedRuns.map((run) => {
                const style = totalCostsLineStyle(run)
                const name = totalCostsRunName(run.run.name)
                return {
                    label: name,
                    cls: style.lineType === "solid" ? "rc-mark--line" : "rc-mark--dash",
                    colorVar: style.colorVar,
                    toggle: name,
                }
            })
            return g
        }
        if (c === "co2" && co2Effective === "Totaal") {
            g.co2 = (data.co2?.carriers ?? []).map((carrier) => {
                const name = ecName(carrier.carrier ?? "?")
                return {
                    label: name,
                    colorVar: co2CarrierColorVar(carrier.carrier ?? ""),
                    toggle: name,
                    value: `${fmt2f(kgToTon(carrier.total_kg))} ton`,
                    share:
                        carrier.share_pct == null
                            ? ""
                            : `${fmt1(carrier.share_pct)} %`,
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
    // The series under a hovered legend row. Its chart greys out the other series, unless the row is switched off.
    let legendHover = $state<string | null>(null)
    const focusSeries = $derived(
        legendHover && !isOff(legendHover) ? legendHover : null,
    )
    /**
     * One profile panel's option — the chain the two panels below already used, now in one place so
     * consumption and production are guaranteed to build through the same branch.
     */
    // `xWindow` is the pair's shared zoom, in the chart's own x units, so the week and day axes step down to
    // the clock on a drag exactly as the year axis does. The year branch reads `chartRange` instead: its
    // window comes from the time bar under the view.
    function profOption(
        kind: "consumption" | "production",
    ): Record<string, unknown> {
        const side =
            kind === "consumption"
                ? profStack?.consumption
                : profStack?.production
        if (splitOn) {
            // The members' parts come at their own resolution: daily over the year, where the stack itself may
            // be finer. The tooltip's total is then the side's daily total.
            const resolution_h =
                profMembers[0]?.resolution_h ?? profAxis.resolution_h
            const daily = resolution_h !== profStack?.resolution_h
            return profileMembersOption(
                profMembers,
                kind,
                (daily ? side?.totalDaily_kW : side?.total_kW) ?? [],
                { ...profAxis, resolution_h },
                profYearPanels ? chartRange : xWindow,
            )
        }
        if (profYearPanels) {
            return profileStackOption(side, profAxis, yearDaily, chartRange)
        }
        return profileStackOption(side, profAxis, false, xWindow)
    }

    /**
     * The two profile options as the panels draw them. Both are built here exactly once: the panels get the
     * result, not the builder.
     *
     * Both graphs are always there. A selection without production, or without consumption, gets an empty
     * graph on that side, so the pair looks the same for every selection.
     */
    const profPair = $derived.by(() => {
        if (sel.chart !== "profielen" || !profStacks) {
            return null
        }
        return {
            dem: profOption("consumption"),
            sol: profOption("production"),
        }
    })
    const drawsSeries = (option: Record<string, unknown>): boolean =>
        Array.isArray(option.series) && option.series.length > 0

    // One y-axis for consumption and production, or each its own. By default both panels get 0..the same
    // maximum, so the smaller half is visibly smaller. The button turns that off, and each panel then scales
    // to its own maximum, which reads the SHAPE of each half most sharply. Live works the same way: its stream
    // keeps both kinds of y-axis as the picture moves, and the panels take the one chosen here.
    let yLock = $state(true)
    /**
     * Only lockable when both graphs have something to line up. An empty graph always follows the other. On live,
     * that is when the stream has brought bands for both sides; its net line has no pair.
     */
    const canLockY = $derived(
        liveProfile
            ? !liveNetOnly
                  && liveRows.consumption.length > 0
                  && liveRows.production.length > 0
            : profPair != null
                  && drawsSeries(profPair.dem)
                  && drawsSeries(profPair.sol),
    )
    /**
     * The live pair is waiting for its stream. The stream starts over for another selection, page or carrier,
     * for the switch per connection and on a return to the tab, and has nothing to draw until its first points.
     */
    const livePairLoading = $derived(
        liveProfile && !liveNetOnly && liveRows.count === 0,
    )
    // When the pair goes away (chart switched), it comes back aligned again. A live pair that is only waiting for
    // its stream has not gone away, so the reader's choice stays.
    $effect(() => {
        if (!canLockY && !yLock && !livePairLoading) {
            yLock = true
        }
    })
    /**
     * With one y-axis, both panels fit their axis around the same points: the lowest and the highest of the
     * two, over the stretch on screen. Both round it the same way, so their grid lines line up too.
     */
    const pairExtent = $derived.by(() => {
        if (!yLock || !profPair) {
            return null
        }
        const zoom = profZoomable
            ? profYearPanels
                ? yearRange
                : xWindow
            : null
        const extents = [profPair.dem, profPair.sol]
            .map((one) =>
                drawnYExtent(one, zoom ?? pinnedXWindow(one), hiddenSeries),
            )
            .filter(
                (extent): extent is { min: number; max: number } =>
                    extent != null,
            )
        if (extents.length === 0) {
            return null
        }
        return {
            min: Math.min(...extents.map((extent) => extent.min)),
            max: Math.max(...extents.map((extent) => extent.max)),
        }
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
        legendHover = null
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
        pwOfftake: "rc.short.peakWeekOfftake",
        pwFeedin: "rc.short.peakWeekFeedin",
        pdOfftake: "rc.short.peakDayOfftake",
        pdFeedin: "rc.short.peakDayFeedin",
    }

    const SENT_STEPS = [{ short: false }, { short: true }] as const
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
                text: (
                    (isLivePeriod(sel.period) ? `${t("rc.view.live")} ` : "")
                    + word(sel.period, cellValue("period", sel, ctx))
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
                lh = Math.max(lh, (tok as HTMLElement).offsetHeight)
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
     * Panels here therefore never get an independent height — equal frames, equal reading.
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
            // Both graphs of the pair are always drawn, also when one of them is empty, so both claim height.
            // Live had a third budget of its own, for the three panels it used to stack at once. It has the same
            // two readings as Jaarsimulatie now — the pair, or the net line — so it has the same two budgets.
            if (profNet) {
                return evenSpec(["net"], 0.425)
            }
            return evenSpec(["dem", "sol"], 0.525)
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
        co2: 0.5,
        capexMaintenance: 0.5,
        capexPies: 0.75,
        energyCosts: 0.5,
        connectionCosts: 0.5,
        totalCosts: 0.55,
        totalCostsOverTime: 0.55,
        totalWaterfall: 0.55,
        heatmap: 0.6,
        gto: 0.5,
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
        const key = sel.view === "heatmap" ? "heatmap" : sel.chart === "capexMaintenance" && assetEffective === "Totaal" ? "capexPies" : compareShown ? "totalCostsOverTime" : waterfallShown ? "totalWaterfall" : sel.chart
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
        const screenBelowTop =
            uiWindowRect().bottom - root.getBoundingClientRect().top
        const spaceBelowTop = screenBelowTop / uiZoom()
        const railH = dock
            ? dock.clientHeight
            : Math.max(420, spaceBelowTop - 12)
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
    const chartInfo = $derived(chartDef ? chartInfoFor(sel) : undefined)
    /** The popover names the view being shown, not the chart's registry title, which may describe another view. */
    const infoTitle = $derived.by(() => {
        if (!chartDef) {
            return ""
        }
        const view = sentTitle.replace(/\.$/, "")
        return view ? `${t(chartDef.labelKey)} – ${view}` : t(chartDef.labelKey)
    })


    /**
     * Profielen only, where the AnyLogic menu lived. Gated on there being something to write, not on the chart
     * alone: a scope with no series at all would open a dialog whose every row is disabled.
     */
    const canExportProfiles = $derived(
        sel.chart === "profielen"
            && ((data.yearBalance_kW?.length ?? 0) > 0
                || (data.profiles?.carrierBalances?.length ?? 0) > 0),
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

    $effect(() => {
        if (fit !== "dock" || previewing) {
            return
        }
        const live = liveProfile
        untrack(() => setLiveView(live))
    })
    $effect(() => () => {
        if (fit === "dock") {
            setLiveView(false)
        }
    })

    // Live has nothing drawn to export.
    const canExport = $derived(!liveProfile)

    let toolsWidth = $state(0)
    const canSwitchVat = $derived(sel.chart === "energyCosts" || sel.chart === "connectionCosts" || sel.chart === "capexMaintenance" || sel.chart === "totalCosts")
    const hasTools = $derived(
        canLockY
            || canSwitchYearResolution
            || canExport
            || chartInfo != null,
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
                {@html icon(chartIconOf(sel.chart), 22)}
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
            {#if canSwitchVat}
                <div class="rc-vat" data-testid="vat-toggle">
                    <SegmentedControl
                        size="sm"
                        ariaLabel={t("rc.vat")}
                        value={vatState.included ? "incl" : "excl"}
                        onselect={(v) => (vatState.included = v === "incl")}
                        options={[
                            { value: "excl", label: t("rc.view.exclVat") },
                            { value: "incl", label: t("rc.view.inclVat") },
                        ]}
                    />
                </div>
            {/if}
        </header>

        <!-- THE KENGETALLEN, FIRST THING UNDER THE TITLE (issue #218). They used to close the card, below the
           graphs and their legends, where they had to be scrolled to and looked for. Above everything the
           reader passes on the way to the picture — the reading tools included — they are simply seen. What
           the tools do is act on the graphs, so nothing is lost by the numbers going in front of them.
           `scheduleFit` because the fold changes this card's height, and the graphs are fitted around it. -->
        {#if sel.chart === "capexMaintenance" && data.costs?.capexMaintenance && capexServed.length > 0}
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
            <div class="rc-scale">
                <SegmentedControl
                    layout="wrap"
                    size="sm"
                    ariaLabel={t("results.capex.assetGroup")}
                    value={assetEffective}
                    onselect={(v) => (assetSel = v as string)}
                    options={[...assetTypes, "Totaal"].map((opt) => ({
                        value: opt,
                        label:
                            opt === "Totaal"
                                ? t("common.total")
                                : assetName(opt),
                    }))}
                />
            </div>
        {/if}
        <KeyFigures rows={kfRows} onlayout={scheduleFit} />

        <!-- THE SWITCH PER CONNECTION, ABOVE THE GRAPHS AT THE RIGHT. It acts on every graph below it, so it stands
           over all of them and outside their frame. Inside the frame the body would open with it, and the reading
           tools would lose the title line of the first graph. -->
        {#if splitShown}
            <label class="rc-split" data-testid="prof-split-toggle">
                <input type="checkbox" bind:checked={splitByGc} />
                <span class="rc-split__lbl">
                    {t("rc.prof.split.toggle")}
                </span>
            </label>
        {/if}

        <!-- THE READING TOOLS, ON THE FIRST GRAPH'S OWN TITLE LINE.
           They act on the graphs, so they belong against the graphs and not off the right of the chart
           title — but a band of their own was a band of mostly nothing. The heading of the top panel is a
           full-width flex row with its name on the left, and taking the unit off its right end (it was the
           second `kW` on that picture) left exactly the gap they needed. So the tools are lifted out of the
           flow into that gap: `.rc-canvas` below is the frame they are pinned to.

           Only when the body OPENS with a panel is there a title line to sit on. Behind an empty state there
           is none, and the CSS says so in one `:has()` rather than this file guessing at what each chart
           renders first — get it wrong there and a lone ⓘ button lands on top of an empty-state heading. The
           switch per connection stands above this frame for the same reason. -->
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
                    <!-- One shared y-axis for the consumption/production pair. It is a setting of how you look,
               not of the data. `aria-pressed` carries its state. -->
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
                    {#if canExport}
                        <ExportMenu actions={exportActions} />
                    {/if}
                    {#if chartInfo}<InfoPopover
                            title={infoTitle}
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
                        {#if scopeGap.note}
                            <p class="rc-empty__note">{t(scopeGap.note)}</p>
                        {/if}
                    </div>
                {:else if sel.chart === "profielen"}
                    {#if liveProfile}
                        {#if liveRows.count === 0}
                            <div class="rc-empty" data-testid="prof-live-empty">
                                <p class="rc-empty__title">
                                    {live.heard
                                        ? tf("rc.prof.noCarrierSeries", {
                                              carrier: cellValue(
                                                  "carrier",
                                                  sel,
                                                  ctx,
                                              ),
                                          })
                                        : t("rc.prof.live.idle")}
                                </p>
                            </div>
                        {:else}
                            {#if liveNetOnly}
                                <div class="rc-panelblock">
                                    <p class="rc-panel__h">
                                        {t("results.prof.carrier.net")}
                                    </p>
                                    <ChartPanel
                                        build={() => {
                                            void live.drawn
                                            return liveSplit
                                                ? liveMemberLinesOption(
                                                      live.points,
                                                      live.view.frame,
                                                      live.view.net,
                                                  )
                                                : liveBalanceOption(
                                                      live.points,
                                                      live.view.frame,
                                                      live.view.net,
                                                      data.netLoad,
                                                  )
                                        }}
                                        height={chartH("net")}
                                        label={`${t("results.prof.carrier.net")} ${windowWord}`}
                                        hidden={hiddenSeries}
                                    />
                                    <ChartLegend
                                        rows={liveSplit
                                            ? liveRows.net
                                            : (legendGroups.net ?? [])}
                                        {hiddenSeries}
                                        ontoggle={toggleSeries}
                                    />
                                </div>
                            {:else}
                                <div class="rc-panelblock">
                                    <p class="rc-panel__h">
                                        {stackNames.dem}
                                    </p>
                                    <ChartPanel
                                        build={() => {
                                            void live.drawn
                                            return liveStackOption(
                                                live.points,
                                                "consumption",
                                                live.view.frame,
                                                yLock
                                                    ? live.view.stacks
                                                    : live.view.consumption,
                                            )
                                        }}
                                        height={chartH("dem")}
                                        label={`${stackNames.dem} ${windowWord}`}
                                        hidden={hiddenSeries}
                                    />
                                    <ChartLegend
                                        rows={liveRows.consumption}
                                        {hiddenSeries}
                                        ontoggle={toggleSeries}
                                    />
                                </div>
                                <div class="rc-panelblock">
                                    <p class="rc-panel__h">
                                        {stackNames.sol}
                                    </p>
                                    <ChartPanel
                                        build={() => {
                                            void live.drawn
                                            return liveStackOption(
                                                live.points,
                                                "production",
                                                live.view.frame,
                                                yLock
                                                    ? live.view.stacks
                                                    : live.view.production,
                                            )
                                        }}
                                        height={chartH("sol")}
                                        label={`${stackNames.sol} ${windowWord}`}
                                        hidden={hiddenSeries}
                                    />
                                    <ChartLegend
                                        rows={liveRows.production}
                                        {hiddenSeries}
                                        ontoggle={toggleSeries}
                                    />
                                </div>
                            {/if}
                        {/if}
                    {:else if profStackGap}
                        <div class="rc-empty" data-testid="prof-year-gap">
                            <p class="rc-empty__title">
                                {t("rc.prof.noYearSeries")}
                            </p>
                            <p class="rc-empty__note">
                                {t("rc.prof.noYearSeriesNote")}
                            </p>
                        </div>
                    {:else}
                        {#if profStacks}
                            <!-- The year-resolution note stood here, between the reading tools and the first picture, and is
                 off the screen on request. What it said is not gone from the app: `yearZoomable` still
                 governs whether zoom is offered at all, so a run the engine kept no
                 quarter-hour profile for shows no zoom to reach for rather than a zoom that does nothing. -->
                            <!-- On the year profile both panels follow one window: the time bar under the last
                 legend, or a zoom or pan on either panel. -->
                            <div class="rc-panelblock">
                                <p class="rc-panel__h">
                                    {panelHeading(stackNames.dem)}
                                </p>
                                <ChartPanel
                                    build={() => profPair?.dem}
                                    yExtent={pairExtent}
                                    height={chartH("dem")}
                                    label={`${stackNames.dem} ${windowWord}`}
                                    zoomable={profZoomable}
                                    xWindow={profYearPanels
                                        ? yearRange
                                        : xWindow}
                                    hidden={hiddenSeries}
                                    reading={yearReading}
                                    {focusSeries}
                                    onwindow={profYearPanels
                                        ? onYearWindow
                                        : onWeekWindow}
                                />
                                <ChartLegend
                                    rows={legendGroups.dem ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                    onhover={(name) => (legendHover = name)}
                                />
                            </div>
                            <div class="rc-panelblock">
                                <p class="rc-panel__h">
                                    {panelHeading(stackNames.sol)}
                                </p>
                                <ChartPanel
                                    build={() => profPair?.sol}
                                    yExtent={pairExtent}
                                    height={chartH("sol")}
                                    label={`${stackNames.sol} ${windowWord}`}
                                    zoomable={profZoomable}
                                    xWindow={profYearPanels
                                        ? yearRange
                                        : xWindow}
                                    hidden={hiddenSeries}
                                    reading={yearReading}
                                    {focusSeries}
                                    onwindow={profYearPanels
                                        ? onYearWindow
                                        : onWeekWindow}
                                    onplot={(e) => (barEdges = e)}
                                />
                                <ChartLegend
                                    rows={legendGroups.sol ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                    onhover={(name) => (legendHover = name)}
                                />
                            </div>
                        {/if}
                        {#if profNet}
                            <div class="rc-panelblock">
                                <p class="rc-panel__h">
                                    {panelHeading(
                                        t("results.prof.carrier.net"),
                                    )}
                                </p>
                                {#if profIsYear}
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
                                        zoomable={profZoomable}
                                        xWindow={yearRange}
                                        hidden={hiddenSeries}
                                        reading={yearReading}
                                        {focusSeries}
                                        onwindow={onYearWindow}
                                        onplot={(e) => (barEdges = e)}
                                    />
                                {:else if profWindow}
                                    <ChartPanel
                                        build={() =>
                                            windowBalanceOption(
                                                profWindow.balance_kW,
                                                profWindow.start_h,
                                                timeStep,
                                                data.netLoad,
                                                xWindow,
                                            )}
                                        height={chartH("net")}
                                        label={`${t("results.prof.carrier.net")} ${windowWord}`}
                                        zoomable={profZoomable}
                                        {xWindow}
                                        hidden={hiddenSeries}
                                        {focusSeries}
                                        onwindow={onWeekWindow}
                                    />
                                {/if}
                                <ChartLegend
                                    rows={legendGroups.net ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                    onhover={(name) => (legendHover = name)}
                                />
                            </div>
                        {/if}
                        {#if yearWindowed}
                            <TimeBar
                                hours={8760}
                                range={yearRange}
                                shadow={data.yearBalanceDaily_kW ?? []}
                                edges={barEdges}
                                realtime={yearDaily || splitYear}
                                onrange={(r) => (chartRange = r)}
                            />
                        {/if}
                    {/if}
                {:else if sel.chart === "aansluitingen"}
                    {#if !totalsPeriodTotal}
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
                        </div>
                    {/if}
                {:else if sel.chart === "netbelasting"}
                    {#if sel.view === "heatmap"}
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">{t("heat.panelTitle")}</p>
                            <NetloadHeatmap
                                heatmap={data.netLoadHeatmap}
                                netLoad={data.netLoad}
                                scales={heatScales}
                                scale={shownHeatScale}
                                onscale={(scale) => (heatScale = scale)}
                                height={chartH("heatmap")}
                            />
                        </div>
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
                                        gridPeriod,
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
                {:else if sel.chart === "scenarioExport"}
                    <ScenarioExportPanel />
                {:else if sel.chart === "gto"}
                    {#if groupContract}
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">{t(chartDef.titleKey)}</p>
                            <ChartPanel
                                build={() => groupContractOption(groupContract)}
                                height={chartH("gto")}
                                hidden={hiddenSeries}
                                label={`${t(chartDef.titleKey)} ${cellValue("view", sel, ctx)}`}
                            />
                            <ChartLegend
                                rows={legendGroups.gto ?? []}
                                {hiddenSeries}
                                ontoggle={toggleSeries}
                            />
                        </div>
                        {#if !groupContract.currentSituation}
                            <p class="rc-note" data-testid="gto-no-current">
                                {t("results.gto.noCurrentSituation")}
                            </p>
                        {/if}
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
                        <div class="rc-panelblock">
                            <p class="rc-panel__h">{t("rc.view.perMonth")}</p>
                            <ChartPanel
                                build={() => energyCostsOption(energyAmounts)}
                                height={chartH("energyCosts")}
                                hidden={hiddenSeries}
                                label={`${t("results.chartTitle.energyCosts")} ${ecEffective}`}
                            />
                            <ChartLegend
                                rows={legendGroups.energyCosts ?? []}
                                {hiddenSeries}
                                ontoggle={toggleSeries}
                            />
                        </div>
                    {/if}
                {:else if sel.chart === "capexMaintenance"}
                    {#if !data.costs?.capexMaintenance || capexServed.length === 0}
                        <p class="rc-empty__note">
                            {t("results.costs.noAssetData")}
                        </p>
                    {:else}
                        <CapexConfigModal
                            open={capexConfigOpen}
                            assets={data.costs?.capexMaintenance?.assets}
                            included={capexIncluded}
                            scopeLabel={t("results.net.wholeArea")}
                            idPrefix="capexcfg-main"
                            onchange={(next) => (capexIncluded = next)}
                            onclose={() => (capexConfigOpen = false)}
                        />
                        {#if capexAmounts && assetEffective === "Totaal"}
                            <ChartPanel
                                build={() =>
                                    capexMaintenancePiesOption(
                                        (capexShown?.assets ?? []).filter(
                                            (asset) =>
                                                assetTypes.includes(asset.asset.name),
                                        ),
                                    )}
                                height={chartH("capexPies")}
                                label={`${t("results.chartTitle.capexMaintenance")} ${t("common.total")}`}
                            />
                        {:else if capexAmounts}
                            <ChartPanel
                                build={() =>
                                    capexMaintenanceOption(capexAmounts.cumulativeCosts_eur)}
                                height={chartH("capexMaintenance")}
                                label={`${t("results.chartTitle.capexMaintenance")} ${assetEffective}`}
                            />
                        {/if}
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
                    {:else if scopeDead.has(sel.chart)}
                        <div class="rc-empty">
                            <p class="rc-empty__title">
                                {t("results.conn.needGcOrHubTitle")}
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
                    {:else if !gcCosts || (sel.chart === "connectionCosts" ? !connectionShown : !totalShown)}
                        {#if gtoShown}
                            <div class="rc-empty">
                                <p class="rc-empty__title">
                                    {t("results.conn.noGroupContractTitle")}
                                </p>
                                <p class="rc-empty__note">
                                    {t("results.conn.noGroupContractNote")}
                                </p>
                            </div>
                        {:else}
                            <p class="rc-empty__note">
                                {tf("results.conn.noResults", { id: scopeId })}
                            </p>
                        {/if}
                    {:else if sel.chart === "connectionCosts"}
                        {#if isFullYear}
                            <div class="rc-panelblock">
                                <p class="rc-panel__h">{t("rc.view.perMonth")}</p>
                                <ChartPanel
                                    build={() =>
                                        gtoShown
                                            ? gtoComparisonOption(
                                                  connectionGtoVariant,
                                                  connectionGtoVariant?.smallConnections_eur ?? 0,
                                                  connectionVariant,
                                              )
                                            : connectionCostsOption(connectionShown)}
                                    height={chartH("connectionCosts")}
                                    label={`${t("results.chartTitle.connectionCosts")} ${scopeId}`}
                                />
                            </div>
                        {/if}
                    {:else}
                        {#if waterfallShown}
                            <div class="rc-wf">
                                <div class="rc-wf__field">
                                    <span class="rc-wf__label">{t("results.totalWaterfall.horizon")}</span>
                                    <input
                                        type="range"
                                        min="1"
                                        max={WATERFALL_MAX_YEARS}
                                        step="1"
                                        value={totalWaterfall.lastYear}
                                        aria-label={t("results.totalWaterfall.horizon")}
                                        oninput={(event) => (waterfallHorizon = Number((event.currentTarget as HTMLInputElement).value))}
                                        data-testid="waterfall-horizon"
                                    />
                                    <button
                                        type="button"
                                        class="rc-wf__reset"
                                        style:visibility={waterfallHorizon != null && waterfallHorizon !== totalWaterfall.longestYear ? "visible" : "hidden"}
                                        title={tf("results.totalWaterfall.resetTitle", { years: totalWaterfall.longestYear })}
                                        aria-label={tf("results.totalWaterfall.resetTitle", { years: totalWaterfall.longestYear })}
                                        onclick={() => (waterfallHorizon = null)}
                                    >
                                        {@html icon("reset", 15)}
                                    </button>
                                    <span class="rc-wf__value">{tf("results.totalWaterfall.years", { years: totalWaterfall.lastYear })}</span>
                                </div>
                                <span class="rc-wf__field">
                                    <span class="rc-wf__label">{t("results.totalWaterfall.interval")}</span>
                                    <SegmentedControl
                                        size="sm"
                                        ariaLabel={t("results.totalWaterfall.interval")}
                                        value={String(waterfallStep)}
                                        onselect={(v) => (waterfallStep = Number(v))}
                                        options={[1, 5, 10].map((years) => ({ value: String(years), label: tf("results.totalWaterfall.years", { years }) }))}
                                    />
                                </span>
                            </div>
                        {/if}
                        {#if waterfallShown}
                            <div class="rc-panelblock">
                                <ChartPanel
                                    build={() => totalCostsWaterfallOption(totalWaterfall, waterfallStep)}
                                    height={chartH("totalWaterfall")}
                                    label={totalCostsLabel()}
                                />
                            </div>
                        {:else if !compareShown}
                            <div class="rc-panelblock">
                                <ChartPanel
                                    build={() => totalCostsOption(totalShown)}
                                    height={chartH("totalCosts")}
                                    hidden={hiddenSeries}
                                    label={totalCostsLabel()}
                                />
                                <ChartLegend
                                    rows={legendGroups.totalCosts ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                />
                            </div>
                        {:else if comparedRuns.length > 0}
                            <div class="rc-panelblock">
                                <ChartPanel
                                    build={() => totalCostsOverTimeOption(comparedRuns, againstRun, longestAssetLifetime_yr(capexShown?.assets ?? []))}
                                    height={chartH("totalCostsOverTime")}
                                    hidden={hiddenSeries}
                                    {focusSeries}
                                    label={totalCostsLabel()}
                                />
                                <ChartLegend
                                    rows={legendGroups.totalCosts ?? []}
                                    {hiddenSeries}
                                    ontoggle={toggleSeries}
                                    onhover={(name) => (legendHover = name)}
                                />
                            </div>
                        {/if}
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
        border: 1px solid var(--lux-border-overlay);
        background-clip: padding-box;
        /* Teal under the head's rounded corners, so the card's white can't show through their soft edge. */
        background-image: linear-gradient(
            var(--lux-tabrow-bg) 14px,
            transparent 14px
        );
        border-top: 0;
        /* corner-audit: exempt — plain rounded bottom corners, matching ResultsBar.svelte's `.rc-top`
       (flat-corner redesign, not the house-corner cut). The previous value here silently expanded to
       10 slots and was dropped by the browser — square on all four corners regardless. */
        border-radius: 0 0 14px 14px;
        box-shadow: var(--lux-elevation-overlay);
        padding: 10px 12px;
        display: flex;
        flex-direction: column;
        gap: 10px;
    }
    /* The title sits on the head band the other panels use, edge to edge; the graphs stay on the white body.
     Title on the band: 5.15:1 light, 4.95:1 dark. */
    .rc-head {
        display: flex;
        align-items: flex-start;
        gap: 9px;
        margin: -10px -12px 0;
        padding: 10px 12px;
        background: var(--lux-tabrow-bg);
        border-bottom: 1px solid var(--lux-border);
        /* The card's 14px corner, less its 1px border: the curve the head sits in. */
        border-radius: 13px 13px 0 0;
    }
    /* White on the band, so the icon reads as a chip rather than a hole in it. */
    .rc-headmark {
        flex: none;
        display: inline-flex;
        background: var(--lux-surface);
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
        color: var(--lux-tabrow-accent);
    }
    /* The sub-line carries the whole "what you are looking at" sentence, so it has to wrap and be measured.
     The size is the scale's floor and stays there: SENT_STEPS makes it fit by shortening words. */
    .rc-sub {
        display: block;
        min-width: 0;
        font-size: var(--lux-text-xs);
        line-height: 1.45;
        color: var(--lux-tabrow-fg-muted);
        white-space: normal;
        overflow: hidden;
    }
    .rc-sub[data-preview="yes"] {
        color: var(--lux-tabrow-accent);
        font-style: italic;
    }
    .rc-sub__sep {
        color: var(--lux-tabrow-fg-faint);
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
    /* A rc-tool that can be toggled on (the y-axis lock) carries two cues: fill and ink — so the state never
     rides on hue alone. */
    .cv .rc-tool[aria-pressed="true"] {
        background: var(--lux-accent-subtle);
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    .rc-vat {
        flex: none;
        margin-left: auto;
        display: flex;
    }
    .rc-wf {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 8px 16px;
        min-height: 26px;
    }
    .rc-canvas:has(> .rc-body > .rc-wf:first-child) > .rc-tools {
        position: absolute;
        top: 1px;
        right: 0;
        margin-top: 0;
        z-index: 1;
    }
    .rc-canvas:has(> .rc-body > .rc-wf:first-child) > .rc-body > .rc-wf:first-child {
        padding-right: calc(var(--rc-tools-w, 0px) + 8px);
    }
    .rc-wf__field {
        display: flex;
        align-items: center;
        gap: 8px;
        min-width: 0;
    }
    .rc-wf__label {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .rc-wf__field input {
        width: 140px;
        accent-color: var(--lux-accent-fill);
        cursor: pointer;
    }
    .rc-wf__value {
        min-width: 4.5em;
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
        font-variant-numeric: tabular-nums;
    }
    .cv .rc-wf__reset {
        display: inline-grid;
        place-items: center;
        width: 20px;
        height: 20px;
        border-radius: 50%;
        color: var(--lux-text-muted);
    }
    .cv .rc-wf__reset:hover {
        color: var(--lux-accent);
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
     for the tools to ride on, and only then are they lifted out of the flow onto it. Behind an empty state the
     `:has()` does not match, the tools keep their own row above, and nothing lands on top of a heading that was
     never meant to share its line. The switch per connection stands above this frame for that reason. */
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

    /* ---- legends: two-up rows, marks in the colour of the thing they name ---------------------------------------- */
    /* The switch per connection: one line above the graphs and outside their frame, at the right, so it reads as
     a control on all of them and leaves the title line of the first graph to the reading tools. Only as wide as
     its box and words, so the empty rest of the line does not toggle it. */
    .rc-split {
        display: flex;
        align-items: center;
        gap: 8px;
        width: fit-content;
        margin-left: auto;
        padding: 2px 0 8px;
        cursor: pointer;
    }
    .rc-split input {
        margin: 0;
        accent-color: var(--lux-accent-fill);
        flex: none;
        cursor: pointer;
    }
    .rc-split__lbl {
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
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
