<script lang="ts">
  // ECharts wrapper, LUX-themed. Init once, after the container has a real (settled) width. Uses setTimeout
  // polling rather than requestAnimationFrame/ResizeObserver for the initial size wait — those don't fire in a
  // backgrounded/headless tab, whereas setTimeout does. Resizes on window 'resize' + a ResizeObserver (for
  // real, foregrounded browsers). The reactive effect re-applies the option on theme switch + data change.
  import * as echarts from 'echarts'
  import { onMount } from 'svelte'
  import { themeState } from '../theme.svelte.js'
  import { cssVar } from '../format.js'

  // `build` returns an ECharts option object; typed `any` at this boundary because the option builders live in
  // the (still-JS) charts.js. `label` is an optional a11y/debug hint AND the PNG-export filename stem.
  let { build, height = 260, label = '' }: { build: () => any; height?: number; label?: string } = $props()
  let el: HTMLDivElement | undefined
  let chart: echarts.ECharts | undefined

  onMount(() => {
    let killed = false
    let tries = 0
    const tryInit = () => {
      if (killed || chart) return
      if (el && el.clientWidth > 100 && el.clientHeight > 40) {
        chart = echarts.init(el, null, { renderer: 'canvas' })
        try { chart.setOption(build(), true) } catch (e) { console.error('[ChartPanel] setOption failed:', e) }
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
  })

  // PNG export: getDataURL over the live canvas, on a SOLID surface background (so the file is legible when
  // pasted into a light/dark doc, not transparent) at 2× for print/slides. Filename derives from `label`.
  function download() {
    if (!chart) return
    const bg = cssVar('--lux-surface') || (themeState.current === 'dark' ? '#16181d' : '#ffffff')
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

<div class="group relative w-full">
  <div bind:this={el} class="w-full" style="height:{height}px"></div>
  <button
    type="button"
    onclick={download}
    title="Download deze grafiek als PNG-afbeelding"
    aria-label={`Download grafiek ${label} als afbeelding`}
    class="absolute right-1 top-1 z-10 grid h-7 w-7 place-items-center rounded-md border border-border bg-surface/85 text-muted opacity-0 shadow-sm backdrop-blur-sm transition hover:text-accent focus-visible:opacity-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 group-hover:opacity-100">
    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
      <path d="M7 10l5 5 5-5" />
      <path d="M12 15V3" />
    </svg>
  </button>
</div>
