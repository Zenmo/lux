<script lang="ts">
  // VARIANT C — "Schema". The topological option: one hop of the grid, drawn instead of listed.
  //
  // A list flattens a tree. That is fine when the children are peers (addresses in a building) and it is a
  // lie when they are not: a netlus, a transformer and a house are three different KINDS of thing hanging off
  // the same node, and the thing a network engineer is actually looking at is the shape of that fan-out. This
  // variant draws it — a spine down from the clicked node, one branch per child, the netlussen on their own
  // rail — and lets the drawing carry the grouping that variants A and B carry with headings.
  //
  // It is also the most compact of the three for a wide fan-out: connections become chips in a wrapping grid
  // rather than full-width rows, so a transformer with 40 houses fits on screen without folding anything away.
  // The trade is per-row detail: a chip has room for an id and one mark, not for a load bar. Whether that
  // trade is right is exactly what running the three side by side is meant to settle.
  //
  // Everything is CSS boxes and borders, not an <svg>: the spine has to reflow with the text (long ids wrap)
  // and has to inherit the theme's own colours, which a hand-placed drawing would freeze.
  import { t, tf } from '../../../i18n/labels'
  import { nodeTypeName } from '../../../nodeTypes'
  import { fmt1 } from '../../../format.js'
  import type { Downstream, DownstreamNode } from './downstream'

  let { down, selectedId = null, onpick, onclose }: {
    down: Downstream
    selectedId?: string | null
    onpick?: (sel: { type: 'node' | 'gc'; id: string }) => void
    onclose?: () => void
  } = $props()

  /** How many connection chips to draw before the fan-out is folded behind "show all". */
  const CHIP_LIMIT = 18

  let allConns = $state(false)
  const conns = $derived(allConns ? down.conns : down.conns.slice(0, CHIP_LIMIT))
  const foldable = $derived(down.conns.length > CHIP_LIMIT)

  const pct = (r: number | null) => (r == null ? null : `${Math.round(r * 100)}%`)
  const band = (r: number | null) => (r == null ? 'none' : r >= 1 ? 'over' : r >= 0.8 ? 'high' : 'ok')

  function branchSub(n: DownstreamNode): string {
    const parts: string[] = []
    const p = pct(n.ratio)
    if (p) parts.push(tf('map.node.load', { pct: p }))
    if (n.capacity_kW != null) parts.push(tf('map.node.capacity', { kW: fmt1(n.capacity_kW) }))
    parts.push(n.childCount > 0 ? tf('map.node.childCount', { n: n.childCount }) : t('map.node.childCountNone'))
    return parts.join(' · ')
  }
</script>

