<script lang="ts">
  // VARIANT A — "Lijst". The conservative option: the building picker's own shape, applied to a grid node.
  //
  // Issue #151 asks for "a small pop-up window, LIKE the list of GridConnections when I click on a building".
  // This variant takes that literally: same width, same place on screen, same row geometry, same close button
  // as GcPicker.svelte, so a user who already knows the address picker knows this one on sight and the two
  // pop-ups never look like two different products. Everything new is in the GROUPING, which is the one thing
  // the building picker has no equivalent for — a building has addresses, a node has three kinds of child.
  //
  // The netlussen sit in the FIRST group, under their own heading and above a rule. They are first rather than
  // last because on the demo business park they are the only children the substation T0 has: put them at the
  // bottom and the most important row of that click is the last one you reach.
  import { t, tf } from '../../../i18n/labels'
  import { nodeTypeName } from '../../../nodeTypes'
  import { fmt1 } from '../../../format.js'
  import type { Downstream, DownstreamNode, DownstreamConn } from './downstream'

  let { down, selectedId = null, onpick, onclose }: {
    down: Downstream
    /** Which row is currently the results scope, so the list can show where you are. */
    selectedId?: string | null
    onpick?: (sel: { type: 'node' | 'gc'; id: string }) => void
    onclose?: () => void
  } = $props()

  const pct = (r: number | null) => (r == null ? null : `${Math.round(r * 100)}%`)

  /** The sub-line of a child node: its load, its capacity, and how far the chain goes on. */
  function nodeSub(n: DownstreamNode): string {
    const parts: string[] = []
    const p = pct(n.ratio)
    parts.push(p ? tf('map.node.load', { pct: p }) : t('map.node.loadUnknown'))
    if (n.capacity_kW != null) parts.push(tf('map.node.capacity', { kW: fmt1(n.capacity_kW) }))
    parts.push(n.childCount > 0 ? tf('map.node.childCount', { n: n.childCount }) : t('map.node.childCountNone'))
    return parts.join(' · ')
  }

  /** The sub-line of a connection: its class and its offtake peak — nothing the row cannot answer. */
  function connSub(c: DownstreamConn): string {
    const parts: string[] = []
    if (c.type) parts.push(c.type)
    if (c.peakDelivery_kW != null) parts.push(tf('map.node.capacity', { kW: fmt1(c.peakDelivery_kW) }))
    if (c.active === false) parts.push(t('map.node.inactive'))
    if (!c.known) parts.push(t('map.node.notInEngine'))
    return parts.join(' · ')
  }
</script>

