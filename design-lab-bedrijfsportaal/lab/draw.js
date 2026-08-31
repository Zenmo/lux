/* ===========================================================================
   The lab's drawing surface — every chart, by hand, into an SVG viewBox.

   WHY BY HAND AND NOT ECHARTS. The app draws with ECharts and will keep doing
   so; this folder must run from a static file server with no npm install, no
   bundler and no network (CONTRACT.md rule 1). Hand-drawn SVG is the only way
   to get real shapes on screen under that constraint. NONE of this arithmetic
   ports: when a variant is implemented, the picture is rebuilt on ChartPanel
   and its `height` prop. What ports is the LAYOUT — how big the picture is
   against its card, what the legend says, which key figures sit under it.

   THE VIEWBOX IS MEASURED, NOT FIXED — and that is a correction worth writing
   down. The first cut drew every chart into a fixed 400-wide viewBox and let
   CSS scale it to the card. That silently scales the TEXT too: a 7 px tick
   label in a 400-wide box lands at 4.5 real pixels inside a 250 px card, which
   is less than half the 12 px floor this lab set itself. So the card measures
   itself first and the viewBox is drawn at the real pixel width. One viewBox
   unit is then one CSS pixel, `.cx-t { font-size: 12px }` means twelve pixels,
   and the floor holds at every card width.

   COLOUR IS TOKENS ONLY. Every fill and stroke is a var(--lux-*) or var(--dv-*)
   read off the page, so both themes work with no second palette and the
   colours are literally the app's. `currentColor` is the only non-token ink,
   for axis furniture that must follow the text colour.

   COLOUR IS NEVER THE ONLY CARRIER. Auke is colourblind — a standing rule of
   this codebase. Every series is also named in the legend with its value,
   every threshold is also a labelled line, and over-limit area is hatched.
   =========================================================================== */

import { YEAR, netAt, rangeOf, series, metrics, periodById, fmt, COMPANY } from './model.js'
import { t } from './i18n.js'

/* Text sizes, in real pixels because the viewBox is measured. Keep in step with lab.css. */
const FS = 12
const PAD = { l: 46, r: 10, t: 12, b: 26 }

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]))
const n2 = (v) => Math.round(v * 100) / 100

function svg(w, h, body, label) {
  return '<svg class="cx" viewBox="0 0 ' + w + ' ' + h + '" width="' + w + '" height="' + h + '" ' +
    'role="img" aria-label="' + esc(label || '') + '">' + body + '</svg>'
}

/** The label column of a bar chart: wide enough for a Dutch compound, never more than a third. */
const labelCol = (w) => Math.max(72, Math.min(150, w * 0.3))

function frame(w, h, yTicks) {
  const x0 = PAD.l, x1 = w - PAD.r, y1 = h - PAD.b
  let s = '<g class="cx-ax" fill="currentColor" stroke="currentColor">'
  s += '<line x1="' + x0 + '" y1="' + y1 + '" x2="' + x1 + '" y2="' + y1 + '" stroke-width="1" opacity="0.5"/>'
  for (const tk of yTicks) {
    s += '<line x1="' + x0 + '" y1="' + n2(tk.y) + '" x2="' + x1 + '" y2="' + n2(tk.y) +
      '" stroke-width="1" opacity="' + (tk.zero ? 0.45 : 0.14) + '"/>'
    s += '<text class="cx-t" x="' + (x0 - 5) + '" y="' + n2(tk.y + FS * 0.35) + '" text-anchor="end" stroke="none">' +
      esc(tk.label) + '</text>'
  }
  return s + '</g>'
}

function xLabels(w, h, labels) {
  const x0 = PAD.l, x1 = w - PAD.r, y = h - PAD.b + FS + 2
  let s = '<g class="cx-ax" fill="currentColor" stroke="none">'
  labels.forEach((l, i) => {
    const x = x0 + ((x1 - x0) * i) / Math.max(1, labels.length - 1)
    s += '<text class="cx-t" x="' + n2(x) + '" y="' + y + '" text-anchor="' +
      (i === 0 ? 'start' : i === labels.length - 1 ? 'end' : 'middle') + '">' + esc(l) + '</text>'
  })
  return s + '</g>'
}

function niceTicks(lo, hi, h) {
  const y0 = PAD.t, y1 = h - PAD.b
  const span = hi - lo || 1
  const raw = span / Math.max(2, Math.floor((y1 - y0) / 42))
  const mag = Math.pow(10, Math.floor(Math.log10(raw)))
  const step = [1, 2, 2.5, 5, 10].map((m) => m * mag).find((x) => x >= raw) || mag * 10
  const out = []
  for (let v = Math.ceil(lo / step) * step; v <= hi + 1e-9; v += step) {
    out.push({ y: y1 - ((v - lo) / span) * (y1 - y0), label: fmt.n(Math.round(v)), zero: Math.abs(v) < 1e-9 })
  }
  return out
}