<div class="lux-panel np-c" data-testid="node-picker" data-variant="c" data-nodeid={down.nodeId}
     role="dialog" aria-label={tf('map.node.title', { type: nodeTypeName(down.type), id: down.nodeId })}>
  <div class="np-c__head">
    <p class="np-c__hint">{t('map.node.hint')}</p>
    <button type="button" class="np-c__close" aria-label={t('map.building.close')} onclick={() => onclose?.()}>
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
    </button>
  </div>

  {#if down.parentId}
    <!-- One step UP is part of the drawing here: the spine has to come from somewhere, and a schematic that
         only ever descends turns navigation into close-and-click-again. -->
    <button type="button" class="np-c__up" data-testid="node-picker-up"
            onclick={() => onpick?.({ type: 'node', id: down.parentId ?? '' })}>
      <svg viewBox="0 0 24 24" width="11" height="11" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 19V5M5 12l7-7 7 7"/></svg>
      {t('map.node.up')} · {down.parentId}
    </button>
  {/if}

  <!-- The clicked node: the head of the spine, and its own results row. -->
  <button type="button" class="np-c__root" class:np-c__root--on={selectedId === down.nodeId}
          data-testid="node-picker-self" onclick={() => onpick?.({ type: 'node', id: down.nodeId })}>
    <span class="np-c__roottype">{nodeTypeName(down.type)}</span>
    <span class="np-c__rootid">{down.nodeId}</span>
    <span class="np-c__rootsub">{t('map.node.self')}</span>
  </button>

  {#if down.total === 0}
    <p class="np-c__empty" data-testid="node-picker-empty">{t('map.node.empty')}</p>
  {:else}
    <div class="np-c__spine">
      {#if down.loops.length}
        <!-- The netlus rail: its own inset track with its own left border, so the ring branches read as a
             different KIND of branch and not as three more transformers. -->
        <section class="np-c__rail" data-testid="node-picker-loops">
          <p class="np-c__railtitle">{t('map.node.loops')} <span class="np-c__count">{down.loops.length}</span></p>
          {#each down.loops as n (n.id)}
            <button type="button" class="np-branch np-branch--loop" class:np-branch--on={selectedId === n.id} disabled={!n.known}
                    data-testid="node-picker-loop" data-nodeid={n.id}
                    onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
              <span class="np-branch__id">{n.id}</span>
              <span class="np-branch__sub">{n.known ? branchSub(n) : t('map.node.notInEngine')}</span>
            </button>
          {/each}
          <p class="np-c__note">{t('map.node.loopsNote')}</p>
        </section>
      {/if}

      {#if down.nodes.length}
        <section class="np-c__limb">
          <p class="np-c__limbtitle">{t('map.node.nodes')} <span class="np-c__count">{down.nodes.length}</span></p>
          {#each down.nodes as n (n.id)}
            <button type="button" class="np-branch" class:np-branch--on={selectedId === n.id} disabled={!n.known}
                    data-testid="node-picker-node" data-nodeid={n.id}
                    onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
              <span class="np-branch__id">{n.id}<span class="np-branch__type"> · {nodeTypeName(n.type)}</span></span>
              <span class="np-branch__sub">
                {n.known ? branchSub(n) : t('map.node.notInEngine')}
                {#if n.ratio != null}<span class="np-branch__dot" data-band={band(n.ratio)} aria-hidden="true"></span>{/if}
              </span>
            </button>
          {/each}
        </section>
      {/if}

      {#if down.conns.length}
        <section class="np-c__limb">
          <p class="np-c__limbtitle">{t('map.node.conns')} <span class="np-c__count">{down.conns.length}</span></p>
          <!-- Connections are leaves: they never branch further, so they get the smallest mark that can still
               be hit and read — a chip in a wrapping grid instead of a full-width row. -->
          <div class="np-c__chips">
            {#each conns as c (c.id)}
              <button type="button" class="np-chip" class:np-chip--on={selectedId === c.id}
                      class:np-chip--off={c.active === false} disabled={!c.known}
                      title={[c.id, c.type, c.active === false ? t('map.node.inactive') : ''].filter(Boolean).join(' · ')}
                      data-testid="node-picker-conn" data-gcid={c.id}
                      onclick={() => c.known && onpick?.({ type: 'gc', id: c.id })}>{c.id}</button>
            {/each}
          </div>
          {#if foldable}
            <button type="button" class="np-c__more" onclick={() => (allConns = !allConns)}>
              {allConns ? t('map.node.less') : tf('map.node.more', { n: down.conns.length })}
            </button>
          {/if}
        </section>
      {/if}
    </div>
  {/if}
</div>

<style>
  .np-c { display: flex; flex-direction: column; gap: var(--lux-space-2); padding: var(--lux-space-3); }
  .np-c__head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--lux-space-2); }
  .np-c__hint { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-c__close {
    flex: none; display: grid; place-items: center; width: 24px; height: 24px;
    border-radius: var(--lux-radius-sm); color: var(--lux-text-faint); background: transparent; border: 0; cursor: pointer;
  }
  .np-c__close:hover { color: var(--lux-text); background: var(--lux-surface-2); }
  .np-c__close:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .np-c__up {
    align-self: flex-start; display: inline-flex; align-items: center; gap: var(--lux-space-1);
    padding: var(--lux-space-1) var(--lux-space-1_5); border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm); background: transparent; color: var(--lux-text-faint);
    font-size: var(--lux-text-xs); cursor: pointer; overflow-wrap: anywhere;
  }
  .np-c__up:hover { border-style: solid; border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .np-c__up:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .np-c__root {
    display: flex; flex-direction: column; gap: var(--lux-space-1); width: 100%;
    padding: var(--lux-space-2); border: 2px solid var(--lux-border-strong); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); text-align: left; cursor: pointer;
  }
  .np-c__root:hover { border-color: var(--lux-accent-border); }
  .np-c__root:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-c__root--on { border-color: var(--lux-accent-fill); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); }
  .np-c__roottype { font-size: var(--lux-text-xs); color: var(--lux-text-faint); text-transform: uppercase; letter-spacing: 0.04em; }
  .np-c__rootid { font-family: var(--lux-font-heading); font-size: var(--lux-text-base); font-weight: 700; color: var(--lux-text); overflow-wrap: anywhere; }
  .np-c__rootsub { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  /* THE SPINE. One left border down the whole fan-out; each section pulls a horizontal stub off it with a
     ::before, so the branches are visibly attached to the node above instead of merely below it. */
  .np-c__spine {
    display: flex; flex-direction: column; gap: var(--lux-space-3);
    margin-left: var(--lux-space-3); padding-left: var(--lux-space-3);
    border-left: 2px solid var(--lux-border-strong);
  }
  .np-c__rail, .np-c__limb { position: relative; display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .np-c__rail::before, .np-c__limb::before {
    content: ''; position: absolute; left: calc(-1 * var(--lux-space-3)); top: 9px; width: var(--lux-space-3);
    border-top: 2px solid var(--lux-border-strong);
  }
  /* The netlus rail is the one branch that is tinted and boxed: the ring is a different kind of child, and on
     a substation it is the ONLY kind, so it must not read as a heading over an empty section. */
  .np-c__rail {
    padding: var(--lux-space-2); border: 1px solid var(--lux-accent-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-accent-subtle);
  }
  .np-c__rail::before { top: 16px; left: calc(-1 * var(--lux-space-3) - var(--lux-space-2)); width: calc(var(--lux-space-3) + var(--lux-space-2)); border-top-color: var(--lux-accent-border); }
  .np-c__railtitle { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent-strong); text-transform: uppercase; letter-spacing: 0.04em; }
  .np-c__limbtitle { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text-muted); text-transform: uppercase; letter-spacing: 0.04em; }
  .np-c__count { font-weight: 700; color: var(--lux-text-faint); letter-spacing: 0; }
  .np-c__note { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-c__empty { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  .np-branch {
    display: flex; flex-direction: column; width: 100%; padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted); text-align: left; cursor: pointer;
  }
  .np-branch:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .np-branch:disabled { border-style: dashed; border-color: var(--lux-border-strong); color: var(--lux-text-faint); cursor: not-allowed; }
  .np-branch:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-branch--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: var(--lux-on-accent); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); font-weight: 700; }
  .np-branch--loop { background: var(--lux-surface); }
  .np-branch__id { font-size: var(--lux-text-xs); color: var(--lux-text); overflow-wrap: anywhere; }
  .np-branch--on .np-branch__id { color: var(--lux-on-accent); }
  .np-branch__type { color: var(--lux-text-faint); }
  .np-branch--on .np-branch__type { color: var(--lux-on-accent); }
  .np-branch__sub { display: flex; align-items: center; gap: var(--lux-space-1); font-size: var(--lux-text-xs); opacity: 0.8; overflow-wrap: anywhere; }
  /* The load dot is decoration on top of the percentage that is already spelled out in the sub-line — never
     the only carrier of the band (DESIGN.md 0.3). "over" gets a ring as well as a colour. */
  .np-branch__dot { flex: none; width: 7px; height: 7px; border-radius: var(--lux-radius-full); background: var(--lux-accent-fill); }
  .np-branch__dot[data-band='high'] { background: var(--lux-warning-fg); }
  .np-branch__dot[data-band='over'] { background: var(--lux-danger-fg); box-shadow: 0 0 0 2px var(--lux-danger-bg); }

  .np-c__chips { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); max-height: 200px; overflow-y: auto; }
  .np-chip {
    padding: var(--lux-space-1) var(--lux-space-1_5); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted); font-size: var(--lux-text-xs); cursor: pointer;
    max-width: 100%; overflow-wrap: anywhere;
  }
  .np-chip:hover:not(:disabled) { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .np-chip:disabled { border-style: dashed; color: var(--lux-text-faint); cursor: not-allowed; }
  .np-chip:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-chip--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: var(--lux-on-accent); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); font-weight: 700; }
  /* An inactive connection is struck through as well as faded: shape before colour. */
  .np-chip--off { text-decoration: line-through; color: var(--lux-text-faint); }

  .np-c__more {
    align-self: flex-start; padding: var(--lux-space-1) var(--lux-space-1_5); border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm); background: transparent; color: var(--lux-text-muted);
    font-size: var(--lux-text-xs); cursor: pointer;
  }
  .np-c__more:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .np-c__more:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
</style>
