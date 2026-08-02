// A-47 — ONE definition of "did this control actually move?", and one of "what did the engine refuse to
// take?". Both queues in this app need them: the AREA queue in App.svelte and the per-connection queue on the
// company screen. They used to answer the first question differently — the company screen tested key presence
// only, so a control moved and moved back still read as changed and still offered an ~11 s recompute of
// numbers already on screen.

/**
 * Same value, MEASURED AT THE PRECISION OF THE CONTROL. Two things make a plain `===` the wrong test:
 * the flavours differ (a range hands back 5, a checkbox 1, a catalog may hold either as a string), and the
 * engine's own numbers carry float drift — `company_rooftop_pv_pct` comes back as 76.99999999999999 for a
 * slider whose notch is 1, so `===` never matches and the screen would keep offering a run it does not need.
 * Half a notch is the tolerance: anything the reader can actually set is at least a whole notch away.
 */
export function sameValue(a: unknown, b: unknown, step = 0): boolean {
  if (a === b) return true
  const na = Number(a), nb = Number(b)
  if (!Number.isFinite(na) || !Number.isFinite(nb)) return false
  return Math.abs(na - nb) < (step > 0 ? step / 2 : 1e-9)
}

/** One control the engine took a different value for than the one it was sent. */
export interface Unhonoured {
  readonly id: string
  /** the control's own words, as the reader sees them in the left rail */
  readonly label: string
  readonly asked: number
  readonly got: number
  readonly unit: string
}

/** The shape of the slider rows this reads — a subset of what GET /catalog serves per control. */
interface ControlLike {
  id: string
  label?: string
  value?: unknown
  step?: unknown
  unit?: string | null
}
interface CatalogLike {
  tabs?: readonly { groups?: readonly { sliders?: readonly ControlLike[] }[] }[]
}

/**
 * WHAT THE ENGINE DID WITH WHAT WE SENT — read off the catalog it hands back after the run, which is the only
 * place the truth exists. The POST's own `appliedValues` cannot answer this: measured 2 Aug against the live
 * engine, `POST /values {scenario:"Buurtbatterij", values:{grid_batteries_mwh:7.7}}` answers
 * `appliedValues: {"grid_batteries_mwh":7.7}` while the catalog re-read that follows says `value: 10`,
 * `min: 10` — the field echoes the REQUEST, not the result.
 *
 * The tolerance is the control's NEW step, because a scenario can move a control's whole range.
 */
export function unhonouredValues(sent: Readonly<Record<string, unknown>>, cat: CatalogLike | null): Unhonoured[] {
  const out: Unhonoured[] = []
  if (!cat) return out
  for (const tab of cat.tabs ?? []) {
    for (const g of tab.groups ?? []) {
      for (const s of g.sliders ?? []) {
        if (!Object.prototype.hasOwnProperty.call(sent, s.id)) continue
        const step = Number(s.step) || 0
        if (sameValue(sent[s.id], s.value, step)) continue
        const asked = Number(sent[s.id]), got = Number(s.value)
        if (!Number.isFinite(asked) || !Number.isFinite(got)) continue
        out.push({ id: s.id, label: s.label ?? s.id, asked, got, unit: s.unit ?? '' })
      }
    }
  }
  return out
}