const periodLabels = (period) => {
  const p = periodById(period)
  if (p.id === 'year') return ['jan', 'apr', 'jul', 'okt', 'dec']
  if (p.id === 'day') return ['00:00', '06:00', '12:00', '18:00', '24:00']
  return ['ma', 'di', 'wo', 'do', 'vr', 'za', 'zo']
}

function limit(w, y, label, colour) {
  return '<g><line x1="' + PAD.l + '" y1="' + n2(y) + '" x2="' + (w - PAD.r) + '" y2="' + n2(y) +
    '" stroke="' + colour + '" stroke-width="1.5" stroke-dasharray="5 4"/>' +
    '<text class="cx-t" x="' + (w - PAD.r - 3) + '" y="' + n2(y - 4) + '" text-anchor="end" fill="' + colour +
    '">' + esc(label) + '</text></g>'
}

/* ===========================================================================
   PROFILES — the connection's quarter-hour exchange with the grid.
   =========================================================================== */
function drawProfile(w, h, st) {
  const o = st.opts
  const pts = series(st.period, o, Math.max(60, Math.round(w * 0.9)))
  const contract = o.contract_kW
  const feedin = -(o.feedin_kW || 400)
  const lo = Math.min(feedin * 1.12, ...pts.map((p) => p.min))
  const hi = Math.max(contract * 1.12, ...pts.map((p) => p.max))
  const x0 = PAD.l, x1 = w - PAD.r, y0 = PAD.t, y1 = h - PAD.b
  const X = (i) => x0 + ((x1 - x0) * i) / Math.max(1, pts.length - 1)
  const Y = (v) => y1 - ((v - lo) / (hi - lo)) * (y1 - y0)

  let s = frame(w, h, niceTicks(lo, hi, h))

  if (st.view === 'impexp') {
    let up = 'M' + x0 + ',' + n2(Y(0)), dn = 'M' + x0 + ',' + n2(Y(0))
    pts.forEach((p, i) => { up += ' L' + n2(X(i)) + ',' + n2(Y(Math.max(0, p.max))) })
    up += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
    pts.forEach((p, i) => { dn += ' L' + n2(X(i)) + ',' + n2(Y(Math.min(0, p.min))) })
    dn += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
    s += '<path d="' + up + '" fill="var(--lux-flow-import-power)" opacity="0.85"/>'
    s += '<path d="' + dn + '" fill="var(--lux-flow-own)" opacity="0.85"/>'
  } else if (st.view === 'consprod') {
    const [a, b] = rangeOf(st.period)
    const step = Math.max(1, Math.floor((b - a) / pts.length))
    let cons = 'M' + x0 + ',' + n2(Y(0)), prod = 'M' + x0 + ',' + n2(Y(0))
    let k = 0
    for (let i = a; i < b && k < pts.length; i += step, k++) {
      const c = YEAR.demand[i] * (1 - (o.savings_pct || 0) / 100) + YEAR.ev[i]
      const p = YEAR.pv[i] * (o.pv_kW / 210)
      cons += ' L' + n2(X(k)) + ',' + n2(Y(c))
      prod += ' L' + n2(X(k)) + ',' + n2(Y(-p))
    }
    cons += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
    prod += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
    s += '<path d="' + prod + '" fill="var(--lux-series-solar)" opacity="0.8"/>'
    s += '<path d="' + cons + '" fill="var(--dv-base)" opacity="0.5"/>'
  } else {
    let band = 'M' + x0 + ',' + n2(Y(pts[0].max))
    pts.forEach((p, i) => { band += ' L' + n2(X(i)) + ',' + n2(Y(p.max)) })
    for (let i = pts.length - 1; i >= 0; i--) band += ' L' + n2(X(i)) + ',' + n2(Y(pts[i].min))
    s += '<path d="' + band + ' Z" fill="var(--dv-net)" opacity="0.28"/>'
    let line = ''
    pts.forEach((p, i) => { line += (i ? ' L' : 'M') + n2(X(i)) + ',' + n2(Y(p.mean)) })
    s += '<path d="' + line + '" fill="none" stroke="var(--dv-net)" stroke-width="1.4"/>'
  }

  s += limit(w, Y(contract), t('ser.contract') + ' ' + fmt.kW(contract), 'var(--dv-cap)')
  s += limit(w, Y(feedin), t('ser.contract') + ' ' + fmt.kW(Math.abs(feedin)), 'var(--dv-cap)')
  return s + xLabels(w, h, periodLabels(st.period))
}

/* ===========================================================================
   TOTALS — horizontal bars, each split into what it is made of.
   =========================================================================== */
