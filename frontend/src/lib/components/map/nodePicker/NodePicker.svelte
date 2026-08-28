<script lang="ts">
  // The GridNode pop-up (issue #151) — the one component App.svelte mounts, and the ONLY place that knows
  // there is more than one design.
  //
  // Three variants live side by side on this branch so they can be compared in a running app instead of in a
  // screenshot: A "Lijst" (the building picker's shape), B "Belastingkaarten" (a load bar per child), C
  // "Schema" (one hop of the grid, drawn). They take the same props, emit the same two events and render the
  // same `downstreamOf(...)` object, so switching between them changes LAYOUT and nothing else.
  //
  // WHEN A VARIANT WINS: `node tools/pick-node-picker-variant.mjs <a|b|c>` rewrites this file into a plain
  // re-export of the chosen component, deletes the other two and deletes `variant.ts` and the strip below.
  // What is left is one component with no switch, no query parameter and no env var — a normal feature,
  // mergeable into main on its own branch.
  import { t, tf } from '../../../i18n/labels'
  import { downstreamOf, type GeoLike, type ResultsLike } from './downstream'
  import { activeVariant, VARIANTS, VARIANT_PARAM, variantHref, type Variant } from './variant'
  import NodePickerA from './NodePickerA.svelte'
  import NodePickerB from './NodePickerB.svelte'
  import NodePickerC from './NodePickerC.svelte'

  let { nodeId, geo, data = null, selectedId = null, onpick, onclose }: {
    /** The clicked grid node. */
    nodeId: string
    /** `GET /geo` — the topology this pop-up reads. */
    geo: GeoLike | null | undefined
    /** The bulk results payload, for capacity/peaks. null in the static snapshot. */
    data?: ResultsLike | null
    /** Which row is currently the results scope. */
    selectedId?: string | null
    onpick?: (sel: { type: 'node' | 'gc'; id: string }) => void
    onclose?: () => void
  } = $props()

  const down = $derived(downstreamOf(nodeId, geo, data))

  // Held in state, not re-read per render: the strip switches the design in place (replaceState, no reload),
  // and a plain `activeVariant()` call would not notice its own query-string write.
  let variant = $state<Variant>(activeVariant())
  const VARIANT_NAME: Readonly<Record<Variant, string>> = { a: 'A', b: 'B', c: 'C' }

  function choose(v: Variant) {
    variant = v
    // replaceState, not pushState: cycling three designs should not bury the map behind three back presses.
    if (typeof history !== 'undefined' && typeof location !== 'undefined') {
      history.replaceState(history.state, '', variantHref(v))
    }
  }
</script>

<div class="np-shell">
  {#if variant === 'b'}
    <NodePickerB {down} {selectedId} {onpick} {onclose} />
  {:else if variant === 'c'}
    <NodePickerC {down} {selectedId} {onpick} {onclose} />
  {:else}
    <NodePickerA {down} {selectedId} {onpick} {onclose} />
  {/if}

  <!-- THE COMPARISON STRIP. Belongs to this branch only; pick-node-picker-variant.mjs deletes it together
       with the switch above, so nothing variant-shaped can reach main by accident. -->
  <div class="np-strip lux-panel" data-testid="node-picker-variants" title={t('map.node.variantHint')}>
    <span class="np-strip__label">{t('map.node.variant')}</span>
    {#each VARIANTS as v (v)}
      <a class="np-strip__btn" class:np-strip__btn--on={variant === v} aria-current={variant === v ? 'true' : undefined}
         href={variantHref(v)} data-variant={v}
         onclick={(e) => { e.preventDefault(); choose(v) }}>{VARIANT_NAME[v]}</a>
    {/each}
    <span class="np-strip__hint">{tf('map.node.variantUrl', { param: VARIANT_PARAM, v: variant })}</span>
  </div>
</div>

<style>
  .np-shell { display: flex; flex-direction: column; gap: var(--lux-space-1_5); }

  .np-strip {
    display: flex; align-items: center; gap: var(--lux-space-1_5);
    padding: var(--lux-space-1_5) var(--lux-space-2);
  }
  .np-strip__label { font-size: var(--lux-text-xs); color: var(--lux-text-faint); text-transform: uppercase; letter-spacing: 0.04em; }
  .np-strip__btn {
    display: inline-grid; place-items: center; min-width: 24px; height: 22px; padding: 0 var(--lux-space-1_5);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); font-weight: 700; text-decoration: none;
  }
  .np-strip__btn:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .np-strip__btn:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-strip__btn--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: var(--lux-on-accent); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); }
  .np-strip__hint { margin-left: auto; font-size: var(--lux-text-xs); color: var(--lux-text-faint); font-family: var(--lux-font-mono); }
</style>
