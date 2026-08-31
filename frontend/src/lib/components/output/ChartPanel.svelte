<script lang="ts">
  // ECharts wrapper, LUX-themed. Init once, after the container has a real (settled) width. Uses setTimeout
  // polling rather than requestAnimationFrame/ResizeObserver for the initial size wait — those don't fire in a
  // backgrounded/headless tab, whereas setTimeout does. Resizes on window 'resize' + a ResizeObserver (for
  // real, foregrounded browsers). The reactive effect re-applies the option on theme switch + data change.
  import * as echarts from 'echarts'
  import { onMount } from 'svelte'
  import { themeState } from '../../theme.svelte.js'
  import { cssVar } from '../../format.js'
  import { t, tf } from '../../i18n/labels'

  // `build` returns an ECharts option object; typed `any` at this boundary because the option builders live in
  // the (still-JS) charts.js. `label` is an optional a11y/debug hint AND the PNG-export filename stem.
  let { build, height = 260, label = '', pointerMode = 'read', zoomable = false, xWindow = null, hidden = [], onwindow = undefined, onrange = undefined }:
    { build: () => any; height?: number; label?: string
      pointerMode?: 'read' | 'zoom' | 'pan'            // read = hover; zoom = drag a range; pan = slide the range
      zoomable?: boolean                               // draw the rubber band and accept the two gestures
      xWindow?: { min: number; max: number } | null    // the x range to show; null = the builder's own
      hidden?: readonly string[]                       // series names the reader switched off in the legend
      onwindow?: (w: { min: number; max: number } | null) => void
      onrange?: (r: { min: number; max: number } | null) => void } = $props()   // where the time bar stands
  let el: HTMLDivElement | undefined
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
    const o = build()
    const legend = o.legend ? { ...o.legend } : { show: false }
    legend.selected = Object.fromEntries(hidden.map((n) => [n, false]))
    return { ...o, legend }
  }
  let band = $state<{ left: number; width: number; dir: 'in' | 'out' } | null>(null)

  // The two gestures move the x axis ITSELF, not a dataZoom: every builder here pins its axis
  // (`xAxis: { type: 'value', min: 0, max: 168 }` and friends), and an explicit min/max wins over a
  // dataZoom window, so a dataZoom call alone would not move the picture.
  // The chosen range lives in the PARENT, so a pair of panels (e.g. Consumptie/Productie) always shows
  // the same stretch of the week instead of drifting apart.
  function xAt(clientX: number): number | null {
    if (!chart || !el) return null
    const r = el.getBoundingClientRect()
    const v = chart.convertFromPixel({ gridIndex: 0 }, [clientX - r.left, 0]) as number[] | number
    const x = Array.isArray(v) ? v[0] : v
    return Number.isFinite(x) ? x : null
  }
  function axisNow(): { min: number; max: number } | null {
    const z = dz()
    if (z && natural) {
      const span = natural.max - natural.min
      return { min: natural.min + (z.start / 100) * span, max: natural.min + (z.end / 100) * span }
    }
    if (xWindow) return xWindow
    const ax = (chart?.getOption() as { xAxis?: Array<{ min?: unknown; max?: unknown }> } | undefined)?.xAxis?.[0]
    if (ax && typeof ax.min === 'number' && typeof ax.max === 'number') return { min: ax.min, max: ax.max }
    return null
  }
  /**
   * The series' full x-range: no gesture may reach outside it, since there's only empty space there.
   *
   * Two sources are combined because neither alone is enough. A builder's axis is normally already the
   * full range (every builder here pins `min`/`max`) — except the year chart's follower, whose axis is
   * the WINDOW (charts.ts yearFlowsOption, `bar: false`), which is exactly the range that must not be
   * remembered here. Its series always span the full year regardless, so the wider of the two is always
   * the right answer. Series are x-ordered, so only the first and last point need checking, not a scan.
   */
  let natural: { min: number; max: number } | null = null
  function rememberNatural(): void {
    if (!chart) return
    const o = chart.getOption() as { xAxis?: Array<{ min?: unknown; max?: unknown }>; series?: Array<{ data?: unknown }> }
    let min = Infinity
    let max = -Infinity
    const ax = o.xAxis?.[0]
    if (ax && typeof ax.min === 'number' && typeof ax.max === 'number') { min = ax.min; max = ax.max }
    for (const s of o.series ?? []) {
      const d = s?.data
      if (!Array.isArray(d) || d.length === 0) continue
      const first = d[0]
      const last = d[d.length - 1]
      if (Array.isArray(first) && typeof first[0] === 'number' && first[0] < min) min = first[0]
      if (Array.isArray(last) && typeof last[0] === 'number' && last[0] > max) max = last[0]
    }
    if (Number.isFinite(min) && Number.isFinite(max) && min < max) natural = { min, max }
  }
  function applyAxis(): void {
    if (!chart || !zoomable) return
    rememberNatural()
    if (xWindow && !hasDz()) chart.setOption({ xAxis: { min: xWindow.min, max: xWindow.max } }, false)
  }

  // A BUILDER THAT SHIPS ITS OWN TIME BAR OWNS THE RANGE. yearBalanceOption carries a dataZoom slider under
  // its axis; where that exists it is the one control, so the two pointer tools move IT rather than pinning
  // the axis behind its back — otherwise the handles said one thing and the picture showed another.
  function dz(): { start: number; end: number } | null {
    const d = (chart?.getOption() as { dataZoom?: Array<{ start?: number; end?: number }> } | undefined)?.dataZoom
    const first = d && d[0]
    return first && typeof first.start === 'number' && typeof first.end === 'number' ? { start: first.start, end: first.end } : null
  }
  const hasDz = (): boolean => dz() !== null
  function readRange(): { min: number; max: number } | null {
    const z = dz()
    if (z && natural) {
      const span = natural.max - natural.min
      return { min: natural.min + (z.start / 100) * span, max: natural.min + (z.end / 100) * span }
    }
    return axisNow()
  }
  /**
   * Keeps the window inside the series. Both zooming out and panning can overshoot — zooming out can
   * compute a width wider than the whole year, panning can add an offset past an edge — and there's
   * nothing to show past the end of the series. Width is clamped first and only then shifted, so an
   * over-zoomed window lands on the full range rather than an equally-wide window hanging off the data.
   */
  function clampToNatural(min: number, max: number): { min: number; max: number } {
    if (!natural) return { min, max }
    const span = Math.min(max - min, natural.max - natural.min)
    const lo = Math.max(natural.min, Math.min(natural.max - span, min))
    return { min: lo, max: lo + span }
  }
  /** Does this window cover the whole range? Then it's not a window any more — see writeRange. */
  function isFullRange(w: { min: number; max: number }): boolean {
    if (!natural) return false
    const eps = (natural.max - natural.min) * 1e-6
    return w.min <= natural.min + eps && w.max >= natural.max - eps
  }
  /**
   * Writes the new window to both receivers, always:
   *  • this panel's own time bar, if it has one — otherwise its handles would say something different
   *    from the chart;
   *  • `onwindow`, the pair's shared window.
   *
   * Both must fire, or a paired chart (e.g. Productie/Verbruik) can drift apart: the panel that owns the
   * bar re-pins itself to its own window on every redraw (see applyAxis), which would silently overwrite
   * a fresh range the other panel just wrote through `onwindow` alone.
   */
  function writeRange(min: number, max: number): void {
    if (!chart) return
    const w = clampToNatural(min, max)
    // Fully zoomed out is the same as not zoomed at all, and must end in the same state as a double-click:
    // no window. Otherwise the pair stays pinned to a window that happens to cover the full range, and the
    // builder never draws on its own axis again.
    if (isFullRange(w)) { resetRange(); return }
    if (hasDz()) chart.dispatchAction({ type: 'dataZoom', startValue: w.min, endValue: w.max })
    onwindow?.(w)
  }
  // Resets both receivers for the same reason as writeRange: otherwise the shared window would stay on
  // the last zoom while this half already shows the full year again.
  function resetRange(): void {
    if (hasDz()) chart?.dispatchAction({ type: 'dataZoom', start: 0, end: 100 })
    onwindow?.(null)
  }
  // The slider's own position must survive a rebuild: setOption(opt, true) replaces the component and would
  // otherwise snap the handles back to the full year on every re-render of the column.
  function preservingZoom(run: () => void): void {
    const before = dz()
    run()
    if (before && (before.start > 0.01 || before.end < 99.99)) {
      chart?.dispatchAction({ type: 'dataZoom', start: before.start, end: before.end })
    }
  }
  let lastReported: { min: number; max: number } | null = null
  function reportRange(): void {
    const z = dz()
    const r = z && (z.start > 0.01 || z.end < 99.99) ? readRange() : null
    const same = (!r && !lastReported) ||
      (!!r && !!lastReported && Math.abs(r.min - lastReported.min) < 1e-6 && Math.abs(r.max - lastReported.max) < 1e-6)
    if (same) return
    lastReported = r
    onrange?.(r)
  }

  let drag: { x0: number; v0: number; pan?: { min: number; max: number } } | null = null
  function onDown(e: PointerEvent): void {
    if (!zoomable || !el) return
    if (pointerMode !== 'zoom' && pointerMode !== 'pan') return
    const v = xAt(e.clientX)
    if (v == null) return
    e.preventDefault()
    const x0 = e.clientX - el.getBoundingClientRect().left
    if (pointerMode === 'pan') {
      const now = axisNow()
      if (!now) return
      drag = { x0, v0: v, pan: now }
    } else {
      drag = { x0, v0: v }
      band = { left: x0, width: 0, dir: 'in' }
    }
    window.addEventListener('pointermove', onMove)
    window.addEventListener('pointerup', onUp)
  }
  function onMove(e: PointerEvent): void {
    if (!drag || !el) return
    const x = e.clientX - el.getBoundingClientRect().left
    if (drag.pan) {
      // THE GRABBED MOMENT STAYS UNDER THE POINTER. Written as a shift of the ORIGINAL window rather than of
      // the current one: the axis is rewritten between moves, so a delta measured against what is on screen
      // now would compound and the picture would run away from the hand.
      const width = el.getBoundingClientRect().width
      const span = drag.pan.max - drag.pan.min
      const min = drag.pan.min - ((x - drag.x0) / Math.max(1, width)) * span
      writeRange(min, min + span)
      return
    }
    band = { left: Math.min(drag.x0, x), width: Math.abs(x - drag.x0), dir: x < drag.x0 ? 'out' : 'in' }
  }
  function onUp(e: PointerEvent): void {
    window.removeEventListener('pointermove', onMove)
    window.removeEventListener('pointerup', onUp)
    const d = drag
    drag = null
    band = null
    if (!d || !el || d.pan) return
    const width = el.getBoundingClientRect().width
    const x1 = e.clientX - el.getBoundingClientRect().left
    if (Math.abs(x1 - d.x0) < 6) return          // a press, not a drag
    const v1 = xAt(e.clientX)
    const now = axisNow()
    if (v1 == null || !now) return
    if (x1 > d.x0) { writeRange(Math.min(d.v0, v1), Math.max(d.v0, v1)); return }
    // Dragging back is the exact inverse: what's on screen shrinks into the distance dragged across.
    // The result can be wider than the series itself; writeRange clamps that to the full range.
    const span = now.max - now.min
    const frac = Math.max(0.04, Math.abs(x1 - d.x0) / Math.max(1, width))
    const grown = span / frac
    const left = now.min - (Math.min(d.x0, x1) / Math.max(1, width)) * grown
    writeRange(left, left + grown)
  }
  function onDblClick(): void {
    if (!zoomable) return
    resetRange()
  }

  onMount(() => {
    let killed = false
    let tries = 0
    const tryInit = () => {
      if (killed || chart) return
      if (el && el.clientWidth > 100 && el.clientHeight > 40) {
        chart = echarts.init(el, null, { renderer: 'canvas' })
        try { chart.setOption(option(), true) } catch (e) { console.error('[ChartPanel] setOption failed:', e) }
        applyAxis()
        chart.on('dataZoom', reportRange)
        reportRange()
      } else if (tries++ < 200) {
        setTimeout(tryInit, 50)
      }
    }
    tryInit()
    const onResize = () => chart?.resize()
    window.addEventListener('resize', onResize)
    let ro: ResizeObserver | undefined
    try { ro = new ResizeObserver(() => chart?.resize()); if (el) ro.observe(el) } catch { /* no RO */ }
    return () => {
      killed = true
      window.removeEventListener('resize', onResize)
      ro?.disconnect()
      chart?.dispose()
      chart = undefined
    }
  })

  $effect(() => {
    themeState.current
    build
    hidden
    preservingZoom(() => {
      chart?.setOption(option(), true)
      applyAxis()
    })
  })

  $effect(() => {
    height // the aspect-cap fit hands a new height down; the canvas must follow it
    chart?.resize()
  })

  // The shared window works both ways: a panel without its own time bar takes it as a fixed axis, and a
  // panel WITH a time bar also follows it, so dragging either half of a pair moves both to the same
  // stretch of the year.
  $effect(() => {
    xWindow
    if (!chart || !zoomable) return
    if (xWindow) {
      if (hasDz()) chart.dispatchAction({ type: 'dataZoom', startValue: xWindow.min, endValue: xWindow.max })
      else chart.setOption({ xAxis: { min: xWindow.min, max: xWindow.max } }, false)
    } else if (hasDz()) chart.dispatchAction({ type: 'dataZoom', start: 0, end: 100 })
    else chart.setOption(option(), true)
  })

  $effect(() => {
    const driving = zoomable && (pointerMode === 'zoom' || pointerMode === 'pan')
    chart?.setOption({ tooltip: { show: !driving } }, false)
  })

  // PNG export: getDataURL over the live canvas, on a solid background (so the file is legible pasted
  // into a light/dark doc, not transparent) at 2x for print/slides. Filename derives from `label`.
  // Falls back to --lux-surface, then --lux-bg; if even that resolves empty the stylesheet failed to
  // load, and ECharts' own transparent default is the honest answer rather than an invented colour.
  function download() {
    if (!chart) return
    const bg = cssVar('--lux-surface') || cssVar('--lux-bg') || undefined
    const url = chart.getDataURL({ type: 'png', pixelRatio: 2, backgroundColor: bg })
    const a = document.createElement('a')
    const stem = (label || 'grafiek').replace(/[^\w.-]+/g, '-').replace(/^-+|-+$/g, '')
    a.href = url
    a.download = `lux-${stem}.png`
    document.body.appendChild(a)
    a.click()
    a.remove()
  }
