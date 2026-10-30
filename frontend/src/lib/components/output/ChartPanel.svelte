<script lang="ts">
    // ECharts wrapper, LUX-themed. Init once, after the container has a real (settled) width. Uses setTimeout
    // polling rather than requestAnimationFrame/ResizeObserver for the initial size wait — those don't fire in a
    // backgrounded/headless tab, whereas setTimeout does. Resizes on window 'resize' + a ResizeObserver (for
    // real, foregrounded browsers). The reactive effect re-applies the option on theme switch + data change.
    import * as echarts from "echarts"
    import { onMount, untrack } from "svelte"
    import { themeState } from "../../theme.svelte.js"
    import { uiZoom, unzoomPointerEvents } from "../../uiZoom.js"
    import {
        drawnYExtent,
        fitYUnits,
        niceYRange,
        pinnedXWindow,
        type YRange,
    } from "../../charts"

    type Window = { min: number; max: number }

    // `build` returns an ECharts option object; typed `any` at this boundary because the option builders live in
    // charts.ts. `label` names the chart for a screen reader, and heads its table in the data export.
    let {
        build,
        height = 260,
        label = "",
        zoomable = false,
        xWindow = null,
        hidden = [],
        reading = true,
        focusSeries = null,
        yExtent = null,
        onwindow = undefined,
        onplot = undefined,
    }: {
        build: () => any
        height?: number
        label?: string
        zoomable?: boolean // drag to zoom, middle-drag to pan, double-click for the whole range
        xWindow?: Window | null // the x range to show; null = the builder's own
        hidden?: readonly string[] // series names the reader switched off in the legend
        reading?: boolean
        focusSeries?: string | null
        // The lowest and highest point to fit the y-axis around, instead of this chart's own. A pair of charts
        // that share one y-axis gets the same one.
        yExtent?: { min: number; max: number } | null
        onwindow?: (w: Window | null, live: boolean) => void // live: a pan that is still going on
        onplot?: (edges: { left: number; right: number }) => void
    } = $props()
    let container: HTMLDivElement | undefined
    let chart: echarts.ECharts | undefined

    /**
     * The builder's option, plus whatever the legend under the chart has switched off.
     *
     * ECharts addresses a series BY NAME through `legend.selected`, and honours it even with the legend
     * component hidden (`legend.show: false`) — a name set to false there still stops being rendered. That
     * is why the toggling lives here rather than in every builder: one place, every chart, and a builder
     * that knows nothing about it still gets it. `charts.ts seriesName` is the contract for those names.
     *
     * A builder that draws its OWN legend keeps it (ChartNetbelasting shows one over the duration curves); only
     * a builder that has no legend at all gets the silent one that carries the selection.
     */
    function option(): any {
        const opt = build()
        const selected = Object.fromEntries(
            hidden.map((seriesName) => [seriesName, false]),
        )
        const legend = Array.isArray(opt.legend)
            ? opt.legend.map((one: any) => ({ ...one, selected }))
            : { ...(opt.legend ?? { show: false }), selected }
        const tooltip = opt.tooltip
            ? { ...opt.tooltip, show: reading && opt.tooltip.show !== false }
            : undefined
        return { ...opt, legend, tooltip }
    }

    // ---- the y-axis follows what is on screen ------------------------------------------------------------------
    //
    // A chart that can zoom fits its y-axis to the stretch on screen, so zooming in on a quiet week does not keep
    // the peak of the whole year. The range is rounded the way ECharts rounds an axis by itself. A builder that
    // pinned its own top keeps it, and so does a chart with more than one y-axis.

    // The option last drawn in full, and the y range put on it since.
    let drawn: any = null
    let yRange: YRange | null = null
    function yRangeFor(window: Window | null): YRange | null {
        const axis = drawn?.yAxis
        if (
            !axis
            || Array.isArray(axis)
            || axis.type !== "value"
            || typeof axis.max === "number"
            || (!zoomable && !yExtent)
        ) {
            return null
        }
        const extent = yExtent ?? drawnYExtent(drawn, window)
        const range = extent ? niceYRange(extent) : null
        if (!range) {
            return null
        }
        return typeof axis.min === "number"
            ? { ...range, min: axis.min }
            : range
    }
    const sameRange = (a: YRange | null, b: YRange | null): boolean =>
        a === b
        || (!!a
            && !!b
            && a.min === b.min
            && a.max === b.max
            && a.interval === b.interval)
    /**
     * The option with the y range on its axis. `fitYUnits` runs last: it closes the gap between an upright
     * y-axis unit and the numbers under it, so the unit follows narrower numbers in. Charts without such a
     * unit come back untouched.
     */
    function withYRange(opt: any, range: YRange | null): any {
        if (!range) {
            return fitYUnits(opt)
        }
        return fitYUnits({
            ...opt,
            yAxis: {
                ...opt.yAxis,
                min: range.min,
                max: range.max,
                interval: range.interval,
            },
        })
    }
    let band = $state<{
        left: number
        width: number
        dir: "in" | "out"
    } | null>(null)
    let panning = $state(false)

    // Pointer x in CSS px from the chart's left edge.
    function localX(clientX: number): number {
        const screenX = clientX - container!.getBoundingClientRect().left
        return screenX / uiZoom()
    }

    // The gestures move the x axis ITSELF: every builder here pins its axis (`xAxis: { type: 'value', min, max }`).
    // The chosen range lives in the PARENT, so a pair of panels (e.g. Consumptie/Productie) always shows the
    // same stretch instead of drifting apart.
    function xAt(clientX: number): number | null {
        if (!chart || !container) {
            return null
        }
        const converted = chart.convertFromPixel({ gridIndex: 0 }, [
            localX(clientX),
            0,
        ]) as number[] | number
        const xValue = Array.isArray(converted) ? converted[0] : converted
        return Number.isFinite(xValue) ? xValue : null
    }
    // Where the x axis stands now, and where the builder put it. Kept here because `getOption()` copies every
    // data point, which is slow on a year of quarter-hours.
    let axisWindow: Window | null = null
    let ownWindow: Window | null = null
    /** The x range the axis should show: the zoom, or else the builder's own range. */
    function targetWindow(): Window | null {
        return (zoomable ? xWindow : null) ?? ownWindow
    }
    function axisNow(): Window | null {
        return axisWindow ?? natural
    }
    /** Where the plot area starts and ends, in pixels from the left of the canvas. */
    function plotPixels(): { from: number; to: number } | null {
        const now = axisNow()
        if (!chart || !now) {
            return null
        }
        const from = chart.convertToPixel({ xAxisIndex: 0 }, now.min) as number
        const to = chart.convertToPixel({ xAxisIndex: 0 }, now.max) as number
        return Number.isFinite(from) && Number.isFinite(to)
            ? { from, to }
            : null
    }
    /**
     * The series' full x-range: no gesture may reach outside it, since there's only empty space there.
     *
     * Two sources are combined because neither alone is enough. A builder's axis is normally already the full
     * range — except on a year view, where the axis is the window of the time bar under it. The series always
     * span the full range regardless, so the wider of the two is always the right answer. Series are x-ordered,
     * so only the first and last point need checking, not a scan.
     */
    let natural: Window | null = null
    function measureNatural(opt: any): Window | null {
        let min = ownWindow?.min ?? Infinity
        let max = ownWindow?.max ?? -Infinity
        const series = Array.isArray(opt?.series) ? opt.series : []
        for (const seriesItem of series) {
            const data = seriesItem?.data
            if (!Array.isArray(data) || data.length === 0) {
                continue
            }
            const first = data[0]
            const last = data[data.length - 1]
            if (
                Array.isArray(first)
                && typeof first[0] === "number"
                && first[0] < min
            ) {
                min = first[0]
            }
            if (
                Array.isArray(last)
                && typeof last[0] === "number"
                && last[0] > max
            ) {
                max = last[0]
            }
        }
        return Number.isFinite(min) && Number.isFinite(max) && min < max
            ? { min, max }
            : null
    }
    const sameWindow = (a: Window | null, b: Window | null): boolean =>
        !!a
        && !!b
        && Math.abs(a.min - b.min) < 1e-6
        && Math.abs(a.max - b.max) < 1e-6
    /**
     * Moves the axis to `xWindow`, or back to the builder's own range, unless it already stands there. The
     * y-axis follows in the same step.
     */
    function applyWindow(): void {
        if (!chart || !drawn) {
            reportPlot()
            return
        }
        const target = targetWindow()
        const range = yRangeFor(target)
        if (yRange && !range) {
            // Back to the builder's own y-axis, which only a full redraw can give.
            show(drawn)
            return
        }
        const update: Record<string, unknown> = {}
        if (target && !sameWindow(axisWindow, target)) {
            update.xAxis = { min: target.min, max: target.max }
            axisWindow = target
        }
        if (range && !sameRange(range, yRange)) {
            const fitted = withYRange(
                { grid: drawn.grid, yAxis: drawn.yAxis },
                range,
            )
            if (fitted.grid) {
                update.grid = fitted.grid
            }
            update.yAxis = fitted.yAxis
            yRange = range
        }
        if (Object.keys(update).length > 0) {
            chart.setOption(update, false)
        }
        reportPlot()
    }
    /** Draws a freshly built option. */
    function show(next: any): void {
        if (!chart) {
            return
        }
        // The highlight comes off before the redraw. A redraw keeps the other series faded, but forgets that
        // they are, so nothing could brighten them afterwards.
        if (focused) {
            chart.dispatchAction({ type: "downplay", seriesName: focused })
            focused = null
        }
        drawn = next
        ownWindow = pinnedXWindow(next)
        axisWindow = ownWindow
        natural = measureNatural(next)
        yRange = yRangeFor(targetWindow())
        try {
            chart.setOption(withYRange(next, yRange), true)
        } catch (error) {
            console.error("[ChartPanel] setOption failed:", error)
        }
        applyWindow()
        applyFocus()
    }
    let lastPlotEdges: string | null = null
    function publishPlotEdges(): void {
        const rect = (chart as any)
            ?.getModel?.()
            ?.getComponent?.("grid", 0)
            ?.coordinateSystem?.getRect?.()
        const host = container?.parentElement?.parentElement
        if (!host || !container) {
            return
        }
        const series = drawn?.series?.[0]
        let left: number | null = null
        let right: number | null = null
        if (rect) {
            left = rect.x
            right = container.clientWidth - (rect.x + rect.width)
        } else if (typeof series?.left === "number") {
            left = series.left
            right = typeof series.right === "number" ? series.right : 0
        }
        if (left == null || right == null) {
            host.style.removeProperty("--rc-plot-left")
            host.style.removeProperty("--rc-plot-right")
            lastPlotEdges = null
            return
        }
        const edges = `${Math.round(left)}|${Math.max(0, Math.round(right))}`
        if (edges === lastPlotEdges) {
            return
        }
        lastPlotEdges = edges
        host.style.setProperty("--rc-plot-left", `${Math.round(left)}px`)
        host.style.setProperty("--rc-plot-right", `${Math.max(0, Math.round(right))}px`)
    }
    let lastEdges: { left: number; right: number } | null = null
    function reportPlot(): void {
        publishPlotEdges()
        if (!onplot || !container) {
            return
        }
        const plot = plotPixels()
        if (!plot) {
            return
        }
        const edges = {
            left: Math.round(plot.from),
            right: Math.round(container.clientWidth - plot.to),
        }
        if (
            lastEdges
            && lastEdges.left === edges.left
            && lastEdges.right === edges.right
        ) {
            return
        }
        lastEdges = edges
        onplot(edges)
    }
    /**
     * Keeps the window inside the series. Both zooming out and panning can overshoot — zooming out can
     * compute a width wider than the whole year, panning can add an offset past an edge — and there's
     * nothing to show past the end of the series. Width is clamped first and only then shifted, so an
     * over-zoomed window lands on the full range rather than an equally-wide window hanging off the data.
     */
    function clampToNatural(min: number, max: number): Window {
        if (!natural) {
            return { min, max }
        }
        const span = Math.min(max - min, natural.max - natural.min)
        const clampedMin = Math.max(
            natural.min,
            Math.min(natural.max - span, min),
        )
        return { min: clampedMin, max: clampedMin + span }
    }
    /** Does this window cover the whole range? Then it's not a window any more. */
    function isFullRange(range: Window): boolean {
        if (!natural) {
            return false
        }
        const epsilon = (natural.max - natural.min) * 1e-6
        return (
            range.min <= natural.min + epsilon
            && range.max >= natural.max - epsilon
        )
    }
    // Fully zoomed out is the same as not zoomed at all, and ends in the same state as a double-click.
    function writeRange(min: number, max: number, live = false): void {
        const clamped = clampToNatural(min, max)
        onwindow?.(isFullRange(clamped) ? null : clamped, live)
    }

    let drag: {
        pan: boolean
        startX: number
        startValue: number
        start: Window
    } | null = null
    let panTimer: ReturnType<typeof setTimeout> | undefined
    let panTo: Window | null = null
    // A gesture starts only inside the plot area, so the time bar and everything else around it keep the mouse.
    function insidePlot(clientX: number, clientY: number): boolean {
        if (!chart || !container) {
            return false
        }
        const rect = container.getBoundingClientRect()
        const zoom = uiZoom()
        const x = (clientX - rect.left) / zoom
        const y = (clientY - rect.top) / zoom
        return chart.containPixel({ gridIndex: 0 }, [x, y])
    }
    function onDown(event: PointerEvent): void {
        if (
            !zoomable
            || !container
            || (event.button !== 0 && event.button !== 1)
            || (event.target as Element | null)?.closest?.("button")
            || !insidePlot(event.clientX, event.clientY)
        ) {
            return
        }
        const value = xAt(event.clientX)
        const now = axisNow()
        if (value == null || !now) {
            return
        }
        // Also stops the middle button from starting the browser's own scrolling.
        event.preventDefault()
        // Keeps the drag cursor while the pointer leaves the chart.
        try {
            ;(event.currentTarget as Element).setPointerCapture(event.pointerId)
        } catch {
            /* not a live pointer */
        }
        chart?.dispatchAction({ type: "hideTip" })
        const startX = localX(event.clientX)
        drag = {
            pan: event.button === 1,
            startX,
            startValue: value,
            start: now,
        }
        if (drag.pan) {
            panning = true
        } else {
            band = { left: startX, width: 0, dir: "in" }
        }
        window.addEventListener("pointermove", onMove)
        window.addEventListener("pointerup", onUp)
    }
    function onMove(event: PointerEvent): void {
        if (!drag || !container) {
            return
        }
        const currentX = localX(event.clientX)
        if (drag.pan) {
            // THE GRABBED MOMENT STAYS UNDER THE POINTER. Written as a shift of the ORIGINAL window rather than of
            // the current one: the axis is rewritten between moves, so a delta measured against what is on screen
            // now would compound and the picture would run away from the hand.
            const plot = plotPixels()
            const width = plot ? plot.to - plot.from : container.clientWidth
            const span = drag.start.max - drag.start.min
            const min =
                drag.start.min
                - ((currentX - drag.startX) / Math.max(1, width)) * span
            panTo = { min, max: min + span }
            // A timer and not requestAnimationFrame, which stops in a background tab.
            if (!panTimer) {
                panTimer = setTimeout(() => {
                    panTimer = undefined
                    if (panTo && drag) {
                        writeRange(panTo.min, panTo.max, true)
                    }
                }, 16)
            }
            return
        }
        band = {
            left: Math.min(drag.startX, currentX),
            width: Math.abs(currentX - drag.startX),
            dir: currentX < drag.startX ? "out" : "in",
        }
    }
    function onUp(event: PointerEvent): void {
        window.removeEventListener("pointermove", onMove)
        window.removeEventListener("pointerup", onUp)
        clearTimeout(panTimer)
        panTimer = undefined
        const dragState = drag
        drag = null
        band = null
        panning = false
        if (!dragState || !container) {
            return
        }
        if (dragState.pan) {
            const end = panTo ?? dragState.start
            panTo = null
            writeRange(end.min, end.max)
            return
        }
        const endX = localX(event.clientX)
        if (Math.abs(endX - dragState.startX) < 6) {
            return
        } // a press, not a drag
        const endValue = xAt(event.clientX)
        const now = axisNow()
        if (endValue == null || !now) {
            return
        }
        if (endX > dragState.startX) {
            writeRange(
                Math.min(dragState.startValue, endValue),
                Math.max(dragState.startValue, endValue),
            )
            return
        }
        // Dragging back is the exact inverse: what's on screen shrinks into the distance dragged across.
        // The result can be wider than the series itself; writeRange clamps that to the full range.
        const plot = plotPixels()
        const plotLeft = plot ? plot.from : 0
        const width = plot ? plot.to - plot.from : container.clientWidth
        const span = now.max - now.min
        const fraction = Math.max(
            0.04,
            Math.abs(endX - dragState.startX) / Math.max(1, width),
        )
        const grown = span / fraction
        const left =
            now.min
            - ((Math.min(dragState.startX, endX) - plotLeft)
                / Math.max(1, width))
                * grown
        writeRange(left, left + grown)
    }
    function onDblClick(event: MouseEvent): void {
        if (zoomable && insidePlot(event.clientX, event.clientY)) {
            onwindow?.(null, false)
        }
    }

    // The series a legend row is highlighting right now. `show` takes it off before a redraw.
    let focused: string | null = null
    function applyFocus(): void {
        if (!chart || focused === focusSeries) {
            return
        }
        if (focused) {
            chart.dispatchAction({ type: "downplay", seriesName: focused })
        }
        if (focusSeries) {
            chart.dispatchAction({ type: "highlight", seriesName: focusSeries })
        }
        focused = focusSeries
    }

    onMount(() => {
        let killed = false
        let tries = 0
        let stopUnzoom: (() => void) | undefined
        const tryInit = () => {
            if (killed || chart) {
                return
            }
            if (
                container
                && container.clientWidth > 100
                && container.clientHeight > 40
            ) {
                // Sharp under the page zoom.
                chart = echarts.init(container, null, {
                    renderer: "canvas",
                    devicePixelRatio: window.devicePixelRatio * uiZoom(),
                })
                stopUnzoom = unzoomPointerEvents(container)
                show(option())
            } else if (tries++ < 200) {
                setTimeout(tryInit, 50)
            }
        }
        tryInit()
        const onResize = () => {
            chart?.resize()
            reportPlot()
        }
        window.addEventListener("resize", onResize)
        let resizeObserver: ResizeObserver | undefined
        try {
            resizeObserver = new ResizeObserver(onResize)
            if (container) {
                resizeObserver.observe(container)
            }
        } catch {
            /* no RO */
        }
        return () => {
            killed = true
            clearTimeout(panTimer)
            window.removeEventListener("pointermove", onMove)
            window.removeEventListener("pointerup", onUp)
            window.removeEventListener("resize", onResize)
            resizeObserver?.disconnect()
            stopUnzoom?.()
            chart?.dispose()
            chart = undefined
        }
    })

    // `option()` runs even before the chart exists, so this effect learns what the picture depends on. The
    // window, the shared y range and the highlight have effects of their own, so a change there does not
    // rebuild the chart.
    $effect(() => {
        themeState.current
        const next = option()
        untrack(() => show(next))
    })

    $effect(() => {
        height // the aspect-cap fit hands a new height down; the canvas must follow it
        chart?.resize()
        reportPlot()
    })

    $effect(() => {
        xWindow
        yExtent
        applyWindow()
    })

    $effect(() => {
        focusSeries
        applyFocus()
    })
