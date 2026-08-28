<script lang="ts">
  // VARIANT B — "Belastingkaarten". The data-dense option: every child is a card with its load bar.
  //
  // The premise this variant tests is that the reason to open a transformer is almost never "which children
  // does it have" but "which of its children is the one in trouble". A bare list of ids answers the first
  // question and makes you click the second one out, node by node; a load bar on every row answers both at a
  // glance, and it uses numbers the bulk payload already carries (`results.gridNodes`, 11 scalars per node),
  // so it costs no extra call.
  //
  // Two more things follow from the density: the groups are COLLAPSIBLE (a substation with 60 connections
  // must not push its three netlussen off the screen) and a SEARCH box appears once a group is long enough to
  // be worth filtering. Both are the sort of thing that is right at 60 rows and fussy at 4, which is exactly
  // what the comparison is for.
  //
  // The netlussen are not one more collapsible group here: they sit in a pinned, accent-tinted block ABOVE
  // the collapsibles and cannot be folded away, since they are the children the map itself does not draw.
  import { t, tf } from '../../../i18n/labels'
  import { nodeTypeName } from '../../../nodeTypes'
  import { fmt1 } from '../../../format.js'
  import type { Downstream, DownstreamNode, DownstreamConn } from './downstream'

  let { down, selectedId = null, onpick, onclose }: {
    down: Downstream
    selectedId?: string | null
    onpick?: (sel: { type: 'node' | 'gc'; id: string }) => void
    onclose?: () => void
  } = $props()

  /** The search box earns its place from here up; below it, it is one more thing to look past. */
  const SEARCH_FROM = 12

  let q = $state('')
  // Both groups open on arrival: folding is an escape from a long list, not the state you want to land in.
  let openNodes = $state(true)
  let openConns = $state(true)

  const needle = $derived(q.trim().toLowerCase())
  const match = (s: string) => !needle || s.toLowerCase().includes(needle)

  const loops = $derived(down.loops.filter((n) => match(n.id)))
  const nodes = $derived(down.nodes.filter((n) => match(n.id) || match(n.type ?? '')))
  const conns = $derived(down.conns.filter((c) => match(c.id) || match(c.type ?? '')))
  const shown = $derived(loops.length + nodes.length + conns.length)
  const searchable = $derived(down.total >= SEARCH_FROM)

  const pct = (r: number | null) => (r == null ? null : `${Math.round(r * 100)}%`)
  /** Bar width in %, clamped: a node over its capacity still has to fit in its own row. */
  const barWidth = (r: number | null) => `${Math.min(Math.max((r ?? 0) * 100, 0), 100)}%`
  /** Three load bands — the same thresholds the congestion map layer paints, so the two never disagree. */
  const band = (r: number | null) => (r == null ? 'none' : r >= 1 ? 'over' : r >= 0.8 ? 'high' : 'ok')

  function nodeMeta(n: DownstreamNode): string {
    const parts: string[] = []
    if (n.capacity_kW != null) parts.push(tf('map.node.capacity', { kW: fmt1(n.capacity_kW) }))
    parts.push(n.childCount > 0 ? tf('map.node.childCount', { n: n.childCount }) : t('map.node.childCountNone'))
    return parts.join(' · ')
  }
  function connMeta(c: DownstreamConn): string {
    const parts: string[] = []
    if (c.type) parts.push(c.type)
    if (c.peakDelivery_kW != null) parts.push(tf('map.node.capacity', { kW: fmt1(c.peakDelivery_kW) }))
    if (c.active === false) parts.push(t('map.node.inactive'))
    if (!c.known) parts.push(t('map.node.notInEngine'))
    return parts.join(' · ')
  }
</script>