function drawTotals(w, h, st) {
  const m = metrics(st.period, st.opts)
  const rows = [
    { key: 'kpi.consumption', total: m.consumption_MWh, parts: [
      { k: 'ser.demand', v: m.consumption_MWh * 0.62, c: 'var(--dv-base)' },
      { k: 'ser.ev', v: m.consumption_MWh * 0.26, c: 'var(--dv-ev)' },
      { k: 'ser.heatpump', v: m.consumption_MWh * 0.12, c: 'var(--dv-hp)' }] },
    { key: 'kpi.production', total: m.production_MWh, parts: [
      { k: 'ser.pv', v: m.production_MWh, c: 'var(--dv-pv)' }] },
    { key: 'kpi.imported', total: m.imported_MWh, parts: [
      { k: 'ser.import', v: m.imported_MWh, c: 'var(--lux-flow-import-power)' }] },
    { key: 'kpi.exported', total: m.exported_MWh, parts: [
      { k: 'ser.export', v: m.exported_MWh, c: 'var(--lux-flow-own)' }] },
  ]
  const max = Math.max(...rows.map((r) => r.total)) || 1
  const L = labelCol(w)
  const x0 = L + 6, x1 = w - 76
  const gap = (h - 8) / rows.length
  const bh = Math.min(20, gap * 0.52)
  let s = ''
  rows.forEach((r, i) => {
    const y = 6 + i * gap
    s += '<text class="cx-t" x="' + n2(L) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" text-anchor="end" ' +
      'fill="currentColor">' + esc(t(r.key)) + '</text>'
    let x = x0
    r.parts.forEach((p) => {
      const bw = ((x1 - x0) * p.v) / max
      s += '<rect x="' + n2(x) + '" y="' + n2(y) + '" width="' + n2(Math.max(0, bw)) + '" height="' + n2(bh) +
        '" fill="' + p.c + '"><title>' + esc(t(p.k) + ' — ' + fmt.MWh(p.v)) + '</title></rect>'
      x += bw
    })
    s += '<text class="cx-t" x="' + n2(x1 + 5) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) +
      '" fill="currentColor">' + esc(fmt.MWh(r.total)) + '</text>'
  })
  return s
}

/* ===========================================================================
   GRID LOAD — the load duration curve, over an axis of HOURS.
   Time over a limit is counted in hours, not per cent: a share needs a
   denominator, and under a period split the denominator moves.
   =========================================================================== */
function drawLdc(w, h, st) {
  const [a, b] = rangeOf(st.period)
  const vals = []
  const step = Math.max(1, Math.floor((b - a) / Math.max(120, w * 2)))
  for (let i = a; i < b; i += step) vals.push(netAt(i, st.opts))
  vals.sort((p, q) => q - p)
  const contract = st.opts.contract_kW
  const lo = Math.min(0, vals[vals.length - 1]), hi = Math.max(contract * 1.08, vals[0])
  const x0 = PAD.l, x1 = w - PAD.r, y0 = PAD.t, y1 = h - PAD.b
  const X = (i) => x0 + ((x1 - x0) * i) / (vals.length - 1)
  const Y = (v) => y1 - ((v - lo) / (hi - lo)) * (y1 - y0)
  let s = frame(w, h, niceTicks(lo, hi, h))
  let d = 'M' + x0 + ',' + n2(Y(0))
  vals.forEach((v, i) => { d += ' L' + n2(X(i)) + ',' + n2(Y(v)) })
  d += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
  s += '<path d="' + d + '" fill="var(--dv-net)" opacity="0.3"/>'
  let line = ''
  vals.forEach((v, i) => { line += (i ? ' L' : 'M') + n2(X(i)) + ',' + n2(Y(v)) })
  s += '<path d="' + line + '" fill="none" stroke="var(--lux-netload-curve)" stroke-width="1.6"/>'
  const overIdx = vals.findIndex((v) => v < contract)
  if (overIdx > 0) {
    const pid = 'hx-' + st.uid
    s += '<defs><pattern id="' + pid + '" width="5" height="5" patternTransform="rotate(45)" ' +
      'patternUnits="userSpaceOnUse"><line x1="0" y1="0" x2="0" y2="5" stroke="var(--dv-load-over)" ' +
      'stroke-width="2"/></pattern></defs>'
    let ov = 'M' + x0 + ',' + n2(Y(contract))
    for (let i = 0; i < overIdx; i++) ov += ' L' + n2(X(i)) + ',' + n2(Y(vals[i]))
    ov += ' L' + n2(X(overIdx)) + ',' + n2(Y(contract)) + ' Z'
    s += '<path d="' + ov + '" fill="url(#' + pid + ')" opacity="0.95"/>'
  }
  s += limit(w, Y(contract), t('ser.contract') + ' ' + fmt.kW(contract), 'var(--dv-cap)')
  const hours = (b - a) / 4
  return s + xLabels(w, h, ['0', fmt.n(Math.round(hours / 2)) + ' ' + t('axis.hours'), fmt.n(Math.round(hours))])
}

/* ===========================================================================
   FLOWS — a Sankey of the window.
   =========================================================================== */