<div class="lux-panel np-a" data-testid="node-picker" data-variant="a" data-nodeid={down.nodeId}
     role="dialog" aria-label={tf('map.node.title', { type: nodeTypeName(down.type), id: down.nodeId })}>
  <div class="np-a__head">
    <div class="min-w-0">
      <p class="np-a__kicker">{nodeTypeName(down.type)}</p>
      <p class="np-a__title" data-testid="node-picker-title">{down.nodeId}</p>
    </div>
    <button type="button" class="np-a__close" aria-label={t('map.building.close')} onclick={() => onclose?.()}>
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
    </button>
  </div>

  <p class="np-a__hint">{t('map.node.hint')}</p>

  <div class="np-a__list" data-testid="node-picker-list">
    <!-- The node itself, always row one: clicking a trafo already opened its results, and this row is where
         you come back to them after wandering into a child. Same role as index 0 in the building picker. -->
    <button type="button" class="np-row np-row--self" class:np-row--on={selectedId === down.nodeId}
            data-testid="node-picker-self" onclick={() => onpick?.({ type: 'node', id: down.nodeId })}>
      <span class="np-row__mark" aria-hidden="true">◎</span>
      <span class="np-row__text">
        <span class="np-row__label">{t('map.node.self')}</span>
        <span class="np-row__sub">{tf('map.node.selfSub', { id: down.nodeId })}</span>
      </span>
    </button>

    {#if down.total === 0}
      <p class="np-a__empty" data-testid="node-picker-empty">{t('map.node.empty')}</p>
    {/if}

    {#if down.loops.length}
      <p class="np-a__group">{t('map.node.loops')} <span class="np-a__count">{down.loops.length}</span></p>
      <p class="np-a__note">{t('map.node.loopsNote')}</p>
      {#each down.loops as n (n.id)}
        <button type="button" class="np-row np-row--loop" class:np-row--on={selectedId === n.id} disabled={!n.known}
                data-testid="node-picker-loop" data-nodeid={n.id}
                onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
          <span class="np-row__mark" aria-hidden="true">◍</span>
          <span class="np-row__text">
            <span class="np-row__label">{n.id}</span>
            <span class="np-row__sub">{n.known ? nodeSub(n) : t('map.node.notInEngine')}</span>
          </span>
        </button>
      {/each}
    {/if}

    {#if down.nodes.length}
      <p class="np-a__group">{t('map.node.nodes')} <span class="np-a__count">{down.nodes.length}</span></p>
      {#each down.nodes as n (n.id)}
        <button type="button" class="np-row" class:np-row--on={selectedId === n.id} disabled={!n.known}
                data-testid="node-picker-node" data-nodeid={n.id}
                onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
          <span class="np-row__mark" aria-hidden="true">▣</span>
          <span class="np-row__text">
            <span class="np-row__label">{n.id}<span class="np-row__type"> · {nodeTypeName(n.type)}</span></span>
            <span class="np-row__sub">{n.known ? nodeSub(n) : t('map.node.notInEngine')}</span>
          </span>
        </button>
      {/each}
    {/if}

    {#if down.conns.length}
      <p class="np-a__group">{t('map.node.conns')} <span class="np-a__count">{down.conns.length}</span></p>
      {#each down.conns as c (c.id)}
        <button type="button" class="np-row" class:np-row--on={selectedId === c.id} disabled={!c.known}
                data-testid="node-picker-conn" data-gcid={c.id}
                onclick={() => c.known && onpick?.({ type: 'gc', id: c.id })}>
          <span class="np-row__mark" aria-hidden="true">●</span>
          <span class="np-row__text">
            <span class="np-row__label">{c.id}</span>
            <span class="np-row__sub">{connSub(c)}</span>
          </span>
        </button>
      {/each}
    {/if}
  </div>
</div>

<style>
  /* Type, spacing and colour all come from the token file — the same floors GcPicker keeps: nothing under
     --lux-text-xs, nothing off the 4 px scale (--lux-space-1_5 is the one legal half step), no literal
     colours. Every border-radius is a WHOLE token value: the house shape is a 4-value shorthand and nesting
     it inside another shorthand silently drops the declaration (tools/corner-audit.mjs). */
  .np-a { display: flex; flex-direction: column; gap: var(--lux-space-2); padding: var(--lux-space-3); }
  .np-a__head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--lux-space-2); }
  .np-a__kicker { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-a__title { font-family: var(--lux-font-heading); font-size: var(--lux-text-sm); font-weight: 700; color: var(--lux-text); overflow-wrap: anywhere; }
  .np-a__hint { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-a__close {
    flex: none; display: grid; place-items: center; width: 24px; height: 24px;
    border-radius: var(--lux-radius-sm); color: var(--lux-text-faint); background: transparent; border: 0; cursor: pointer;
  }
  .np-a__close:hover { color: var(--lux-text); background: var(--lux-surface-2); }
  .np-a__close:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .np-a__list { display: flex; flex-direction: column; gap: var(--lux-space-1); max-height: 320px; overflow-y: auto; }
  /* The group heading IS the separation the issue asks for: a rule, a word and a count, so a netlus is never
     one more row in a run of transformers. */
  .np-a__group {
    display: flex; align-items: baseline; justify-content: space-between; gap: var(--lux-space-2);
    margin-top: var(--lux-space-2); padding-top: var(--lux-space-1_5); border-top: 1px solid var(--lux-border);
    font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text-muted); text-transform: uppercase; letter-spacing: 0.04em;
  }
  .np-a__count { font-weight: 700; color: var(--lux-text-faint); letter-spacing: 0; }
  .np-a__note { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-a__empty { font-size: var(--lux-text-xs); color: var(--lux-text-faint); padding: var(--lux-space-2) 0; }

  .np-row {
    display: flex; align-items: center; gap: var(--lux-space-2); width: 100%; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted); text-align: left; cursor: pointer;
  }
  .np-row:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  /* Not in the engine: dashed border + faint text rather than a blanket fade, so the row stays readable and
     its own sub-line says why it cannot be opened. Same treatment as GcPicker's unknown addresses. */
  .np-row:disabled { border-style: dashed; border-color: var(--lux-border-strong); color: var(--lux-text-faint); cursor: not-allowed; }
  .np-row:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  /* Selected: accent fill PLUS a heavier ring and bold type — never colour alone (DESIGN.md 0.3). */
  .np-row--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: var(--lux-on-accent); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); font-weight: 700; }
  .np-row--self { border-style: solid; border-color: var(--lux-border-strong); }
  /* The netlus rows carry a second, non-colour cue on top of their own group: a left rail. */
  .np-row--loop { border-left: 3px solid var(--lux-accent-border); }

  .np-row__mark {
    flex: none; display: inline-grid; place-items: center; width: 18px; height: 18px;
    border-radius: var(--lux-radius-sm); background: var(--lux-surface); color: var(--lux-text); font-size: var(--lux-text-xs);
  }
  .np-row__text { display: flex; min-width: 0; flex-direction: column; }
  .np-row__label { font-size: var(--lux-text-xs); overflow-wrap: anywhere; }
  .np-row__type { color: var(--lux-text-faint); }
  .np-row--on .np-row__type { color: var(--lux-on-accent); }
  .np-row__sub { font-size: var(--lux-text-xs); opacity: 0.8; overflow-wrap: anywhere; }
</style>