</script>

<!-- role=presentation: the drag is a pointer affordance over a canvas that carries its own aria label, and
     every range it can reach is also reachable from the Period choices, so it adds no keyboard-only path. -->
<div
    class="relative w-full"
    class:is-zoomable={zoomable}
    class:is-panning={panning}
    class:is-zooming-in={band?.dir === "in"}
    class:is-zooming-out={band?.dir === "out"}
    role="presentation"
    onpointerdown={onDown}
    ondblclick={onDblClick}
>
    <div
        bind:this={container}
        class="w-full"
        style="height:{height}px"
        role="img"
        aria-label={label || undefined}
    ></div>
    {#if band}
        <span
            class="cp-band"
            data-dir={band.dir}
            style={`left:${band.left}px;width:${band.width}px`}
            aria-hidden="true"
        ></span>
    {/if}
</div>

<style>
    /* The rubber band of a zoom drag: teal for what you are taking, dashed the other way round when the drag
     runs backwards and means "give the range back". */
    .cp-band {
        position: absolute;
        top: 0;
        bottom: 18px;
        z-index: 2;
        background: var(--lux-accent-subtle);
        border-left: 1px solid var(--lux-accent);
        border-right: 1px solid var(--lux-accent);
        pointer-events: none;
    }
    .cp-band[data-dir="out"] {
        background: none;
        border: 1px dashed var(--lux-accent);
    }
    .is-zoomable {
        touch-action: none;
    }
    /* `!important` and every child: the chart canvas sets its own cursor inline. */
    .is-panning,
    .is-panning :global(*) {
        cursor: grabbing !important;
    }
    .is-zooming-in,
    .is-zooming-in :global(*) {
        cursor: zoom-in !important;
    }
    .is-zooming-out,
    .is-zooming-out :global(*) {
        cursor: zoom-out !important;
    }
</style>