function drawSankey(w, h, st) {
  const m = metrics(st.period, st.opts)
  const src = [
    { k: 'ser.import', v: m.imported_MWh, c: 'var(--lux-flow-import-power)' },
    { k: 'ser.pv', v: m.production_MWh, c: 'var(--dv-pv)' },
  ]
  const dst = [
    { k: 'kpi.consumption', v: m.consumption_MWh, c: 'var(--dv-base)' },
    { k: 'ser.export', v: m.exported_MWh, c: 'var(--lux-flow-own)' },
  ]
  const stot = src.reduce((s2, x) => s2 + x.v, 0) || 1
  const dtot = dst.reduce((s2, x) => s2 + x.v, 0) || 1
  const side = Math.max(88, Math.min(150, w * 0.26))
  const top = FS + 4, bot = h - FS - 4, span = Math.max(20, bot - top), gap = 10
  const xL = side, xR = w - side, nw = 12
  let s = ''
  let y = top
  const sp = []
  src.forEach((nn) => { const hh = (span - gap * (src.length - 1)) * (nn.v / stot); sp.push({ n: nn, y, h: hh }); y += hh + gap })
  y = top
  const dp = []
  dst.forEach((nn) => { const hh = (span - gap * (dst.length - 1)) * (nn.v / dtot); dp.push({ n: nn, y, h: hh }); y += hh + gap })
  sp.forEach((A) => {
    let oy = A.y
    dp.forEach((B) => {
      const frac = B.h / (span - gap * (dp.length - 1))
      const hh = A.h * frac
      const by = B.y + (A.h ? ((oy - A.y) / A.h) * B.h : 0)
      const mid = w / 2
      const d = 'M' + n2(xL) + ',' + n2(oy) + ' C' + n2(mid) + ',' + n2(oy) + ' ' + n2(mid) + ',' + n2(by) +
        ' ' + n2(xR) + ',' + n2(by) + ' L' + n2(xR) + ',' + n2(by + hh) + ' C' + n2(mid) + ',' + n2(by + hh) +
        ' ' + n2(mid) + ',' + n2(oy + hh) + ' ' + n2(xL) + ',' + n2(oy + hh) + ' Z'
      s += '<path d="' + d + '" fill="' + A.n.c + '" opacity="0.32"/>'
      oy += hh
    })
  })
  sp.forEach((p) => {
    s += '<rect x="' + n2(xL - nw) + '" y="' + n2(p.y) + '" width="' + nw + '" height="' + n2(Math.max(2, p.h)) +
      '" fill="' + p.n.c + '"/>'
    s += '<text class="cx-t" x="' + n2(xL - nw - 6) + '" y="' + n2(p.y + p.h / 2 + FS * 0.35) +
      '" text-anchor="end" fill="currentColor">' + esc(t(p.n.k)) + '</text>'
    s += '<text class="cx-t" x="' + n2(xL - nw - 6) + '" y="' + n2(p.y + p.h / 2 + FS * 1.5) +
      '" text-anchor="end" fill="currentColor" opacity="0.72">' + esc(fmt.MWh(p.n.v)) + '</text>'
  })
  dp.forEach((p) => {
    s += '<rect x="' + n2(xR) + '" y="' + n2(p.y) + '" width="' + nw + '" height="' + n2(Math.max(2, p.h)) +
      '" fill="' + p.n.c + '"/>'
    s += '<text class="cx-t" x="' + n2(xR + nw + 6) + '" y="' + n2(p.y + p.h / 2 + FS * 0.35) +
      '" fill="currentColor">' + esc(t(p.n.k)) + '</text>'
    s += '<text class="cx-t" x="' + n2(xR + nw + 6) + '" y="' + n2(p.y + p.h / 2 + FS * 1.5) +
      '" fill="currentColor" opacity="0.72">' + esc(fmt.MWh(p.n.v)) + '</text>'
  })
  return s
}

/* ===========================================================================
   STORAGE / BALANCE / APPLIANCES
   =========================================================================== */
function drawBattery(w, h, st) {
  const [a, b] = rangeOf(st.period)
  const step = Math.max(1, Math.floor((b - a) / Math.max(60, w)))
  const soc = []
  let s0 = 0.5
  const cap = Math.max(1, st.opts.battery_kWh || 400)
  for (let i = a; i < b; i += step) {
    s0 += (-netAt(i, st.opts) / 4) / cap * 0.6
    s0 = Math.max(0.05, Math.min(0.95, s0))
    soc.push(s0)
  }
  const x0 = PAD.l, x1 = w - PAD.r, y0 = PAD.t, y1 = h - PAD.b
  const X = (i) => x0 + ((x1 - x0) * i) / Math.max(1, soc.length - 1)
  const Y = (v) => y1 - v * (y1 - y0)
  let s = frame(w, h, [0, 0.5, 1].map((v) => ({ y: Y(v), label: Math.round(v * 100) + '%', zero: v === 0 })))
  let d = 'M' + x0 + ',' + n2(Y(0))
  soc.forEach((v, i) => { d += ' L' + n2(X(i)) + ',' + n2(Y(v)) })
  d += ' L' + n2(x1) + ',' + n2(Y(0)) + ' Z'
  s += '<path d="' + d + '" fill="var(--dv-batt)" opacity="0.42"/>'
  let line = ''
  soc.forEach((v, i) => { line += (i ? ' L' : 'M') + n2(X(i)) + ',' + n2(Y(v)) })
  s += '<path d="' + line + '" fill="none" stroke="var(--dv-batt)" stroke-width="1.5"/>'
  return s + xLabels(w, h, periodLabels(st.period))
}

