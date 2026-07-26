<script lang="ts">
  /**
   * R2 — "Welke assets moeten meegenomen worden in de totaal berekening?"
   *
   * The original's CAPEX/OPEX configuration window, the last dialog behind the click chain "Financieel > CAPEX >
   * Klik hier om de CAPEX en OPEX berekening te configureren". Two screenshots are the ground truth:
   *   C:\dev\lux2\screenshots-anylogic\chrome_T5NZ95YIuS.png  — over the main screen's CAPEX & OPEX panel
   *   C:\dev\lux2\screenshots-anylogic\chrome_GbaQkUBXQh.png  — over the company portal's CAPEX & OPEX panel
   * Both show the same card: a centred two-line title, one small line of instruction, then 15 check-boxes in
   * two columns (8 left, 7 right), and a single close button in the top-right corner. There is no OK/Cancel —
   * a tick takes effect immediately, so this component reports every change up and keeps no copy of the state.
   *
   * WHAT IS DATA, WHAT IS LOCAL. The rows come from `capexAssets.ts`, which maps each caption onto the engine's
   * own `ASSET_ORDER` (RapidRunSerializer.java:874-879 — the same 15-entry list the source calls
   * `c_includeAssetSelection`). Which of the 15 have numbers is read off the payload the engine already sent:
   * a row the engine did not send, or sent with count 0, is DISABLED and says why in words. Nothing is drawn as
   * a zero to fill a hole.
   *
   * COLOUR CARRIES NOTHING (standing rule — Auke is colourblind). A ticked row is: the check-mark shape, the
   * label in bold, and the words in the footer count. A disabled row is: an empty box, the label in the faint
   * text colour, AND its written reason next to it. Every state is readable in greyscale.
   *
   * The Dutch strings are hardcoded on purpose, exactly as NotBuiltYet.svelte explains: the locale tables are
   * owned by the open translation PRs (#42 / #50 / #53) and are off limits, so this joins the i18n batch after.
   */
  import { tick } from 'svelte'
  import { CAPEX_ASSET_ROWS, capexRowModel, defaultIncludedAssets, toggleIncluded } from '../capexAssets'
  import type { CapexRowModel } from '../capexAssets'
  import type { CapexOpexAsset } from '../charts'

  let {
    open = false,
    assets = [],
    included = defaultIncludedAssets(),
    onchange,
    onclose,
    scopeLabel = '',
    idPrefix = 'capexcfg',
  }: {
    /** Driven by the panel's existing `capexConfigOpen` boolean. */
    open?: boolean
    /** The payload's CAPEX/OPEX asset list — `costs.capexOpex.assets`, exactly as the engine sent it. */
    assets?: readonly CapexOpexAsset[] | null
    /**
     * The keys that count in the total right now. The caller owns this state; the default is the original's
     * own start state (all 15 ticked, Variables.xml), so a mount that forgets to pass it shows the payload
     * unfiltered instead of silently drawing every asset as left out.
     */
    included?: readonly string[]
    /** Fires with the complete new key list on every tick; the caller owns the state. */
    onchange?: (next: string[]) => void
    onclose?: () => void
    /** Optional: whose numbers these are ("het hele model", a connection id) — shown under the title. */
    scopeLabel?: string
    /** Set a second value when two of these live on one screen, so the element ids stay unique. */
    idPrefix?: string
  } = $props()

  const rows = $derived<CapexRowModel[]>(capexRowModel(assets, included))
  const left = $derived(rows.filter((r) => r.column === 1))
  const right = $derived(rows.filter((r) => r.column === 2))
  const nServed = $derived(rows.filter((r) => !r.disabled).length)
  const nIncluded = $derived(rows.filter((r) => r.state === 'included').length)
  const nDead = $derived(rows.filter((r) => r.disabled).length)

  const titleId = $derived(`${idPrefix}-title`)
  const hintId = $derived(`${idPrefix}-hint`)

  let card = $state<HTMLDivElement | undefined>(undefined)
  let closeBtn = $state<HTMLButtonElement | undefined>(undefined)
  $effect(() => { if (open) void tick().then(() => closeBtn?.focus()) })

  function toggle(key: string): void {
    onchange?.(toggleIncluded(included, key))
  }

  /** Escape closes; Tab stays inside the card (aria-modal is true, so the ring may not leak to the page). */
  function onKeydown(e: KeyboardEvent): void {
    if (e.key === 'Escape') { e.stopPropagation(); onclose?.(); return }
    if (e.key !== 'Tab' || !card) return
    const focusable = Array.from(
      card.querySelectorAll<HTMLElement>('button, [href], input:not([disabled]), select, textarea, [tabindex]:not([tabindex="-1"])'),
    ).filter((el) => el.offsetParent !== null)
    if (focusable.length === 0) return
    const first = focusable[0]
    const last = focusable[focusable.length - 1]
    const activeEl = document.activeElement
    if (!e.shiftKey && activeEl === last) { e.preventDefault(); first?.focus() }
    else if (e.shiftKey && activeEl === first) { e.preventDefault(); last?.focus() }
  }
