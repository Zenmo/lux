<script lang="ts">
  // ⓘ-knop + popover met 3 niveaus (wat / zo lees je het / herkomst). Position: fixed + met JS berekende
  // coördinaten, zodat de popover NIET geclipt wordt door de overflow-scroll van het resultatenpaneel.
  // Toegankelijk: knop met aria-expanded, popover met role="dialog"; sluit op Escape, buiten-klik, scroll/resize.
  // E2 focus repair: the three `focus-visible:outline-none` overrides are gone. Two of them replaced the
  // token ring (2px --lux-focus, 4.19:1 or better) with `ring-accent/50`, which the E0 audit measured at
  // 2.22-2.60:1 — below the WCAG 1.4.11 non-text minimum of 3:1. The third removed it with nothing in its
  // place. Letting lux-tokens.css:229 stand is the compliant indicator and needs no per-component rule.
  import { tick } from 'svelte'
  import type { ChartInfo } from '../chartInfo.js'
  import { t, tf } from '../i18n/labels.js'

  let { title = '', info }: { title?: string; info: ChartInfo } = $props()

  let open = $state(false)
  let btn = $state<HTMLButtonElement | undefined>(undefined)
  let pop = $state<HTMLDivElement | undefined>(undefined)
  let top = $state(0)
  let left = $state(0)

  async function toggle() {
    open = !open
    if (open) { await tick(); position(); pop?.focus() }
  }
  function position() {
    if (!btn || !pop) return
    const r = btn.getBoundingClientRect()
    const w = pop.offsetWidth, h = pop.offsetHeight
    const m = 8
    left = Math.min(Math.max(m, r.right - w), window.innerWidth - w - m)
    if (r.bottom + h + m <= window.innerHeight) top = r.bottom + 6
    else if (r.top - h - m >= 0) top = r.top - h - 6
    else top = Math.max(m, window.innerHeight - h - m)
  }
  function close(refocus = true) {
    open = false
    if (refocus) btn?.focus()
  }

  $effect(() => {
    if (!open) return
    const reposition = () => position()
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') { e.stopPropagation(); close() } }
    const onPointer = (e: PointerEvent) => {
      const t = e.target as Node
      if (btn?.contains(t) || pop?.contains(t)) return
      close(false)
    }
    window.addEventListener('scroll', reposition, true)
    window.addEventListener('resize', reposition)
    window.addEventListener('keydown', onKey, true)
    document.addEventListener('pointerdown', onPointer, true)
    return () => {
      window.removeEventListener('scroll', reposition, true)
      window.removeEventListener('resize', reposition)
      window.removeEventListener('keydown', onKey, true)
      document.removeEventListener('pointerdown', onPointer, true)
    }
  })
</script>

<button
  bind:this={btn}
  type="button"
  onclick={toggle}
  aria-expanded={open}
  aria-label={tf('info.button.explain', { title })}
  class="grid h-5 w-5 place-items-center rounded-full border border-border text-faint transition hover:border-accent hover:text-accent {open ? 'border-accent text-accent' : ''}">
  <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
    <line x1="12" y1="11" x2="12" y2="16" /><circle cx="12" cy="7.5" r="0.6" fill="currentColor" stroke="none" />
  </svg>
</button>

{#if open}
  <div
    bind:this={pop}
    role="dialog"
    aria-label={tf('info.dialog.explain', { title })}
    tabindex="-1"
    style="top:{top}px; left:{left}px"
    class="lux-scroll fixed z-50 max-h-[70vh] w-[300px] max-w-[calc(100vw-16px)] overflow-y-auto rounded-lg border border-border-strong bg-overlay p-4 shadow-lg">
    <div class="mb-2 flex items-start justify-between gap-2">
      <h4 class="font-heading text-sm font-semibold text-text">{title}</h4>
      <button type="button" onclick={() => close()} aria-label={t('common.close')} class="-mr-1 -mt-1 grid h-6 w-6 place-items-center rounded text-faint hover:text-text">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
      </button>
    </div>
    {#if info.what}<p class="text-sm text-text">{t(info.what)}</p>{/if}
    {#if info.read}
      <div class="mt-3">
        <div class="mb-1 text-xs font-semibold uppercase tracking-wide text-accent">{t('info.section.read')}</div>
        <p class="text-xs text-muted">{t(info.read)}</p>
      </div>
    {/if}
    {#if info.source}
      <div class="mt-3 border-t border-border pt-2">
        <div class="mb-1 text-xs font-semibold uppercase tracking-wide text-faint">{t('info.section.source')}</div>
        <p class="text-xs text-faint">{t(info.source)}</p>
      </div>
    {/if}
  </div>
{/if}