function drawBalance(w, h, st) {
  const m = metrics(st.period, st.opts)
  const parts = [
    { k: 'ser.selfUsed', v: m.selfConsumed_MWh, c: 'var(--dv-pv)' },
    { k: 'ser.import', v: m.imported_MWh, c: 'var(--lux-flow-import-power)' },
    { k: 'ser.export', v: m.exported_MWh, c: 'var(--lux-flow-own)' },
  ]
  const tot = parts.reduce((s2, p) => s2 + p.v, 0) || 1
  const bh = Math.min(34, h * 0.28)
  const y = h / 2 - bh
  let x = PAD.l, s = ''
  parts.forEach((p) => {
    const bw = ((w - PAD.l - PAD.r) * p.v) / tot
    s += '<rect x="' + n2(x) + '" y="' + n2(y) + '" width="' + n2(bw) + '" height="' + n2(bh) + '" fill="' + p.c + '"/>'
    if (bw > 66) {
      s += '<text class="cx-t" x="' + n2(x + bw / 2) + '" y="' + n2(y + bh + FS + 4) + '" text-anchor="middle" ' +
        'fill="currentColor">' + esc(t(p.k)) + '</text>'
      s += '<text class="cx-t" x="' + n2(x + bw / 2) + '" y="' + n2(y + bh + FS * 2.2 + 4) + '" text-anchor="middle" ' +
        'fill="currentColor" opacity="0.72">' + esc(fmt.MWh(p.v)) + '</text>'
    }
    x += bw
  })
  return s
}

function drawAppliances(w, h, st) {
  const [a, b] = rangeOf(st.period)
  const step = Math.max(1, Math.floor((b - a) / Math.max(60, w * 0.7)))
  const rows = [
    { c: 'var(--dv-base)', f: (i) => YEAR.demand[i] * (1 - (st.opts.savings_pct || 0) / 100) },
    { c: 'var(--dv-ev)', f: (i) => YEAR.ev[i] },
    { c: 'var(--dv-hp)', f: (i) => YEAR.heat[i] * 0.33 },
  ]
  const xs = []
  for (let i = a; i < b; i += step) xs.push(i)
  let hi = 0
  xs.forEach((i) => { hi = Math.max(hi, rows.reduce((s2, r) => s2 + r.f(i), 0)) })
  const x0 = PAD.l, x1 = w - PAD.r, y0 = PAD.t, y1 = h - PAD.b
  const X = (k) => x0 + ((x1 - x0) * k) / Math.max(1, xs.length - 1)
  const Y = (v) => y1 - (v / (hi || 1)) * (y1 - y0)
  let s = frame(w, h, niceTicks(0, hi, h))
  const base = xs.map(() => 0)
  rows.forEach((r) => {
    let top = 'M' + x0 + ',' + n2(Y(base[0]))
    xs.forEach((i, k) => { base[k] += r.f(i); top += ' L' + n2(X(k)) + ',' + n2(Y(base[k])) })
    for (let k = xs.length - 1; k >= 0; k--) top += ' L' + n2(X(k)) + ',' + n2(Y(base[k] - r.f(xs[k])))
    s += '<path d="' + top + ' Z" fill="' + r.c + '" opacity="0.85"/>'
  })
  return s + xLabels(w, h, periodLabels(st.period))
}

/* ===========================================================================
   GTO / SIMULTANEITY
   =========================================================================== */
function drawGto(w, h, st) {
  const m = metrics('year', st.opts)
  const rows = [
    { label: t('kpi.peakImport'), v: m.peakImport_kW, c: 'var(--lux-gauge-delivery)' },
    { label: t('kpi.peakExport'), v: m.peakExport_kW, c: 'var(--lux-gauge-feedin)' },
    { label: t('ser.contract'), v: st.opts.contract_kW, c: 'var(--dv-cap)' },
    { label: t('ser.physical'), v: 1250, c: 'var(--lux-cost-physical)' },
  ]
  const max = Math.max(...rows.map((r) => r.v)) || 1
  const L = labelCol(w)
  const x0 = L + 6, x1 = w - 74
  const gap = (h - 6) / rows.length
  const bh = Math.min(20, gap * 0.55)
  let s = ''
  rows.forEach((r, i) => {
    const y = 4 + i * gap
    s += '<text class="cx-t" x="' + n2(L) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" text-anchor="end" ' +
      'fill="currentColor">' + esc(r.label) + '</text>'
    s += '<rect x="' + n2(x0) + '" y="' + n2(y) + '" width="' + n2(((x1 - x0) * r.v) / max) + '" height="' + n2(bh) +
      '" fill="' + r.c + '"/>'
    s += '<text class="cx-t" x="' + n2(x1 + 5) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" fill="currentColor">' +
      esc(fmt.kW(r.v)) + '</text>'
  })
  return s
}

