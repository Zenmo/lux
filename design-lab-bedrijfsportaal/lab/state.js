/* ===========================================================================
   One store, shared by every variant.

   A variant NEVER keeps its own copy of a control value or of the board. It
   reads `S` and calls `set(patch)`. That is not tidiness for its own sake: the
   hub page renders two variants side by side in iframes, and the only way a
   reader can judge "which of these is nicer to drive" is if both are driving
   the SAME model with the same numbers in it. A variant that hid state locally
   would look better than it is.

   The store also carries the two facts the original screen kept and the
   current app still gets wrong often enough to be worth designing for:

     dirty   — a control moved since the last compute, so the results on
               screen are older than the settings above them. The original
               screen invalidated its charts on every slider move
               (f_resetSettings). Every variant has to SAY that, not hide it.
     busy    — a compute is running. UI_company's own
               gr_simulateYearToCalculateKPIs put a whole screen over the
               portal while the year ran.
   =========================================================================== */

import { CONTROLS, PRESETS, OWNED } from './model.js'

const initialValues = {}
for (const c of CONTROLS) if (c.value !== undefined) initialValues[c.id] = c.value

export const S = {
  /** control id -> value */
  values: Object.assign({}, initialValues),
  /** which owned connection the portal is showing */
  gc: OWNED[0].id,
  /** results chrome */
  mode: 'energy',
  period: 'year',
  view: 'live',
  carrier: 'electricity',
  /** THE BOARD — the issue's own ask: "make it dynamic to add or remove results charts" */
  board: PRESETS[0].charts.slice(0, 2),
  columns: 2,
  /** per-chart view/period overrides, so two cards on one board can show different windows */
  cardState: {},
  /** compare columns (variant 4 uses all of them; the others use one) */
  compare: ['live'],
  /** chrome */
  dirty: false,
  busy: false,
  pendingChanges: 0,
  showKpis: true,
  tripDialog: null,      // null | 'CAR' | 'VAN' | 'TRUCK'
  error: null,
  /** frozen copies of `values`, keyed 'snap:1', 'snap:2', … */
  snapshots: {},
}

const subs = new Set()

export function set(patch) {
  let changed = false
  for (const k of Object.keys(patch)) {
    if (S[k] !== patch[k]) { S[k] = patch[k]; changed = true }
  }
  if (changed) emit()
}

/** Move a control. Any control move makes the results stale — that is the original's own rule. */
export function setValue(id, v) {
  if (S.values[id] === v) return
  S.values = Object.assign({}, S.values, { [id]: v })
  S.dirty = true
  S.pendingChanges += 1
  emit()
}

/**
 * The same, WITHOUT waking the page. Used while a slider is being dragged.
 *
 * WHY. A repaint on every `input` event would destroy the very <input> the
 * pointer is captured by, and the drag would die on the first frame. The
 * alternatives are worse: a virtual DOM the lab does not need, or a variant
 * that quietly keeps its own copy of the value and stops being comparable.
 * So: drag updates the number beside the slider and the store; the release
 * (`change`) repaints. Nothing is lost — the results were stale from the first
 * pixel of the drag anyway, and every variant says so on screen.
 */
export function setValueQuiet(id, v) {
  if (S.values[id] === v) return
  S.values = Object.assign({}, S.values, { [id]: v })
  if (!S.dirty) { S.dirty = true; S.pendingChanges = 0 }
  S.pendingChanges += 1
}

/** End of a drag: now repaint. */
export function commitValues() { emit() }

export function resetValues() {
  S.values = Object.assign({}, initialValues)
  S.dirty = false
  S.pendingChanges = 0
  emit()
}

/**
 * The fake compute. Real enough to be judged: it takes time, it clears `dirty`, and it can REFUSE.
 *
 * The refusal matters. `gr_errorScreen` / `f_setErrorScreen` / `button_errorOK` are three of the
 * original's 43 controls, and a design that never shows the error state has quietly dropped them —
 * the reachability check in NUMBERS.md caught exactly that on the first pass. The engine's own
 * refusal is `CompanyCatalog.rejectImpossibleCapacities` (contract above physical); the sliders here
 * are already capped at physical, so the reachable equivalent is a contracted delivery of 0 kW on a
 * connection that has demand.
 */
export function compute() {
  if (S.busy) return
  if (S.values.sl_GCCapacityCompany === 0) { S.error = 'err.zeroCapacity'; emit(); return }
  S.busy = true
  emit()
  setTimeout(() => {
    S.busy = false
    S.dirty = false
    S.pendingChanges = 0
    emit()
  }, 900)
}

/** button_errorOK — the original's `gr_errorScreen.setVisible(false)`, and nothing else. */
export function dismissError() { S.error = null; emit() }

/* ── the board ───────────────────────────────────────────────────────────── */
export function addChart(id) {
  if (S.board.includes(id)) return
  S.board = S.board.concat([id])
  emit()
}
export function removeChart(id) {
  S.board = S.board.filter((c) => c !== id)
  emit()
}
export function moveChart(id, delta) {
  const i = S.board.indexOf(id)
  const j = i + delta
  if (i < 0 || j < 0 || j >= S.board.length) return
  const b = S.board.slice()
  b.splice(j, 0, b.splice(i, 1)[0])
  S.board = b
  emit()
}
export function setBoard(ids) { S.board = ids.slice(); emit() }

