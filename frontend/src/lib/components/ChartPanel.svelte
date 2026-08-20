<script lang="ts">
  // ECharts wrapper, LUX-themed. Init once, after the container has a real (settled) width. Uses setTimeout
  // polling rather than requestAnimationFrame/ResizeObserver for the initial size wait — those don't fire in a
  // backgrounded/headless tab, whereas setTimeout does. Resizes on window 'resize' + a ResizeObserver (for
  // real, foregrounded browsers). The reactive effect re-applies the option on theme switch + data change.
  import * as echarts from 'echarts'
  import { onMount } from 'svelte'
  import { themeState } from '../theme.svelte.js'
  import { cssVar } from '../format.js'
  import { t, tf } from '../i18n/labels'

  // `build` returns an ECharts option object; typed `any` at this boundary because the option builders live in
  // the (still-JS) charts.js. `label` is an optional a11y/debug hint AND the PNG-export filename stem.
  let { build, height = 260, label = '', pointerMode = 'read', zoomable = false, xWindow = null, onwindow = undefined }:
    { build: () => any; height?: number; label?: string
      pointerMode?: 'read' | 'zoom'                    // read = hover the values; zoom = drag the x range
      zoomable?: boolean                               // draw the rubber band and accept the two gestures
      xWindow?: { min: number; max: number } | null    // the x range to show; null = the builder's own
      onwindow?: (w: { min: number; max: number } | null) => void } = $props()
  let el: HTMLDivElement | undefined
  let chart: echarts.ECharts | undefined
  let band = $state<{ left: number; width: number; dir: 'in' | 'out' } | null>(null)

  // THE TWO GESTURES. They move the x axis ITSELF, not a dataZoom: every builder here pins its axis
  // (`xAxis: { type: 'value', min: 0, max: 168 }` and friends), and an explicit min/max wins over a
  // dataZoom window — measured, the dataZoom moved to 23.8-47.6 % and the picture did not budge.
  // The chosen range lives in the PARENT, so the two panels of Consumptie/Productie always show the
  // same stretch of the week instead of drifting apart.
  function xAt(clientX: number): number | null {
    if (!chart || !el) return null
    const r = el.getBoundingClientRect()
    const v = chart.convertFromPixel({ gridIndex: 0 }, [clientX - r.left, 0]) as number[] | number
    const x = Array.isArray(v) ? v[0] : v
    return Number.isFinite(x) ? x : null
  }
  function axisNow(): { min: number; max: number } | null {
    if (xWindow) return xWindow
    const ax = (chart?.getOption() as { xAxis?: Array<{ min?: unknown; max?: unknown }> } | undefined)?.xAxis?.[0]
    if (ax && typeof ax.min === 'number' && typeof ax.max === 'number') return { min: ax.min, max: ax.max }
    return null
  }
  function applyAxis(): void {
    if (!chart || !zoomable) return
    if (xWindow) chart.setOption({ xAxis: { min: xWindow.min, max: xWindow.max } }, false)
  }

  let drag: { x0: number; v0: number } | null = null
  function onDown(e: PointerEvent): void {
    if (!zoomable || pointerMode !== 'zoom' || !el) return
    const v = xAt(e.clientX)
    if (v == null) return
    e.preventDefault()
    drag = { x0: e.clientX - el.getBoundingClientRect().left, v0: v }
    band = { left: drag.x0, width: 0, dir: 'in' }
    window.addEventListener('pointermove', onMove)
    window.addEventListener('pointerup', onUp)
  }
  function onMove(e: PointerEvent): void {
    if (!drag || !el) return
    const x = e.clientX - el.getBoundingClientRect().left
    band = { left: Math.min(drag.x0, x), width: Math.abs(x - drag.x0), dir: x < drag.x0 ? 'out' : 'in' }
  }
  function onUp(e: PointerEvent): void {
    window.removeEventListener('pointermove', onMove)
    window.removeEventListener('pointerup', onUp)
    const d = drag
    drag = null
    band = null
    if (!d || !el) return
    const width = el.getBoundingClientRect().width
    const x1 = e.clientX - el.getBoundingClientRect().left
    if (Math.abs(x1 - d.x0) < 6) return          // a press, not a drag
    const v1 = xAt(e.clientX)
    const now = axisNow()
    if (v1 == null || !now) return
    if (x1 > d.x0) { onwindow?.({ min: Math.min(d.v0, v1), max: Math.max(d.v0, v1) }); return }
    // dragging back is the exact inverse: what is on screen shrinks into the distance dragged across
    const span = now.max - now.min
    const frac = Math.max(0.04, Math.abs(x1 - d.x0) / Math.max(1, width))
    const grown = span / frac
    const left = now.min - (Math.min(d.x0, x1) / Math.max(1, width)) * grown
    onwindow?.({ min: left, max: left + grown })
  }
  function onDblClick(): void {
    if (!zoomable) return
    onwindow?.(null)
  }

  onMount(() => {
    let killed = false
    let tries = 0
    const tryInit = () => {
      if (killed || chart) return
      if (el && el.clientWidth > 100 && el.clientHeight > 40) {
        chart = echarts.init(el, null, { renderer: 'canvas' })
        try { chart.setOption(build(), true) } catch (e) { console.error('[ChartPanel] setOption failed:', e) }
        applyAxis()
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
    chart?.setOption(build(), true)
    applyAxis()
  })

  $effect(() => {
    height // the aspect-cap fit hands a new height down; the canvas must follow it
    chart?.resize()
  })

  $effect(() => {
    xWindow
    if (!chart || !zoomable) return
    if (xWindow) chart.setOption({ xAxis: { min: xWindow.min, max: xWindow.max } }, false)
    else chart.setOption(build(), true)
  })

  $effect(() => {
    const zooming = zoomable && pointerMode === 'zoom'
    chart?.setOption({ tooltip: { show: !zooming } }, false)
  })

  // PNG export: getDataURL over the live canvas, on a SOLID surface background (so the file is legible when
  // pasted into a light/dark doc, not transparent) at 2× for print/slides. Filename derives from `label`.
  // E5: the fallback used to be two hardcoded colour literals, and the dark one matched no LUX surface at
  // all (the E0 audit, §2.2, measured it against --lux-surface and found no such colour in the palette).
  // Both themes now fall back to --lux-bg; if even that resolves empty the stylesheet did not load, and
  // ECharts' own transparent default is then the honest answer rather than an invented colour.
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
<div class="group relative w-full" class:is-zoom={zoomable && pointerMode === 'zoom'}
     role="presentation" onpointerdown={onDown} ondblclick={onDblClick}>
  <div bind:this={el} class="w-full" style="height:{height}px"></div>
  {#if band}
    <span class="cp-band" data-dir={band.dir} style={`left:${band.left}px;width:${band.width}px`} aria-hidden="true"></span>
  {/if}
  <!-- E5 focus repair (E0 audit §6.2 variant 5): this button removed the token focus ring and replaced it with
       ring-accent/50, which measures 2.22-2.60:1 against the surfaces it lands on — below WCAG 1.4.11's 3:1
       non-text minimum. Dropping outline-none + ring lets the token rule stand (4.19:1 worst case);
       focus-visible:opacity-100 still fades the button in when it is reached by keyboard. -->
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
</style>
