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

<!-- `lux-chart-host` is the handle A-47 needs: the results panel greys every chart on the screen with ONE
     rule that targets this class, so no chart can be left at full strength while the tiles beside it are
     dimmed. It carries no styling of its own here — it is a name, not a look. -->
<div class="lux-chart-host group relative w-full">
  <div bind:this={el} class="w-full" style="height:{height}px"></div>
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