function drawSimultaneity(w, h, st) {
  const m = metrics('year', st.opts)
  const sumIndividual = m.peakImport_kW * 1.42
  const pct = (m.peakImport_kW / sumIndividual) * 100
  const cx = w / 2, cy = h / 2, r = Math.max(24, Math.min(h / 2 - 14, w / 4))
  const circ = 2 * Math.PI * r
  const sw = Math.max(10, r * 0.28)
  let s = '<g transform="rotate(-90 ' + n2(cx) + ' ' + n2(cy) + ')">'
  s += '<circle cx="' + n2(cx) + '" cy="' + n2(cy) + '" r="' + n2(r) + '" fill="none" stroke="currentColor" ' +
    'opacity="0.16" stroke-width="' + n2(sw) + '"/>'
  s += '<circle cx="' + n2(cx) + '" cy="' + n2(cy) + '" r="' + n2(r) + '" fill="none" stroke="var(--dv-net)" ' +
    'stroke-width="' + n2(sw) + '" stroke-dasharray="' + n2((circ * pct) / 100) + ' ' + n2(circ) + '"/></g>'
  s += '<text class="cx-big" x="' + n2(cx) + '" y="' + n2(cy + 2) + '" text-anchor="middle" fill="currentColor">' +
    esc(fmt.pct(pct)) + '</text>'
  s += '<text class="cx-t" x="' + n2(cx) + '" y="' + n2(cy + FS + 10) + '" text-anchor="middle" ' +
    'fill="currentColor" opacity="0.72">' + esc(t('chart.gelijktijdigheid')) + '</text>'
  return s
}

/* ===========================================================================
   MONEY — every number here is filler and wears a * in the legend.
   =========================================================================== */
function costRows(id, st) {
  const m = metrics('year', st.opts)
  if (id === 'energyCosts') return [
    { label: t('carrier.electricity'), v: m.imported_MWh * 140, c: 'var(--lux-cost-energy)' },
    { label: t('carrier.gas'), v: 18400, c: 'var(--lux-total-gas)' },
    { label: t('carrier.fuel'), v: 26800, c: 'var(--lux-total-fuel)' },
  ]
  if (id === 'connectionCosts') return [
    { label: t('ser.contract'), v: st.opts.contract_kW * 34, c: 'var(--lux-cost-contract)' },
    { label: t('kpi.peakImport'), v: m.peakImport_kW * 21, c: 'var(--lux-cost-peak)' },
    { label: t('cap.row.physical'), v: 6200, c: 'var(--lux-cost-physical)' },
  ]
  return [
    { label: 'CAPEX', v: st.opts.pv_kW * 620 + (st.opts.battery_kWh || 0) * 340, c: 'var(--lux-cost-capex)' },
    { label: 'OPEX', v: st.opts.pv_kW * 12 + 4200, c: 'var(--lux-cost-connection)' },
  ]
}

function drawCostBars(w, h, st) {
  const rows = costRows(st.chart, st)
  const max = Math.max(...rows.map((r) => r.v)) || 1
  const L = labelCol(w)
  const x0 = L + 6, x1 = w - 84
  const gap = (h - 8) / rows.length
  const bh = Math.min(22, gap * 0.55)
  let s = ''
  rows.forEach((r, i) => {
    const y = 6 + i * gap
    s += '<text class="cx-t" x="' + n2(L) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" text-anchor="end" ' +
      'fill="currentColor">' + esc(r.label) + '</text>'
    s += '<rect x="' + n2(x0) + '" y="' + n2(y) + '" width="' + n2(((x1 - x0) * r.v) / max) + '" height="' + n2(bh) +
      '" fill="' + r.c + '"/>'
    s += '<text class="cx-t" x="' + n2(x1 + 5) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" fill="currentColor">' +
      esc(fmt.eur(r.v)) + '</text>'
  })
  return s
}

