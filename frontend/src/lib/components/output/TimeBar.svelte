<script lang="ts">
    // The time bar of a year view: a slider over the whole year, drawn under the last legend of the view. The
    // charts above follow its window, and a zoom or pan on a chart moves it in turn.
    import * as echarts from "echarts"
    import { onMount, untrack } from "svelte"
    import { themeState } from "../../theme.svelte.js"
    import { uiZoom, unzoomPointerEvents } from "../../uiZoom.js"
    import { timeBarOption, TIME_BAR_HEIGHT } from "../../charts"
    import { t } from "../../i18n/labels"

    type Window = { min: number; max: number }

    let {
        hours,
        range = null,
        shadow = [],
        shadowStep_h = 24,
        edges,
        realtime = true,
        onrange,
    }: {
        hours: number
        range?: Window | null
        shadow?: readonly number[]
        shadowStep_h?: number
        edges: { left: number; right: number }
        realtime?: boolean
        onrange: (r: Window | null) => void
    } = $props()

    let container: HTMLDivElement | undefined
    let chart: echarts.ECharts | undefined
    // Where the handles stand, in hours. Kept here so a window that is already shown is not sent again.
    let shown: Window | null = null

    const near = (a: number, b: number): boolean =>
        Math.abs(a - b) < hours * 1e-6
    const same = (a: Window | null, b: Window | null): boolean =>
        a === b || (!!a && !!b && near(a.min, b.min) && near(a.max, b.max))

    function draw(): void {
        if (!chart) {
            return
        }
        chart.setOption(
            timeBarOption(hours, shadow, shadowStep_h, edges, realtime),
            true,
        )
        shown = null
        follow()
    }
    function follow(): void {
        if (!chart || same(shown, range)) {
            return
        }
        shown = range
        chart.dispatchAction({
            type: "dataZoom",
            startValue: range?.min ?? 0,
            endValue: range?.max ?? hours,
        })
    }
    function report(): void {
        const zoom = (
            chart?.getOption() as
                | { dataZoom?: Array<{ start?: number; end?: number }> }
                | undefined
        )?.dataZoom?.[0]
        if (typeof zoom?.start !== "number" || typeof zoom?.end !== "number") {
            return
        }
        const full = zoom.start <= 0.001 && zoom.end >= 99.999
        const next = full
            ? null
            : {
                  min: (zoom.start / 100) * hours,
                  max: (zoom.end / 100) * hours,
              }
        if (same(next, shown)) {
            return
        }
        shown = next
        onrange(next)
    }

    onMount(() => {
        let killed = false
        let tries = 0
        let stopUnzoom: (() => void) | undefined
        const tryInit = () => {
            if (killed || chart) {
                return
            }
            if (container && container.clientWidth > 100) {
                // Sharp under the page zoom.
                chart = echarts.init(container, null, {
                    renderer: "canvas",
                    devicePixelRatio: window.devicePixelRatio * uiZoom(),
                })
                stopUnzoom = unzoomPointerEvents(container)
                chart.on("dataZoom", report)
                draw()
            } else if (tries++ < 200) {
                setTimeout(tryInit, 50)
            }
        }
        tryInit()
        const onResize = () => chart?.resize()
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
            window.removeEventListener("resize", onResize)
            resizeObserver?.disconnect()
            stopUnzoom?.()
            chart?.dispose()
            chart = undefined
        }
    })

    $effect(() => {
        themeState.current
        void hours
        void shadow
        void shadowStep_h
        void edges.left
        void edges.right
        void realtime
        untrack(draw)
    })
    $effect(() => {
        void range
        untrack(follow)
    })
</script>

<div
    bind:this={container}
    class="tb"
    style:height={`${TIME_BAR_HEIGHT + 8}px`}
    role="group"
    aria-label={t("rc.timeBar")}
></div>

<style>
    .tb {
        width: 100%;
    }
</style>
