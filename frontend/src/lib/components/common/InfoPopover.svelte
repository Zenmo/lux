<script lang="ts">
  // ⓘ-knop + popover met 3 niveaus (wat / zo lees je het / herkomst). Position: fixed + met JS berekende
  // coördinaten, zodat de popover NIET geclipt wordt door de overflow-scroll van het resultatenpaneel.
  // Toegankelijk: knop met aria-expanded, popover met role="dialog"; sluit op Escape, buiten-klik, scroll/resize.
  // E2 focus repair: the three `focus-visible:outline-none` overrides are gone. Two of them replaced the
  // token ring (2px --lux-focus, 4.19:1 or better) with `ring-accent/50`, which the E0 audit measured at
  // 2.22-2.60:1 — below the WCAG 1.4.11 non-text minimum of 3:1. The third removed it with nothing in its
  // place. Letting lux-tokens.css:229 stand is the compliant indicator and needs no per-component rule.
  import { tick } from 'svelte'
  import { CONTROL_INFO } from '../../chartInfo.js'
  import type { ChartInfo } from '../../chartInfo.js'
  import { LABELS, t, tf } from '../../i18n/labels.js'
  import type { LabelKey } from '../../i18n/labels.js'
  import { LANGS } from '../../i18n/lang.svelte'

  let { title = '', info }: { title?: string; info: ChartInfo } = $props()

  // ── WHAT THE POPOVER SAYS ───────────────────────────────────────────────────────────────────────────────
  // Two kinds of caller land here and they hand in two different things:
  //   ResultsPanel  → a ROW NAME from the string table (`info.<chart>.what`), to be looked up with `t()`.
  //   ControlPanel  → text it already resolved: the engine's own help text for that slider (GET /catalog →
  //                   `infoTexts`), or — when the engine serves none — the "nog niet gebouwd" placeholder.
  // `say()` therefore looks a string up only when it IS a row name and prints it as it stands otherwise.
  // This is also a repair: since the texts moved into the table (A-16), `t()` was called on BOTH kinds, and
  // `t()` dereferences `LABELS[key]` unguarded — so opening a slider or scenario ⓘ threw. (Auke, 27 juli)
  const isKey = (s: string): s is LabelKey => Object.prototype.hasOwnProperty.call(LABELS, s)
  const say = (s: string): string => (isKey(s) ? t(s) : s)

  // The engine serves no help text for 9 sliders and for none of the scenarios; ControlPanel then hands in
  // the placeholder row. Their explanations live in the string table instead, listed per control name in
  // `CONTROL_INFO` (lib/chartInfo.ts). THE ENGINE STILL WINS: the table row is only used when the text handed
  // in IS that placeholder, so a served `infoTexts` entry is never overruled. (Auke, 27 juli)
  const PLACEHOLDER_ROWS = ['controls.info.scenario', 'controls.info.slider'] as const
  const isPlaceholder = (text: string, name: string): boolean =>
    PLACEHOLDER_ROWS.some((k) => LANGS.some((l) => text === tf(k, { name }, l)))

  const whatText = $derived.by(() => {
    const shown = info.what ? say(info.what) : ''
    const own = CONTROL_INFO[title]
    return own && shown && isPlaceholder(shown, title) ? t(own) : shown
  })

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
  class="grid h-6 w-6 shrink-0 place-items-center rounded-full border border-border text-faint transition hover:border-accent hover:text-accent {open ? 'border-accent text-accent' : ''}">
  <!-- THE "i", AT THE ORIGINAL'S RATIO (Auke, 27 juli: "maak de i groter, dezelfde verhouding als in de
       AnyLogic applicatie"). MEASURED, not guessed: screenshots-anylogic\chrome_nJ9BPgvLTa.png, three ⓘ
       icons read off the pixels (two scenario rows in the left rail + the "Consumptie" chart title) and all
       three identical — circle 15 px across, glyph (dot top to stem bottom) 8 px = 0.53 of the diameter,
       ring stroke ≈1.5 px, stem ≈1.3 px wide. The old glyph was 4.5 px in a 20 px circle = 0.23, so it read
       as a speck. Here: button 24 px, dot 1.6→4.4 and stem 6.2→14.4 inside a 16 px box that is centred in
       it, i.e. glyph 12.8 px = 0.533 of 24 — the measured ratio exactly. Stem 2.2 px (9 % of the diameter,
       the original's 8.7 %); dot 2.8 px (12 %, the original's 13 %). -->
  <svg viewBox="0 0 16 16" width="16" height="16" fill="none" stroke="currentColor" aria-hidden="true">
    <circle cx="8" cy="3" r="1.4" fill="currentColor" stroke="none" />
    <line x1="8" y1="7.3" x2="8" y2="13.3" stroke-width="2.2" stroke-linecap="round" />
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
    {#if whatText}<p class="text-sm text-text">{whatText}</p>{/if}
    {#if info.read}
      <div class="mt-3">
        <div class="mb-1 text-xs font-semibold uppercase tracking-wide text-accent">{t('info.section.read')}</div>
        <p class="text-xs text-muted">{say(info.read)}</p>
      </div>
    {/if}
    {#if info.source}
      <div class="mt-3 border-t border-border pt-2">
        <div class="mb-1 text-xs font-semibold uppercase tracking-wide text-faint">{t('info.section.source')}</div>
        <p class="text-xs text-faint">{say(info.source)}</p>
      </div>
    {/if}
  </div>
{/if}