function drawCostDonut(w, h, st) {
  const rows = costRows('energyCosts', st).concat(costRows('connectionCosts', st), costRows('capexOpex', st))
  const tot = rows.reduce((s2, r) => s2 + r.v, 0) || 1
  const r = Math.max(28, Math.min(h / 2 - 10, w * 0.16))
  const cx = r + 14, cy = h / 2, circ = 2 * Math.PI * r
  const sw = Math.max(12, r * 0.34)
  let s = '<g transform="rotate(-90 ' + n2(cx) + ' ' + n2(cy) + ')">', off = 0
  rows.forEach((row) => {
    const len = (circ * row.v) / tot
    s += '<circle cx="' + n2(cx) + '" cy="' + n2(cy) + '" r="' + n2(r) + '" fill="none" stroke="' + row.c +
      '" stroke-width="' + n2(sw) + '" stroke-dasharray="' + n2(Math.max(0, len - 1.5)) + ' ' + n2(circ) +
      '" stroke-dashoffset="' + n2(-off) + '"/>'
    off += len
  })
  s += '</g>'
  s += '<text class="cx-big" x="' + n2(cx) + '" y="' + n2(cy + 3) + '" text-anchor="middle" fill="currentColor">' +
    esc(fmt.eur(tot)) + '</text>'
  const lx = cx + r + 22
  rows.forEach((row, i) => {
    const y = FS + i * ((h - FS * 2) / Math.max(1, rows.length - 1))
    s += '<rect x="' + n2(lx) + '" y="' + n2(y - 8) + '" width="9" height="9" rx="2" fill="' + row.c + '"/>'
    s += '<text class="cx-t" x="' + n2(lx + 14) + '" y="' + n2(y) + '" fill="currentColor">' + esc(row.label) + '</text>'
    s += '<text class="cx-t" x="' + n2(w - 6) + '" y="' + n2(y) + '" text-anchor="end" fill="currentColor" ' +
      'opacity="0.78">' + esc(fmt.eur(row.v)) + '</text>'
  })
  return s
}

function drawCo2(w, h, st) {
  const now = metrics('year', st.opts)
  const base = metrics('year', Object.assign({}, st.opts, { pv_kW: 210, savings_pct: 0 }))
  const rows = [
    { label: t('cmp.baseline'), v: base.co2_t, c: 'var(--lux-text-muted)' },
    { label: t('opt.scenario.custom'), v: now.co2_t, c: 'var(--lux-series-co2)' },
  ]
  const max = Math.max(...rows.map((r) => r.v)) || 1
  const L = labelCol(w)
  const x0 = L + 6, x1 = w - 74
  const gap = (h - FS - 14) / rows.length
  const bh = Math.min(26, gap * 0.6)
  let s = ''
  rows.forEach((r, i) => {
    const y = 8 + i * gap
    s += '<text class="cx-t" x="' + n2(L) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" text-anchor="end" ' +
      'fill="currentColor">' + esc(r.label) + '</text>'
    s += '<rect x="' + n2(x0) + '" y="' + n2(y) + '" width="' + n2(((x1 - x0) * r.v) / max) + '" height="' + n2(bh) +
      '" fill="' + r.c + '"/>'
    s += '<text class="cx-t" x="' + n2(x1 + 5) + '" y="' + n2(y + bh * 0.5 + FS * 0.35) + '" fill="currentColor">' +
      esc(fmt.t(r.v)) + '</text>'
  })
  const delta = now.co2_t - base.co2_t
  s += '<text class="cx-t" x="' + n2(x0) + '" y="' + n2(h - 6) + '" fill="currentColor" opacity="0.82">' +
    esc(t('cmp.vsBaseline') + ': ' + (delta > 0 ? '+' : '') + fmt.t(delta)) + '</text>'
  return s
}

/* ===========================================================================
   The one entry point every variant calls.
   `st` = { view, period, carrier, opts, uid }
   =========================================================================== */
const DRAW = {
  profile: drawProfile, totals: drawTotals, ldc: drawLdc, sankey: drawSankey,
  battery: drawBattery, balance: drawBalance, appliances: drawAppliances,
  gto: drawGto, simultaneity: drawSimultaneity,
  costbars: drawCostBars, costdonut: drawCostDonut, co2: drawCo2,
}

/**
 * `width` is the MEASURED pixel width of the box the chart goes in. Height follows the chart's own
 * aspect, floored so a very narrow card still has a readable picture rather than a stripe.
 */
export function chartSvg(def, st, width) {
  const w = Math.max(240, Math.round(width || 400))
  const h = Math.max(150, Math.round(w * (def.aspect || 0.62)))
  const state = Object.assign({ chart: def.id, uid: def.id + '-' + (st.uid || '0') }, st)
  const fn = DRAW[def.draw]
  return svg(w, h, fn ? fn(w, h, state) : '', t('chart.' + def.id))
}