</script>

{#snippet checkRow(r: CapexRowModel)}
  <!-- One check-box row. `data-state` is the machine-readable state for a test; the human-readable one is the
       tick, the label weight and (for a disabled row) the sentence behind it. -->
  <label class="cx__row" class:cx__row--dead={r.disabled} data-asset={r.key} data-state={r.state}>
    <input
      type="checkbox"
      class="cx__box"
      checked={r.state === 'included'}
      disabled={r.disabled}
      aria-describedby={r.disabled ? `${idPrefix}-why-${r.key}` : undefined}
      onchange={() => toggle(r.key)} />
    <span class="cx__labels">
      <span class="cx__label">{r.label}</span>
      {#if r.disabled}
        <span class="cx__why" id={`${idPrefix}-why-${r.key}`}>{r.reason}</span>
      {/if}
    </span>
  </label>
{/snippet}

{#if open}
  <!-- The scrim: a click on the backdrop itself closes (`target === currentTarget`, so a click inside the card
       is simply not the backdrop and needs no stopPropagation on the card). Both handlers sit here, so Escape
       works wherever the focus is inside the dialog and the card stays a plain non-interactive container. -->
  <div
    class="cx__scrim"
    data-testid="capex-config-scrim"
    role="presentation"
    onclick={(e) => { if (e.target === e.currentTarget) onclose?.() }}
    onkeydown={onKeydown}>
    <div
      bind:this={card}
      class="cx"
      role="dialog"
      aria-modal="true"
      aria-labelledby={titleId}
      aria-describedby={hintId}
      data-testid="capex-config-modal"
      tabindex="-1">

      <button
        bind:this={closeBtn}
        type="button"
        class="cx__close"
        data-testid="capex-config-close"
        aria-label="Sluiten"
        onclick={() => onclose?.()}>
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"
             stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
      </button>

      <h2 class="cx__title" id={titleId}>Welke assets moeten meegenomen<br />worden in de totaal berekening?</h2>
      <p class="cx__hint" id={hintId}>(Selecteer welke assets wel moeten worden meegenomen)</p>
      {#if scopeLabel}
        <p class="cx__scope">Geldt voor: {scopeLabel}</p>
      {/if}

      <div class="cx__cols">
        <div class="cx__col">{#each left as r (r.key)}{@render checkRow(r)}{/each}</div>
        <div class="cx__col">{#each right as r (r.key)}{@render checkRow(r)}{/each}</div>
      </div>

      <!-- The count in words, so the state of the dialog reads without looking at 15 boxes — and so the grey
           rows are explained once instead of fifteen times. All three numbers are counts of what the engine
           sent; none of them is a euro. -->
      <p class="cx__foot" data-testid="capex-config-count">
        Meegerekend: <b>{nIncluded}</b> van de <b>{nServed}</b> assets die deze doorrekening heeft.
        {#if nDead > 0}
          De {nDead} grijze regels zitten niet in deze doorrekening — daarvoor stuurt de engine geen
          CAPEX/OPEX, dus er valt niets aan of uit te vinken.
        {/if}
        {#if nServed > 0 && nIncluded === 0}
          Met niets aangevinkt staan CAPEX en OPEX op € 0 — dat is de uitkomst van je keuze, geen meting.
        {/if}
      </p>
      <p class="cx__foot cx__foot--faint">
        {CAPEX_ASSET_ROWS.length} assets in de lijst van het origineel; een vinkje weglaten haalt het
        jaarbedrag van dat asset uit het CAPEX/OPEX-totaal, het rekent niets nieuw uit.
      </p>
    </div>
  </div>
{/if}

<style>
  /* Tokens only — no literal colour, size or radius in this file. The card is the original's white dialog with
     a thin outline; on the dark theme --lux-surface is the near-black panel, so it flips with the app. */
  .cx__scrim {
    position: fixed;
    inset: 0;
    z-index: var(--lux-z-drawer);
    display: grid;
    place-items: center;
    padding: var(--lux-space-4);
    background: color-mix(in srgb, var(--lux-bg) 62%, transparent);
    /* Literal duration, like Onboarding.svelte: --lux-transition is "140ms ease" and would repeat the timing
       function inside the animation shorthand. */
    animation: cxfade 0.18s ease both;
  }
  .cx {
    position: relative;
    width: min(560px, 100%);
    max-height: calc(100vh - 2 * var(--lux-space-5));
    overflow-y: auto;
    padding: var(--lux-space-5) var(--lux-space-5) var(--lux-space-4);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-3);
  }
  /* Same 32 px round icon button as the app header and the splash close, so it reads as one control family. */
  .cx__close {
    position: absolute;
    top: var(--lux-space-3);
    right: var(--lux-space-3);
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-full);
    background: transparent;
    color: var(--lux-text-muted);
    cursor: pointer;
    transition: color var(--lux-transition), border-color var(--lux-transition);
  }
  .cx__close:hover { color: var(--lux-accent); border-color: var(--lux-accent-border); }

  .cx__title {
    margin: 0 var(--lux-space-7);
    font: 600 var(--lux-text-lg)/1.25 var(--lux-font-heading);
    color: var(--lux-text);
    text-align: center;
    text-wrap: balance;
  }
  .cx__hint {
    margin-top: var(--lux-space-2);
    font-size: var(--lux-text-xs);
    color: var(--lux-text-muted);
    text-align: center;
  }
  .cx__scope {
    margin-top: var(--lux-space-1);
    font-size: var(--lux-text-xs);
    color: var(--lux-text-faint);
    text-align: center;
  }

  /* 8 left / 7 right, the original's split. Under 460 px the two columns become one — the labels are long
     enough that side-by-side would truncate. */
  .cx__cols {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--lux-space-2) var(--lux-space-5);
    margin-top: var(--lux-space-5);
  }
  @media (max-width: 460px) { .cx__cols { grid-template-columns: 1fr; } }
  .cx__col { display: flex; flex-direction: column; gap: var(--lux-space-1); min-width: 0; }

  /* 30 px = the remake's native CheckBox height (measured in the remake clone's Levels XML) and clears the
     >=24 px hit target of DESIGN.md §0.8 — the same number Checkbox.svelte stands on. */
  .cx__row {
    display: flex;
    align-items: flex-start;
    gap: var(--lux-space-2);
    min-height: 30px;
    padding: var(--lux-space-1) 0;
    cursor: pointer;
  }
  .cx__row--dead { cursor: not-allowed; }
  .cx__box {
    flex: none;
    width: 18px;
    height: 18px;
    margin-top: 1px;
    accent-color: var(--lux-accent-fill);
  }
  .cx__labels { display: flex; flex-direction: column; min-width: 0; }
  /* Weight is the second cue next to the tick: a counted asset is bold, an un-ticked one is not, a disabled
     one is faint as well. Three cues, no hue among them. */
  .cx__label {
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-sm);
    line-height: 1.25;
    color: var(--lux-text);
  }
  .cx__row[data-state='included'] .cx__label { font-weight: 700; }
  .cx__row[data-state='excluded'] .cx__label { font-weight: 400; color: var(--lux-text-muted); }
  .cx__row--dead .cx__label { font-weight: 400; color: var(--lux-text-faint); }
  .cx__why {
    margin-top: 1px;
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    line-height: 1.3;
    color: var(--lux-text-faint);
  }

  .cx__foot {
    margin-top: var(--lux-space-4);
    padding-top: var(--lux-space-3);
    border-top: 1px solid var(--lux-border);
    font-family: var(--lux-font-body);
    font-size: var(--lux-text-xs);
    line-height: 1.4;
    color: var(--lux-text-muted);
  }
  .cx__foot b { font-variant-numeric: tabular-nums; color: var(--lux-text); }
  .cx__foot--faint { margin-top: var(--lux-space-2); padding-top: 0; border-top: 0; color: var(--lux-text-faint); }

  @keyframes cxfade { from { opacity: 0; } to { opacity: 1; } }
  @media (prefers-reduced-motion: reduce) { .cx__scrim { animation: none; } }
</style>