<div class="lux-panel np-b" data-testid="node-picker" data-variant="b" data-nodeid={down.nodeId}
     role="dialog" aria-label={tf('map.node.title', { type: nodeTypeName(down.type), id: down.nodeId })}>
  <div class="np-b__head">
    <div class="min-w-0">
      <p class="np-b__kicker">{nodeTypeName(down.type)}</p>
      <p class="np-b__title" data-testid="node-picker-title">{down.nodeId}</p>
    </div>
    <button type="button" class="np-b__close" aria-label={t('map.building.close')} onclick={() => onclose?.()}>
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
    </button>
  </div>

  <!-- The node's own results, as a full-width bar rather than a list row: it is the thing you already have
       open, so it reads as the header of the list instead of as its first entry. -->
  <button type="button" class="np-b__self" class:np-b__self--on={selectedId === down.nodeId}
          data-testid="node-picker-self" onclick={() => onpick?.({ type: 'node', id: down.nodeId })}>
    <span>{t('map.node.self')}</span>
    <span class="np-b__selfsub">{tf('map.node.selfSub', { id: down.nodeId })}</span>
  </button>

  {#if searchable}
    <label class="np-b__search">
      <span class="sr-only">{t('map.node.search')}</span>
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/></svg>
      <input type="search" bind:value={q} placeholder={t('map.node.search')} data-testid="node-picker-search" />
    </label>
  {/if}

  {#if down.total === 0}
    <p class="np-b__empty" data-testid="node-picker-empty">{t('map.node.empty')}</p>
  {:else if shown === 0}
    <p class="np-b__empty">{tf('map.node.noMatch', { q: q.trim() })}</p>
  {/if}

  {#if loops.length}
    <!-- Pinned, never collapsible: these are the children the map does not draw. -->
    <section class="np-b__pin" data-testid="node-picker-loops">
      <p class="np-b__pintitle">{t('map.node.loops')} <span class="np-b__count">{loops.length}</span></p>
      <p class="np-b__note">{t('map.node.loopsNote')}</p>
      {#each loops as n (n.id)}
        <button type="button" class="np-card np-card--loop" class:np-card--on={selectedId === n.id} disabled={!n.known}
                data-testid="node-picker-loop" data-nodeid={n.id}
                onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
          <span class="np-card__top">
            <span class="np-card__id">{n.id}</span>
            <span class="np-card__pct" data-band={band(n.ratio)}>{pct(n.ratio) ?? '—'}</span>
          </span>
          <span class="np-card__bar" aria-hidden="true"><span class="np-card__fill" data-band={band(n.ratio)} style:width={barWidth(n.ratio)}></span></span>
          <span class="np-card__meta">{n.known ? nodeMeta(n) : t('map.node.notInEngine')}</span>
        </button>
      {/each}
    </section>
  {/if}

  {#if nodes.length}
    <section class="np-b__group">
      <button type="button" class="np-b__grouphead" aria-expanded={openNodes} onclick={() => (openNodes = !openNodes)}>
        <svg class="np-b__chev" class:np-b__chev--open={openNodes} viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 6l6 6-6 6"/></svg>
        {t('map.node.nodes')} <span class="np-b__count">{nodes.length}</span>
      </button>
      {#if openNodes}
        <div class="np-b__cards">
          {#each nodes as n (n.id)}
            <button type="button" class="np-card" class:np-card--on={selectedId === n.id} disabled={!n.known}
                    data-testid="node-picker-node" data-nodeid={n.id}
                    onclick={() => n.known && onpick?.({ type: 'node', id: n.id })}>
              <span class="np-card__top">
                <span class="np-card__id">{n.id}</span>
                <span class="np-card__pct" data-band={band(n.ratio)}>{pct(n.ratio) ?? '—'}</span>
              </span>
              <span class="np-card__bar" aria-hidden="true"><span class="np-card__fill" data-band={band(n.ratio)} style:width={barWidth(n.ratio)}></span></span>
              <span class="np-card__meta">{n.known ? `${nodeTypeName(n.type)} · ${nodeMeta(n)}` : t('map.node.notInEngine')}</span>
            </button>
          {/each}
        </div>
      {/if}
    </section>
  {/if}

  {#if conns.length}
    <section class="np-b__group">
      <button type="button" class="np-b__grouphead" aria-expanded={openConns} onclick={() => (openConns = !openConns)}>
        <svg class="np-b__chev" class:np-b__chev--open={openConns} viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 6l6 6-6 6"/></svg>
        {t('map.node.conns')} <span class="np-b__count">{conns.length}</span>
      </button>
      {#if openConns}
        <div class="np-b__cards">
          {#each conns as c (c.id)}
            <button type="button" class="np-card np-card--conn" class:np-card--on={selectedId === c.id} disabled={!c.known}
                    data-testid="node-picker-conn" data-gcid={c.id}
                    onclick={() => c.known && onpick?.({ type: 'gc', id: c.id })}>
              <span class="np-card__top"><span class="np-card__id">{c.id}</span></span>
              <span class="np-card__meta">{connMeta(c)}</span>
            </button>
          {/each}
        </div>
      {/if}
    </section>
  {/if}
</div>

<style>
  .np-b { display: flex; flex-direction: column; gap: var(--lux-space-2); padding: var(--lux-space-3); }
  .np-b__head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--lux-space-2); }
  .np-b__kicker { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-b__title { font-family: var(--lux-font-heading); font-size: var(--lux-text-base); font-weight: 700; color: var(--lux-text); overflow-wrap: anywhere; }
  .np-b__close {
    flex: none; display: grid; place-items: center; width: 24px; height: 24px;
    border-radius: var(--lux-radius-sm); color: var(--lux-text-faint); background: transparent; border: 0; cursor: pointer;
  }
  .np-b__close:hover { color: var(--lux-text); background: var(--lux-surface-2); }
  .np-b__close:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }

  .np-b__self {
    display: flex; align-items: baseline; justify-content: space-between; gap: var(--lux-space-2); width: 100%;
    padding: var(--lux-space-1_5) var(--lux-space-2); border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-sm); background: var(--lux-surface-2); color: var(--lux-text);
    font-size: var(--lux-text-xs); text-align: left; cursor: pointer;
  }
  .np-b__self:hover { border-color: var(--lux-accent-border); }
  .np-b__self:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-b__self--on { border-color: var(--lux-accent-fill); background: var(--lux-accent-fill); color: var(--lux-on-accent); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); font-weight: 700; }
  .np-b__selfsub { color: var(--lux-text-faint); overflow-wrap: anywhere; }
  .np-b__self--on .np-b__selfsub { color: var(--lux-on-accent); }

  .np-b__search {
    display: flex; align-items: center; gap: var(--lux-space-1_5); padding: 0 var(--lux-space-2);
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm); background: var(--lux-surface-2); color: var(--lux-text-faint);
  }
  .np-b__search:focus-within { border-color: var(--lux-accent-border); outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-b__search input {
    flex: 1 1 auto; min-width: 0; padding: var(--lux-space-1_5) 0; border: 0; background: transparent;
    color: var(--lux-text); font-size: var(--lux-text-xs);
  }
  .np-b__search input:focus { outline: none; }
  /* The label text is for screen readers only — the magnifier plus the placeholder carry it on screen. */
  .sr-only { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }

  .np-b__empty { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .np-b__note { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  /* The netlussen block: tinted, bordered, pinned — a container, not a heading, so it cannot be folded away. */
  .np-b__pin {
    display: flex; flex-direction: column; gap: var(--lux-space-1);
    padding: var(--lux-space-2); border: 1px solid var(--lux-accent-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-accent-subtle);
  }
  .np-b__pintitle { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent-strong); text-transform: uppercase; letter-spacing: 0.04em; }

  .np-b__group { display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .np-b__grouphead {
    display: flex; align-items: center; gap: var(--lux-space-1_5); width: 100%; padding: var(--lux-space-1) 0;
    border: 0; background: transparent; color: var(--lux-text-muted); cursor: pointer;
    font-size: var(--lux-text-xs); font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; text-align: left;
  }
  .np-b__grouphead:hover { color: var(--lux-text); }
  .np-b__grouphead:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-b__chev { flex: none; transition: transform var(--lux-transition); }
  .np-b__chev--open { transform: rotate(90deg); }
  .np-b__count { font-weight: 700; color: var(--lux-text-faint); letter-spacing: 0; }
  .np-b__cards { display: flex; flex-direction: column; gap: var(--lux-space-1); max-height: 260px; overflow-y: auto; }

  .np-card {
    display: flex; flex-direction: column; gap: var(--lux-space-1); width: 100%;
    padding: var(--lux-space-2); border: 1px solid var(--lux-border); border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2); color: var(--lux-text-muted); text-align: left; cursor: pointer;
  }
  .np-card:hover:not(:disabled) { border-color: var(--lux-accent-border); }
  .np-card:disabled { border-style: dashed; border-color: var(--lux-border-strong); color: var(--lux-text-faint); cursor: not-allowed; }
  .np-card:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .np-card--on { border-color: var(--lux-accent-fill); box-shadow: inset 0 0 0 2px var(--lux-accent-fill); font-weight: 700; }
  .np-card--loop { background: var(--lux-surface); }
  .np-card--conn { gap: 0; }
  .np-card__top { display: flex; align-items: baseline; justify-content: space-between; gap: var(--lux-space-2); }
  .np-card__id { font-size: var(--lux-text-xs); color: var(--lux-text); overflow-wrap: anywhere; }
  .np-card__meta { font-size: var(--lux-text-xs); color: var(--lux-text-faint); overflow-wrap: anywhere; }

  /* The bar is a SECOND channel for the number that is already printed next to it, never the only one —
     the percentage is always spelled out, so the three bands never have to be told apart by colour alone
     (DESIGN.md 0.3, the lead developer is colourblind). The bands additionally differ in FILL PATTERN. */
  .np-card__bar { display: block; height: 6px; border-radius: var(--lux-radius-full); background: var(--lux-surface); overflow: hidden; }
  .np-card__fill { display: block; height: 100%; border-radius: var(--lux-radius-full); background: var(--lux-accent-fill); }
  .np-card__fill[data-band='high'] { background: var(--lux-warning-fg); }
  .np-card__fill[data-band='over'] {
    background: repeating-linear-gradient(135deg, var(--lux-danger-fg) 0 4px, var(--lux-surface) 4px 7px);
  }
  .np-card__fill[data-band='none'] { background: var(--lux-border-strong); }
  .np-card__pct { font-size: var(--lux-text-xs); font-weight: 700; font-variant-numeric: tabular-nums; color: var(--lux-text); }
  .np-card__pct[data-band='high'] { color: var(--lux-warning-fg); }
  .np-card__pct[data-band='over'] { color: var(--lux-danger-fg); }
  .np-card__pct[data-band='none'] { color: var(--lux-text-faint); font-weight: 400; }
</style>