/** Legend rows: name, swatch, value. Built here so every variant shows the same numbers. */
export function legendOf(def, st) {
  const m = metrics(st.period || 'year', st.opts)
  switch (def.draw) {
    case 'profile': return [
      { label: t('ser.import'), c: 'var(--lux-flow-import-power)', v: fmt.MWh(m.imported_MWh) },
      { label: t('ser.export'), c: 'var(--lux-flow-own)', v: fmt.MWh(m.exported_MWh) },
      // The contract is a DASHED LINE on the chart, so its legend mark is a dashed rule, not a
      // filled square. That is not decoration: in the dark theme --lux-flow-import-power (#f04438)
      // and --dv-cap (#cc3311) sit at ΔE 13.3, well under the ΔE 20 this house works to. Two marks
      // of different SHAPE stay tellable apart at any ΔE — and the collision itself is written down
      // in NUMBERS.md, because it is the app's own palette and it is still live there.
      { label: t('ser.contract'), c: 'var(--dv-cap)', v: fmt.kW(st.opts.contract_kW), mark: 'dash' },
    ]
    case 'totals': return [
      { label: t('ser.demand'), c: 'var(--dv-base)', v: fmt.MWh(m.consumption_MWh * 0.62) },
      { label: t('ser.ev'), c: 'var(--dv-ev)', v: fmt.MWh(m.consumption_MWh * 0.26) },
      { label: t('ser.heatpump'), c: 'var(--dv-hp)', v: fmt.MWh(m.consumption_MWh * 0.12) },
      { label: t('ser.pv'), c: 'var(--dv-pv)', v: fmt.MWh(m.production_MWh) },
    ]
    case 'ldc': return [
      { label: t('chart.netbelasting'), c: 'var(--lux-netload-curve)', v: fmt.kW(m.peakImport_kW) },
      { label: t('cap.over'), c: 'var(--dv-load-over)', v: fmt.h(m.overContract_h), mark: 'hatch' },
    ]
    case 'sankey': return [
      { label: t('ser.import'), c: 'var(--lux-flow-import-power)', v: fmt.MWh(m.imported_MWh) },
      { label: t('ser.pv'), c: 'var(--dv-pv)', v: fmt.MWh(m.production_MWh) },
    ]
    case 'battery': return [{ label: t('ser.battery'), c: 'var(--dv-batt)', v: fmt.kWh(st.opts.battery_kWh || 0) }]
    case 'appliances': return [
      { label: t('ser.demand'), c: 'var(--dv-base)', v: '' },
      { label: t('ser.ev'), c: 'var(--dv-ev)', v: '' },
      { label: t('ser.heatpump'), c: 'var(--dv-hp)', v: '' },
    ]
    case 'gto': return [
      { label: t('ser.contract'), c: 'var(--dv-cap)', v: fmt.kW(st.opts.contract_kW) },
      { label: t('ser.physical'), c: 'var(--lux-cost-physical)', v: fmt.kW(1250) },
    ]
    case 'simultaneity': return [{ label: t('chart.gelijktijdigheid'), c: 'var(--dv-net)', v: '', filler: true }]
    case 'balance': return [
      { label: t('ser.selfUsed'), c: 'var(--dv-pv)', v: fmt.MWh(m.selfConsumed_MWh) },
      { label: t('ser.import'), c: 'var(--lux-flow-import-power)', v: fmt.MWh(m.imported_MWh) },
      { label: t('ser.export'), c: 'var(--lux-flow-own)', v: fmt.MWh(m.exported_MWh) },
    ]
    case 'costbars': return costRows(def.id, st).map((r) => ({ label: r.label, c: r.c, v: fmt.eur(r.v), filler: true }))
    case 'costdonut': return [{ label: t('kpi.totalCost'), c: 'var(--lux-cost-energy)', v: fmt.eur(m.cost_eur), filler: true }]
    case 'co2': return [{ label: t('kpi.co2'), c: 'var(--lux-series-co2)', v: fmt.t(m.co2_t), filler: true }]
    default: return []
  }
}

/** The key figures under a chart — only the ones the picture itself cannot say. */
export function kpisOf(def, st) {
  const m = metrics(st.period || 'year', st.opts)
  const all = {
    imported: { k: 'kpi.imported', v: fmt.MWh(m.imported_MWh) },
    exported: { k: 'kpi.exported', v: fmt.MWh(m.exported_MWh) },
    peakImport: { k: 'kpi.peakImport', v: fmt.kW(m.peakImport_kW) },
    peakExport: { k: 'kpi.peakExport', v: fmt.kW(m.peakExport_kW) },
    consumption: { k: 'kpi.consumption', v: fmt.MWh(m.consumption_MWh) },
    production: { k: 'kpi.production', v: fmt.MWh(m.production_MWh) },
    selfConsumption: { k: 'kpi.selfConsumption', v: fmt.MWh(m.selfConsumed_MWh) },
    selfSufficiency: { k: 'kpi.selfSufficiency', v: fmt.pct(m.selfSufficiency_pct) },
    overContract: { k: 'kpi.overContract', v: fmt.h(m.overContract_h) },
    co2: { k: 'kpi.co2', v: fmt.t(m.co2_t), filler: true },
    totalCost: { k: 'kpi.totalCost', v: fmt.eur(m.cost_eur), filler: true },
  }
  return (def.kpis || []).map((id) => all[id]).filter(Boolean)
}

export { COMPANY }