</script>

<!-- role=presentation: the drag is a pointer affordance over a canvas that carries its own aria label, and
     every range it can reach is also reachable from the Period cell, so it adds no keyboard-only path. -->
<div class="group relative w-full" class:is-zoom={zoomable && pointerMode === 'zoom'} class:is-pan={zoomable && pointerMode === 'pan'}
     role="presentation" onpointerdown={onDown} ondblclick={onDblClick}>
  <div bind:this={el} class="w-full" style="height:{height}px"></div>
  {#if band}
    <span class="cp-band" data-dir={band.dir} style={`left:${band.left}px;width:${band.width}px`} aria-hidden="true"></span>
  {/if}
  <!-- Uses the token focus ring rather than ring-accent/50, which measures 2.22-2.60:1 against the
       surfaces it lands on — below WCAG 1.4.11's 3:1 non-text minimum; the token ring measures 4.19:1
       worst case. focus-visible:opacity-100 still fades the button in when reached by keyboard. -->
  <button
    type="button"
    onclick={download}
    title={t('chart.download.title')}
    aria-label={tf('chart.download.aria', { label })}
    class="absolute right-1 top-1 z-10 grid h-7 w-7 place-items-center rounded-md border border-border bg-surface/85 text-muted opacity-0 shadow-sm backdrop-blur-sm transition hover:text-accent focus-visible:opacity-100 group-hover:opacity-100">
    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
      <path d="M7 10l5 5 5-5" />
      <path d="M12 15V3" />
    </svg>
  </button>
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
  .cp-band[data-dir='out'] { background: none; border: 1px dashed var(--lux-accent); }
  .is-zoom { cursor: crosshair; touch-action: none; }
  .is-pan { cursor: grab; touch-action: none; }
  .is-pan:active { cursor: grabbing; }
</style>