/** Swap one card for another, keeping its slot — the mechanism a fixed pane grid needs. */
export function replaceChart(oldId, newId) {
  if (S.board.includes(newId)) return
  const b = S.board.slice()
  const i = b.indexOf(oldId)
  if (i < 0) b.push(newId); else b[i] = newId
  S.board = b
  emit()
}

/** Grow or shrink a fixed pane grid to exactly n panes, filling from the charts not yet shown. */
export function setPanes(n) {
  const b = S.board.slice()
  while (b.length > n) b.pop()
  const spare = PRESETS[3].charts.filter((c) => !b.includes(c))
  while (b.length < n && spare.length) b.push(spare.shift())
  S.board = b
  S.columns = n <= 1 ? 1 : n <= 2 ? 2 : 2
  emit()
}

/* ===========================================================================
   SUBJECTS — what a compare column stands for.
   'live'          the connection as the sliders have it right now
   'snap:<n>'      a frozen copy of the settings, taken with "Momentopname maken"
   'gc:<id>'       another connection of the same owner
   'scen:current'  / 'scen:future'  the two per-company scenario records
   =========================================================================== */
let snapSeq = 0

export function subjectLabel(id) {
  if (id === 'live') return { key: 'cmp.live', suffix: null }
  if (id.startsWith('snap:')) return { key: 'cmp.snapshot', suffix: id.slice(5) }
  if (id.startsWith('gc:')) {
    const gc = OWNED.find((c) => c.id === id.slice(3))
    return { key: 'portal.connection', suffix: gc ? gc.address : id.slice(3) }
  }
  if (id === 'scen:current') return { key: 'opt.scenario.current', suffix: null }
  if (id === 'scen:future') return { key: 'opt.scenario.future', suffix: null }
  return { key: 'cmp.baseline', suffix: null }
}

export function addSubject(id) {
  if (S.compare.includes(id)) return
  S.compare = S.compare.concat([id])
  emit()
}
export function removeSubject(id) {
  if (S.compare.length <= 1) return
  S.compare = S.compare.filter((s) => s !== id)
  emit()
}
export function takeSnapshot() {
  snapSeq += 1
  const id = 'snap:' + snapSeq
  S.snapshots = Object.assign({}, S.snapshots, { [id]: Object.assign({}, S.values) })
  S.compare = S.compare.concat([id])
  emit()
}

/** The chart options for one subject. Everything a column draws goes through here. */
export function optsFor(subject) {
  if (!subject || subject === 'live') return opts()
  if (subject.startsWith('snap:')) return optsFromValues((S.snapshots || {})[subject] || S.values)
  if (subject.startsWith('gc:')) {
    const gc = OWNED.find((c) => c.id === subject.slice(3))
    if (!gc) return opts()
    // Another connection has its own capacities and its own, smaller, installed base.
    const scale = gc.physical_kW / OWNED[0].physical_kW
    return {
      contract_kW: gc.delivery_kW, feedin_kW: gc.feedin_kW,
      pv_kW: Math.round(210 * scale), battery_kWh: 0,
      savings_pct: 0, evShare: scale,
    }
  }
  if (subject === 'scen:current') {
    return { contract_kW: 800, feedin_kW: 400, pv_kW: 210, battery_kWh: 0, savings_pct: 0, evShare: 0.4 }
  }
  if (subject === 'scen:future') {
    return { contract_kW: 800, feedin_kW: 400, pv_kW: 940, battery_kWh: 600, savings_pct: 18, evShare: 1.6 }
  }
  return opts()
}

function optsFromValues(v) {
  return {
    contract_kW: v.sl_GCCapacityCompany,
    feedin_kW: v.sl_GCCapacityCompany_Feedin,
    pv_kW: v.sl_rooftopPVCompany,
    battery_kWh: v.sl_batteryCompany,
    savings_pct: v.sl_electricityDemandCompanyReduction,
    evShare: (v.sl_electricCarsCompany + v.sl_electricVansCompany * 1.6 + v.sl_electricTrucksCompany * 4) / 18,
  }
}

/** Per-card overrides — a card with no override follows the portal-wide selection. */
export function cardSet(id, patch) {
  S.cardState = Object.assign({}, S.cardState, { [id]: Object.assign({}, S.cardState[id], patch) })
  emit()
}
export function cardOf(id) {
  return Object.assign({ view: S.view, period: S.period, carrier: S.carrier, size: 1 }, S.cardState[id])
}

/* ── the numbers the charts are drawn from, derived from the control values ─ */
export function opts() {
  const v = S.values
  return {
    contract_kW: v.sl_GCCapacityCompany,
    feedin_kW: v.sl_GCCapacityCompany_Feedin,
    pv_kW: v.sl_rooftopPVCompany,
    battery_kWh: v.sl_batteryCompany,
    savings_pct: v.sl_electricityDemandCompanyReduction,
    evShare: (v.sl_electricCarsCompany + v.sl_electricVansCompany * 1.6 + v.sl_electricTrucksCompany * 4) / 18,
  }
}

export function subscribe(fn) { subs.add(fn); return () => subs.delete(fn) }
function emit() { for (const fn of subs) fn(S) }
