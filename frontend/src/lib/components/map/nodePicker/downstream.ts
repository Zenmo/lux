// The data behind the GridNode pop-up (issue #151): what hangs DIRECTLY under one grid node.
//
// One derivation, three designs. Every NodePicker variant renders this same object, so comparing the
// variants compares LAYOUT ONLY — never two different readings of the topology. When a variant is picked
// and lifted into its own branch (tools/pick-node-picker-variant.mjs) this file travels with it unchanged.
//
// WHERE THE TOPOLOGY COMES FROM. `GET /geo` already carries the whole parent chain: every `gridNodes[i]`
// and every `connections[i]` names its `parentId`. "Directly connected downstream" is therefore exactly
// `parentId === nodeId`, one hop, no walking. The engine serves the same two lists on
// `GET /scope?type=node` (`childNodeIds` / `gridConnectionIds`, RapidRunSerializer.nodeDetailMap r.465-470)
// but that is a per-click round trip and it does not exist in the static snapshot; `/geo` is loaded once and
// is there in both modes, so the pop-up opens WITH the click instead of after it.
//
// THE NETLUSSEN. A node of type SUBMV is an MS-ring ("netlus"): on the business park T0.1/T0.2/T0.3, the
// substation fields behind the HV/MV transformer T0. They sit at their parent's own coordinates and are
// deliberately NOT drawn on the map (MapView.svelte `nodeFC`, Auke) — which is precisely why they have to be
// visible HERE: without them a click on T0 would show an empty list while three quarters of the network
// hangs underneath. They are kept in their own group so a ring is never mixed in with a transformer.

/** The two `/geo` rows this module reads. Structural only — no results numbers live in `/geo`. */
export interface GeoNodeRow { readonly id?: string | null; readonly type?: string | null; readonly parentId?: string | null }
export interface GeoConnRow { readonly id?: string | null; readonly parentId?: string | null; readonly gisType?: string | null; readonly active?: boolean | null }
export interface GeoLike { readonly gridNodes?: readonly GeoNodeRow[]; readonly connections?: readonly GeoConnRow[] }

/** The per-node results scalars of the bulk payload (`results.gridNodes`, 11 per node). */
export interface ResultNodeRow {
  readonly id?: string | null
  readonly type?: string | null
  readonly capacity_kW?: number | null
  readonly peakLoad_kW?: number | null
  readonly peakFeedin_kW?: number | null
}
/** The per-connection results scalars of the bulk payload (`results.gridConnections`). */
export interface ResultConnRow {
  readonly id?: string | null
  readonly type?: string | null
  readonly active?: boolean | null
  readonly peakDelivery_kW?: number | null
  readonly peakFeedin_kW?: number | null
}
export interface ResultsLike { readonly gridNodes?: readonly ResultNodeRow[]; readonly gridConnections?: readonly ResultConnRow[] }

/** SUBMV — the one node type that is a netlus (MS-ring) rather than a transformer/station. */
export const LOOP_NODE_TYPE = 'SUBMV'

export interface DownstreamNode {
  readonly id: string
  /** OL_GridNodeType code (LVLV/MVLV/MVMV/HVMV/HVHV/HT/SUBMV), null when `/geo` has none. */
  readonly type: string | null
  /** `type === 'SUBMV'` — a netlus, kept apart from the transformers in every variant. */
  readonly isLoop: boolean
  /** How many things hang under this child in turn (nodes + connections). 0 = end of the chain. */
  readonly childCount: number
  readonly capacity_kW: number | null
  readonly peakLoad_kW: number | null
  /**
   * Belastingsgraad 0..1 (largest peak / capacity). null when the results payload has no row for this node,
   * no capacity for it, or no year run yet — all three read the same on screen, "geen belastingsgraad".
   *
   * NOTE the missing counterpart to the connections' `known` below: a child NODE is never un-pickable. The
   * list is `/geo`-driven and so is the hop into it, and the static snapshot (`public/data/<set>.json`)
   * ships NO `gridNodes` at all — 0 rows against `/geo`'s 38 on the business park. Gating a node row on the
   * results payload would grey out every transformer the moment the engine is not running, which is exactly
   * when the map is all the user has.
   */
  readonly ratio: number | null
}

export interface DownstreamConn {
  readonly id: string
  /** GridConnection subclass (GCHouse/GCUtility/…), from the results row; null in static mode. */
  readonly type: string | null
  readonly active: boolean | null
  readonly peakDelivery_kW: number | null
  readonly peakFeedin_kW: number | null
  /**
   * Can picking this row actually open something? A connection the results payload does not carry sets no
   * scope, so the row is shown but not offered — the same treatment GcPicker gives an address the engine
   * does not have. Unlike the nodes above, this one IS a real gate: both the live payload and the static
   * snapshot list every connection, so a miss here means a genuine miss.
   */
  readonly known: boolean
}

export interface Downstream {
  readonly nodeId: string
  /** The clicked node's own type code, for the pop-up heading. */
  readonly type: string | null
  /** Its parent, so a variant can offer "one step up" without re-deriving the chain. */
  readonly parentId: string | null
  /** SUBMV children — the netlussen, always their own group. */
  readonly loops: readonly DownstreamNode[]
  /** Every other child node: transformers and distribution stations. */
  readonly nodes: readonly DownstreamNode[]
  readonly conns: readonly DownstreamConn[]
  /** loops + nodes + conns. 0 ⇒ nothing to show, so the pop-up stays shut. */
  readonly total: number
}

/** Belastingsgraad of one node: largest peak in either direction / capacity. Same definition as the
 *  congestion map layer and the scope panel — one number, one meaning, everywhere. */
function ratioOf(r: ResultNodeRow | undefined): number | null {
  const cap = r?.capacity_kW ?? 0
  if (!(cap > 0)) return null
  if (r?.peakLoad_kW == null && r?.peakFeedin_kW == null) return null
  return Math.max(r?.peakLoad_kW ?? 0, -(r?.peakFeedin_kW ?? 0), 0) / cap
}

/**
 * Everything one hop below `nodeId`, grouped and sorted, ready to render.
 *
 * Sorting is by id with a NUMERIC collator, so `T1.2` lands before `T1.10` instead of after it — the demo
 * datasets number their nodes and connections and plain lexicographic order reads as shuffled.
 *
 * @param nodeId the clicked grid node, or null/'' when nothing is selected
 * @param geo    the `GET /geo` payload (may be null before it loads)
 * @param data   the bulk results payload, for capacity/peaks; omit or null in the static snapshot
 */
export function downstreamOf(
  nodeId: string | null | undefined,
  geo: GeoLike | null | undefined,
  data?: ResultsLike | null,
): Downstream {
  const empty: Downstream = { nodeId: nodeId ?? '', type: null, parentId: null, loops: [], nodes: [], conns: [], total: 0 }
  if (!nodeId) return empty

  const geoNodes = geo?.gridNodes ?? []
  const geoConns = geo?.connections ?? []

  const resNodes = new Map<string, ResultNodeRow>()
  for (const n of data?.gridNodes ?? []) if (n.id) resNodes.set(n.id, n)
  const resConns = new Map<string, ResultConnRow>()
  for (const c of data?.gridConnections ?? []) if (c.id) resConns.set(c.id, c)

  // One pass over each list: how many children every node has, plus the rows we need for THIS node.
  const childCount = new Map<string, number>()
  const bump = (id: string | null | undefined) => { if (id) childCount.set(id, (childCount.get(id) ?? 0) + 1) }
  const childNodes: GeoNodeRow[] = []
  let self: GeoNodeRow | undefined
  for (const n of geoNodes) {
    bump(n.parentId)
    if (n.id === nodeId) self = n
    else if (n.parentId === nodeId) childNodes.push(n)
  }
  const childConns: GeoConnRow[] = []
  for (const c of geoConns) {
    bump(c.parentId)
    if (c.parentId === nodeId) childConns.push(c)
  }

  const collator = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' })
  const cmp = (a: { id: string }, b: { id: string }) => collator.compare(a.id, b.id)

  const mapped: DownstreamNode[] = childNodes
    .filter((n): n is GeoNodeRow & { id: string } => !!n.id)
    .map((n) => {
      const r = resNodes.get(n.id)
      const type = n.type ?? r?.type ?? null
      return {
        id: n.id,
        type,
        isLoop: type === LOOP_NODE_TYPE,
        childCount: childCount.get(n.id) ?? 0,
        capacity_kW: r?.capacity_kW ?? null,
        peakLoad_kW: r?.peakLoad_kW ?? null,
        ratio: ratioOf(r),
      }
    })
    .sort(cmp)

  const conns: DownstreamConn[] = childConns
    .filter((c): c is GeoConnRow & { id: string } => !!c.id)
    .map((c) => {
      const r = resConns.get(c.id)
      return {
        id: c.id,
        type: r?.type ?? null,
        active: r?.active ?? c.active ?? null,
        peakDelivery_kW: r?.peakDelivery_kW ?? null,
        peakFeedin_kW: r?.peakFeedin_kW ?? null,
        // Nothing to check against ⇒ nothing to refuse. An empty (or absent) payload means the results have
        // not arrived yet, not that 224 connections vanished.
        known: resConns.size === 0 || resConns.has(c.id),
      }
    })
    .sort(cmp)

  const loops = mapped.filter((n) => n.isLoop)
  const nodes = mapped.filter((n) => !n.isLoop)
  return {
    nodeId,
    type: self?.type ?? resNodes.get(nodeId)?.type ?? null,
    parentId: self?.parentId ?? null,
    loops,
    nodes,
    conns,
    total: loops.length + nodes.length + conns.length,
  }
}
