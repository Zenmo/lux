/* ===========================================================================
   Shared atoms. Every variant builds from these, then restyles them under its
   own [data-var="…"] scope.

   WHY SHARE AT ALL, in a study whose point is difference. Because the atoms
   are not what is being decided. Whether a slider has its number on the right
   or under it is not an answer to "how should the Bedrijfsportaal work"; where
   the sliders LIVE, how many charts you can see at once and what happens when
   you change something are. Sharing the atoms keeps the variants comparable
   and stops three rounds of accidental slider redesign from drowning the three
   deliberate layout arguments.

   RULES THESE ATOMS ALREADY OBEY, so a variant cannot break them by accident:
     • every user-visible string comes from i18n.js
     • a blocked control renders DISABLED WITH ITS REASON, never hidden
     • colour is never the only carrier: state also changes shape, weight or
       words
     • hit targets ≥ 24 px, text ≥ 12 px, focus outline never removed
     • an icon-only control always carries an aria-label and a text tooltip
   =========================================================================== */

import { t, tf } from './i18n.js'
import { COMPANY, OWNED, controlById, chartById, CHARTS, MODES, PERIODS, CARRIERS, PRESETS, COVERAGE, fmt }
  from './model.js'
import { chartSvg, legendOf, kpisOf } from './draw.js'
import { S, setValue, setValueQuiet, commitValues, cardOf, cardSet, addChart, removeChart, moveChart,
  opts, compute, dismissError } from './state.js'

/* ── tiny DOM helper ─────────────────────────────────────────────────────── */
export function el(tag, attrs, kids) {
  const parts = tag.split('.')
  const node = document.createElement(parts[0] || 'div')
  if (parts.length > 1) node.className = parts.slice(1).join(' ')
  if (attrs) {
    for (const k of Object.keys(attrs)) {
      const v = attrs[k]
      if (v == null || v === false) continue
      if (k === 'text') node.textContent = v
      else if (k === 'html') node.innerHTML = v
      else if (k === 'class') node.className = node.className ? node.className + ' ' + v : v
      else if (k.startsWith('on') && typeof v === 'function') node.addEventListener(k.slice(2), v)
      else node.setAttribute(k, v === true ? '' : String(v))
    }
  }
  for (const kid of [].concat(kids || [])) {
    if (kid == null || kid === false) continue
    node.appendChild(typeof kid === 'string' ? document.createTextNode(kid) : kid)
  }
  return node
}

/* ── icons — one path each, currentColor only ────────────────────────────── */
const PATHS = {
  bolt: 'M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z',
  flame: 'M12 2c1.4 3.6.2 5.6-1.3 7.2-1.7 1.9-3.7 3.6-3.7 6.4A5 5 0 0 0 12 21a5 5 0 0 0 5-5.4c0-2-1-3.4-2.2-4.8.2 1.3-.3 2.3-1.2 2.7.6-2.6-.4-5.7-1.6-7.5Z',
  truck: 'M3 6h10v8H3V6Zm10 3h4l3 3v2h-7V9ZM6.5 18.5a1.6 1.6 0 1 0 0-3.2 1.6 1.6 0 0 0 0 3.2Zm10 0a1.6 1.6 0 1 0 0-3.2 1.6 1.6 0 0 0 0 3.2Z',
  plug: 'M8 2v6H6v3a6 6 0 0 0 5 5.9V22h2v-5.1A6 6 0 0 0 18 11V8h-2V2h-2v6h-4V2H8Z',
  plus: 'M11 5h2v6h6v2h-6v6h-2v-6H5v-2h6V5Z',
  minus: 'M5 11h14v2H5z',
  close: 'M6.4 5 12 10.6 17.6 5 19 6.4 13.4 12 19 17.6 17.6 19 12 13.4 6.4 19 5 17.6 10.6 12 5 6.4 6.4 5Z',
  left: 'M14.5 5 8 12l6.5 7 1.4-1.4L10.8 12l5.1-5.6L14.5 5Z',
  right: 'M9.5 5 8.1 6.4l5.1 5.6-5.1 5.6L9.5 19 16 12 9.5 5Z',
  down: 'M12 15.5 5.5 8.7 6.9 7.3 12 12.6l5.1-5.3 1.4 1.4L12 15.5Z',
  info: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm-1 5h2v2h-2V7Zm0 4h2v6h-2v-6Z',
  search: 'M10.5 3a7.5 7.5 0 1 1-4.6 13.4l-3.2 3.2-1.4-1.4 3.2-3.2A7.5 7.5 0 0 1 10.5 3Zm0 2a5.5 5.5 0 1 0 0 11 5.5 5.5 0 0 0 0-11Z',
  euro: 'M16 8.4a4.6 4.6 0 1 0 0 7.2M6.9 11.1h6.4M6.9 13.4h6.4',
  leaf: 'M3.6 3.6c7.6.4 13.4 6.2 13.8 13.8C9.8 17 4 11.2 3.6 3.6Z',
  wide: 'M3 6h18v12H3V6Zm7 0v12',
  narrow: 'M3 6h9v12H3V6Zm11 0h7v12h-7V6Z',
  play: 'M8 5.5 18 12 8 18.5v-13Z',
  pause: 'M8 5h3v14H8V5Zm5 0h3v14h-3V5Z',
  compare: 'M4 4h7v16H4V4Zm9 0h7v16h-7V4Z',
  pin: 'M9 2h6l-1 6 4 4v2h-5v6l-1 2-1-2v-6H6v-2l4-4L9 2Z',
  expand: 'M4 4h6v2H6v4H4V4Zm10 0h6v6h-2V6h-4V4ZM4 14h2v4h4v2H4v-6Zm14 0h2v6h-6v-2h4v-4Z',
}
export function icon(name, size) {
  const s = size || 16
  const stroked = name === 'euro' || name === 'wide' || name === 'narrow'
  return el('svg', {
    viewBox: '0 0 24 24', width: s, height: s, 'aria-hidden': 'true', focusable: 'false',
    fill: stroked ? 'none' : 'currentColor', stroke: stroked ? 'currentColor' : 'none',
    'stroke-width': stroked ? 1.7 : 0, 'stroke-linecap': 'round',
    html: name === 'euro'
      ? '<circle cx="12" cy="12" r="9" stroke-width="1.3"/><path d="' + PATHS.euro + '"/>'
      : name === 'leaf'
        ? '<path d="' + PATHS.leaf + '"/><path d="M16.6 16.6 20.3 20.3" fill="none" stroke="currentColor" stroke-width="1.5"/>'
        : '<path d="' + PATHS[name] + '"/>',
  })
}

/** An icon-only button: always an aria-label and a real tooltip, never `title`. */
export function iconButton(name, label, onclick, extra) {
  const b = el('button.w-ib', Object.assign({
    type: 'button', 'aria-label': label, onclick,
  }, extra || {}), [icon(name, 15)])
  tip(b, label)
  return b
}

/**
 * A text button, in the app's own recipe (.lux-btn from lux-components.css).
 * `kind` is one of the house's three: 'primary' (accent fill), 'secondary'
 * (bordered) and 'ghost'. There is no fourth, because the rails have no fourth.
 */
export function button(label, kind, o) {
  const cfg = o || {}
  const cls = 'lux-btn lux-btn--' + (kind || 'secondary') + (cfg.small ? ' lux-btn--sm' : '')
  return el('button', Object.assign({ type: 'button', class: cls, onclick: cfg.onclick }, cfg.attrs || {}),
    [cfg.icon ? icon(cfg.icon, 14) : null, el('span', { text: label })])
}

/**
 * The ⓘ, in the app's own recipe: a 22 px ring with an italic serif i
 * (.lux-info). NOT an svg glyph — this mark appears on every slider row in the
 * left rail and beside every chart title in the right one, and it is one of the
 * few things a returning user recognises instantly.
 */
export function infoButton(label, onclick) {
  const b = el('button.lux-info', {
    type: 'button', 'aria-label': label, 'aria-expanded': 'false', onclick, text: 'i',
  })
  tip(b, label)
  return b
}

/**
 * `aria-expanded` on a disclosure button MUST move, or it is a lie — and a lie that costs.
 * The first cut set it to "false" and never changed it, so the reachability walk (which opens
 * everything still reporting itself closed) clicked the same ⓘ forty times in a row and hung
 * the page. popover() now flips it on the anchor and puts it back on close, which also makes
 * the app's own .lux-info[aria-expanded="true"] rule do its job.
 */
function markExpanded(anchor, on) {
  if (anchor && anchor.hasAttribute('aria-expanded')) {
    anchor.setAttribute('aria-expanded', on ? 'true' : 'false')
  }
}

/* ── tooltip ─────────────────────────────────────────────────────────────── */
let tipNode = null
export function tip(node, text) {
  const show = () => {
    if (!tipNode) { tipNode = el('div.w-tip', { role: 'tooltip' }); document.body.appendChild(tipNode) }
    tipNode.textContent = text
    const r = node.getBoundingClientRect()
    tipNode.style.left = Math.max(6, Math.min(window.innerWidth - 6, r.left + r.width / 2)) + 'px'
    tipNode.style.top = (r.top - 6) + 'px'
    tipNode.setAttribute('data-on', '')
  }
  const hide = () => { if (tipNode) tipNode.removeAttribute('data-on') }
  node.addEventListener('pointerenter', show)
  node.addEventListener('pointerleave', hide)
  node.addEventListener('focus', show)
  node.addEventListener('blur', hide)
}

/* ── segmented control: the app's one choice-list shape ──────────────────── */
/**
 * The choice list, in the app's own recipe (.lux-seg). The chosen option takes
 * --lux-accent-fill / --lux-on-accent and weight 800 — the same treatment
 * .rc-opt[aria-selected] wears in the right rail — instead of the white card
 * this lab used before. Note the buttons' 4px 0 4px 4px corner comes from
 * lux-components.css: the house shape has a square top-right corner, and every
 * --lux-radius-* token is a four-value shorthand that carries it.
 */
export function segmented(options, value, onselect, o) {
  const cfg = o || {}
  const wrap = el('div.lux-seg', { role: 'tablist', 'aria-label': cfg.ariaLabel || '' })
  options.forEach((opt) => {
    const on = opt.value === value
    const b = el('button', {
      type: 'button', role: 'tab', 'aria-selected': on ? 'true' : 'false',
      class: on ? 'is-active' : null,
      tabindex: on ? '0' : '-1', disabled: opt.disabled,
      onclick: () => !opt.disabled && onselect(opt.value),
    }, [opt.icon ? icon(opt.icon, 13) : null, el('span', { text: opt.label })])
    if (opt.disabled && opt.reason) tip(b, opt.reason)
    wrap.appendChild(b)
  })
  roving(wrap)
  return wrap
}

/** Arrow keys move within a row; Home/End jump. Applied to every row-shaped group. */
export function roving(container) {
  container.addEventListener('keydown', (e) => {
    if (!['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown', 'Home', 'End'].includes(e.key)) return
    const items = [...container.querySelectorAll('button:not([disabled])')]
    const i = items.indexOf(document.activeElement)
    if (i < 0) return
    e.preventDefault()
    const j = e.key === 'Home' ? 0 : e.key === 'End' ? items.length - 1
      : e.key === 'ArrowLeft' || e.key === 'ArrowUp' ? (i - 1 + items.length) % items.length
        : (i + 1) % items.length
    items[j].focus()
  })
}

/* ===========================================================================
   CONTROLS — one renderer per kind, and one row wrapper that carries honesty.
   =========================================================================== */

/** The badge a blocked control wears. Words, not just a grey. */
function blockedBadge(reason) {
  const b = el('span.w-blocked', { tabindex: '0', role: 'note' }, [
    icon('info', 11), el('span', { text: t('honest.blocked') }),
  ])
  tip(b, reason)
  return b
}

export function controlRow(id, o) {
  const c = controlById(id)
  if (!c) return el('div', { text: '[' + id + ']' })
  const cfg = o || {}
  const disabled = !c.served || cfg.disabled || S.busy
  // `data-control` is the source control id, so a reader (or the reachability check in
  // NUMBERS.md) can ask the running page which of the original's 43 it can actually get to.
  const row = el('div.w-row', {
    'data-control': c.id, 'data-kind': c.kind, 'data-blocked': !c.served || null,
  })
  const body =
    c.kind === 'slider' ? sliderCtl(c, disabled)
      : c.kind === 'checkbox' ? checkboxCtl(c, disabled)
        : c.kind === 'radio' ? radioCtl(c, disabled)
          : c.kind === 'combo' ? comboCtl(c, disabled)
            : c.kind === 'editbox' ? editboxCtl(c, disabled)
              : buttonCtl(c, disabled, cfg)
  row.appendChild(body)
  if (!c.served) row.appendChild(blockedBadge(c.reason))
  return row
}

function sliderCtl(c, disabled) {
  const v = S.values[c.id]
  const wrap = el('div.w-sl')
  const id = 'sl-' + c.id
  const out = el('output.w-sl__v', { for: id, text: fmt.n(v) + (c.unit === '%' ? ' %' : ' ' + (c.unit || '')) })
  const head = el('div.w-sl__h', null, [
    el('label.w-sl__l', { for: id, text: t('c.' + c.id) }),
    out,
  ])
  const show = (nv) => { out.textContent = fmt.n(nv) + (c.unit === '%' ? ' %' : ' ' + (c.unit || '')) }
  const input = el('input.w-sl__i', {
    id, type: 'range', min: c.min, max: c.max, step: c.step, value: v, disabled,
    'aria-describedby': c.boundsSource ? id + '-src' : null,
    // Drag updates the store and the number quietly (see setValueQuiet); the release repaints.
    oninput: (e) => { const nv = Number(e.target.value); show(nv); setValueQuiet(c.id, nv) },
    onchange: (e) => { show(Number(e.target.value)); commitValues() },
  })
  wrap.append(head, input)
  // The range is stated, so a slider that can only move a little says why.
  wrap.appendChild(el('div.w-sl__r', null, [
    el('span', { text: fmt.n(c.min) }),
    c.boundsSource ? el('span.w-sl__src', { id: id + '-src', text: c.boundsSource }) : null,
    el('span', { text: fmt.n(c.max) }),
  ]))
  return wrap
}

/**
 * The whole ROW is the <label>, so the hit target is the row and not the 18 px glyph.
 * WCAG 2.2's 24 px target rule is met through its spacing exception: the rows are 28 px apart
 * and nothing else sits within that. See NUMBERS.md, which measures it.
 */
function checkboxCtl(c, disabled) {
  const id = 'cb-' + c.id
  const input = el('input', {
    id, type: 'checkbox', checked: !!S.values[c.id], disabled,
    onchange: (e) => setValue(c.id, e.target.checked),
  })
  return el('label.w-cb', { for: id }, [input, el('span', { text: t('c.' + c.id) })])
}

function radioCtl(c, disabled) {
  const wrap = el('fieldset.w-rb', { disabled: disabled || null })
  wrap.appendChild(el('legend', { text: t('c.' + c.id) }))
  const group = el('div.w-rb__g', { role: 'radiogroup', 'aria-label': t('c.' + c.id) })
  c.optionKeys.forEach((k, i) => {
    const off = (c.disabledOptions || []).includes(i)
    const id = 'rb-' + c.id + '-' + i
    const input = el('input', {
      id, type: 'radio', name: c.id, checked: S.values[c.id] === i, disabled: disabled || off,
      onchange: () => setValue(c.id, i),
    })
    const label = el('span', { text: t(k) })
    const line = el('label.w-rb__o', { for: id, 'data-off': off || null }, [input, label])
    if (off && c.optionReason) {
      const why = el('span.w-blocked', { tabindex: '0' }, [icon('info', 11), el('span', { text: t('honest.blocked') })])
      tip(why, c.optionReason)
      line.appendChild(why)
    }
    group.appendChild(line)
  })
  wrap.appendChild(group)
  return wrap
}

function comboCtl(c, disabled) {
  const id = 'cbx-' + c.id
  const sel = el('select.lux-input', {
    id, disabled,
    onchange: (e) => setValue(c.id, Number(e.target.value)),
  }, c.options.map((o, i) => el('option', { value: i, selected: S.values[c.id] === i, text: o })))
  return el('div.w-combo', null, [el('label', { for: id, text: t('c.' + c.id) }), sel])
}

function editboxCtl(c, disabled) {
  const id = 'eb-' + c.id
  return el('div.w-eb', null, [
    el('label', { for: id, text: t('c.' + c.id) }),
    el('input.lux-input', {
      id, type: 'number', value: S.values[c.id], disabled, inputmode: 'numeric',
      onchange: (e) => setValue(c.id, Number(e.target.value)),
    }),
    el('span.w-eb__u', { text: c.unit }),
  ])
}

function buttonCtl(c, disabled, cfg) {
  const b = button(t('c.' + c.id), cfg.variant || 'secondary',
    { icon: cfg.icon, small: true, onclick: cfg.onclick || (() => {}) })
  if (disabled) b.disabled = true
  return b
}

/* ===========================================================================
   THE CONNECTION CAPACITY TABLE — gr_TableConnectionCapacity + gr_table_nfato.
   Three rows, two columns, and the NFATO row signed and coloured AND worded.
   =========================================================================== */
export function capacityTable() {
  const gc = OWNED.find((c) => c.id === S.gc) || OWNED[0]
  const del = S.values.sl_GCCapacityCompany
  const fee = S.values.sl_GCCapacityCompany_Feedin
  const nf = COMPANY.nfato
  const table = el('table.w-cap', { 'aria-label': t('cap.title') })
  table.appendChild(el('thead', null, [el('tr', null, [
    el('th', { scope: 'col', text: t('cap.col.kind') }),
    el('th', { scope: 'col', class: 'num', text: t('cap.col.delivery') }),
    el('th', { scope: 'col', class: 'num', text: t('cap.col.feedin') }),
  ])]))
  const body = el('tbody')
  const row = (label, a, b, cls) => el('tr', { class: cls || null }, [
    el('th', { scope: 'row', text: label }),
    el('td', { class: 'num', text: a }),
    el('td', { class: 'num', text: b }),
  ])
  body.appendChild(row(t('cap.row.physical'), fmt.kW(gc.physical_kW), fmt.kW(gc.physical_kW)))
  body.appendChild(row(t('cap.row.contracted'), fmt.kW(del), fmt.kW(fee)))
  if (nf.active) {
    const r = row(t('cap.row.nfato'),
      fmt.signed(nf.delivery_kW, 'kW'), fmt.signed(nf.feedin_kW, 'kW'), 'w-cap__nfato')
    r.querySelectorAll('td').forEach((td, i) => {
      const v = i === 0 ? nf.delivery_kW : nf.feedin_kW
      td.setAttribute('data-sign', v > 0 ? 'up' : v < 0 ? 'down' : 'flat')
    })
    const why = el('span.w-cap__why', { tabindex: '0' }, [icon('info', 12)])
    tip(why, t('cap.nfato.explain'))
    r.querySelector('th').appendChild(why)
    body.appendChild(r)
  } else {
    body.appendChild(row(t('cap.row.nfato'), t('cap.nfato.none'), '—', 'w-cap__nfato'))
  }
  table.appendChild(body)
  return table
}

/* ===========================================================================
   THE CHART CARD — one picture with everything it needs to be read alone.
   The card is the unit the board adds and removes, so it carries its own
   view/period selector: two cards on one board may show different windows,
   which is the whole point of putting them side by side.
   =========================================================================== */
export function chartCard(chartId, o) {
  const cfg = o || {}
  const def = chartById(chartId)
  const cs = cardOf(chartId)
  const uid = cfg.uid || chartId
  const st = {
    view: cfg.view || cs.view, period: cfg.period || cs.period, carrier: cs.carrier,
    opts: cfg.opts || opts(), uid,
  }
  const card = el('article.w-card', {
    'data-chart': chartId, 'data-size': cs.size, 'aria-label': t('chart.' + chartId),
  })

  // ── head: the mode's mark in its accent chip, the title in the display face, then the tools.
  //    This is .rc-head / .rc-headmark / .rc-title out of the right rail, unchanged.
  const mode = MODES.find((m) => m.id === def.mode) || MODES[0]
  const info = infoButton(t('info.open'), (e) => popover(e.currentTarget, t('note.' + chartId)))
  const tools = el('div.w-card__tools')
  for (const extra of cfg.extraTools || []) tools.appendChild(extra)
  if (cfg.removable !== false) {
    tools.append(
      iconButton('left', t('board.moveLeft'), () => moveChart(chartId, -1)),
      iconButton('right', t('board.moveRight'), () => moveChart(chartId, 1)),
      iconButton(cs.size > 1 ? 'narrow' : 'wide', cs.size > 1 ? t('board.narrower') : t('board.wider'),
        () => cardSet(chartId, { size: cs.size > 1 ? 1 : 2 })),
      iconButton('close', t('board.remove'), () => removeChart(chartId)),
    )
  }
  card.appendChild(el('header.w-card__h', null, [
    el('span.w-card__mark', null, [icon(mode.icon, 15)]),
    el('h3.w-card__t', { text: cfg.title || t('chart.' + chartId) }),
    info, tools,
  ]))

  // ── the card's own selectors, only the ones this chart actually has
  const sel = el('div.w-card__sel')
  if (cfg.selectors === false) { /* a compare cell follows its row, not itself */ } else {
  if (def.views) {
    sel.appendChild(segmented(def.views.map((v) => ({ value: v.id, label: t(v.labelKey) })), cs.view,
      (v) => cardSet(chartId, { view: v }), { ariaLabel: t('a11y.chartTabs') }))
  }
  if (def.periods) {
    sel.appendChild(segmented(PERIODS.map((p) => ({ value: p.id, label: t(p.labelKey) })), cs.period,
      (p) => cardSet(chartId, { period: p }), { ariaLabel: t('period.year') }))
  }
  if (def.carriers) {
    sel.appendChild(segmented(CARRIERS.map((c) => ({ value: c.id, label: t(c.labelKey) })), cs.carrier,
      (c) => cardSet(chartId, { carrier: c }), { ariaLabel: t('carrier.electricity') }))
  }
  }
  if (sel.childNodes.length) card.appendChild(sel)

  // ── the picture. Left EMPTY here on purpose: it can only be drawn once the card is in the
  //    document and has a real width (see draw.js's viewBox note). paintFigures() fills it.
  card.appendChild(figure(def, st))

  // ── the legend, with values. Never colour alone: name and number too.
  const legend = legendOf(def, st)
  if (legend.length) {
    // The swatch takes the SHAPE of the mark it stands for — a filled square for an area, a dashed
    // rule for a limit line, a hatched block for the over-limit region. Shape carries the identity
    // where colour cannot: two reds that measure ΔE 13 apart in the dark theme are still two
    // obviously different marks once one of them is a dashed line.
    card.appendChild(el('ul.w-legend', null, legend.map((l) => el('li.w-legend__i', null, [
      el('span.w-legend__s', { 'data-mark': l.mark || 'fill', style: '--sw:' + l.c }),
      el('span.w-legend__n', { text: l.label }),
      el('span.w-legend__v', { text: l.v }),
      l.filler ? fillerMark() : null,
    ]))))
  }

  // ── key figures, only where the picture cannot say it. The right rail's own row shape:
  //    label left in --lux-text-muted, value right in weight 800 and tabular figures, on a
  //    hairline that stops before the last pair.
  const kpis = kpisOf(def, st)
  if (S.showKpis && kpis.length) {
    const box = el('div.w-kpis')
    box.appendChild(el('h4.w-kpis__h', { text: t('kpi.title') }))
    kpis.forEach((k) => box.appendChild(el('div.w-kpi', null, [
      el('span.w-kpi__l', { text: t(k.k) }),
      el('span.w-kpi__v', null, [el('span', { text: k.v }), k.filler ? fillerMark() : null]),
    ])))
    card.appendChild(box)
  }
  if (S.dirty) card.appendChild(el('p.w-card__stale', { text: t('run.stale') }))
  return card
}

/**
 * A chart box that draws itself once it knows how wide it is.
 *
 * The box is returned empty and carries its own render function. paintFigures() — called by the
 * shell after every repaint and on every resize — measures it and calls that function. This is the
 * same problem ChartPanel.svelte already solves in the app with a setTimeout poll, and for the same
 * reason: ResizeObserver and requestAnimationFrame are not dependable in every preview surface.
 */
export function figure(def, st) {
  const box = el('div.w-card__fig', { 'data-fig': st.uid || def.id })
  box.__render = (w) => { box.innerHTML = chartSvg(def, st, w) }
  return box
}

/** Draw every figure inside `scope` at its measured width. Idempotent; safe to call often. */
export function paintFigures(scope) {
  const boxes = (scope || document).querySelectorAll('[data-fig]')
  for (const box of boxes) {
    if (typeof box.__render !== 'function') continue
    const w = box.clientWidth || box.parentElement?.clientWidth || 0
    if (w < 40) continue                    // not laid out yet — the next pass will get it
    if (box.__w === w && box.firstChild) continue
    box.__w = w
    box.__render(w)
  }
}

/** The `*` every invented number wears, with the sentence behind it. */
export function fillerMark() {
  const m = el('abbr.w-filler', { tabindex: '0', text: '*' })
  tip(m, t('honest.filler'))
  return m
}

/* ── popover ─────────────────────────────────────────────────────────────── */
let openPop = null
let popAnchor = null
export function popover(anchor, text, node) {
  closePopover()
  const p = el('div.w-pop', { role: 'dialog' }, [
    node || el('p', { text }),
    el('button.w-pop__x', { type: 'button', 'aria-label': t('lab.notes.close'), onclick: closePopover }, [icon('close', 14)]),
  ])
  document.body.appendChild(p)
  const r = anchor.getBoundingClientRect()
  const w = p.offsetWidth
  p.style.left = Math.max(8, Math.min(window.innerWidth - w - 8, r.left)) + 'px'
  p.style.top = (r.bottom + 6) + 'px'
  openPop = p
  popAnchor = anchor
  markExpanded(anchor, true)
  setTimeout(() => document.addEventListener('pointerdown', outside), 0)
  document.addEventListener('keydown', onEsc)
  return p
}
function outside(e) { if (openPop && !openPop.contains(e.target)) closePopover() }
function onEsc(e) { if (e.key === 'Escape') closePopover() }
export function closePopover() {
  if (!openPop) return
  openPop.remove(); openPop = null
  markExpanded(popAnchor, false); popAnchor = null
  document.removeEventListener('pointerdown', outside)
  document.removeEventListener('keydown', onEsc)
}

/* ===========================================================================
   THE CHART PICKER — "add a chart", with search, grouped by mode.
   The reachability rule: the picker may only offer what the board can draw,
   and it hides what is already on the board rather than offering a no-op.
   =========================================================================== */
export function chartPicker(onpick) {
  const box = el('div.w-pick')
  const q = el('input.lux-input', { type: 'search', placeholder: t('search.placeholder'), 'aria-label': t('search.placeholder') })
  const list = el('div.w-pick__l')
  const paint = () => {
    list.textContent = ''
    const term = q.value.trim().toLowerCase()
    let any = false
    MODES.forEach((m) => {
      const rows = CHARTS.filter((c) => c.mode === m.id)
        .filter((c) => !S.board.includes(c.id))
        .filter((c) => !term || t('chart.' + c.id).toLowerCase().includes(term) || t('note.' + c.id).toLowerCase().includes(term))
      if (!rows.length) return
      any = true
      list.appendChild(el('h4.w-pick__m', null, [icon(m.icon, 13), el('span', { text: t(m.labelKey) })]))
      rows.forEach((c) => list.appendChild(el('button.w-pick__i', {
        type: 'button', onclick: () => { addChart(c.id); onpick && onpick(c.id) },
      }, [
        icon('plus', 13),
        el('span.w-pick__n', { text: t('chart.' + c.id) }),
        el('span.w-pick__d', { text: t('note.' + c.id) }),
        c.inPortal ? null : el('span.w-pick__new', { text: '+' }),
      ])))
    })
    if (!any) list.appendChild(el('p.w-pick__none', { text: S.board.length === CHARTS.length ? t('board.full') : t('search.none') }))
  }
  q.addEventListener('input', paint)
  paint()
  box.append(q, list)
  setTimeout(() => q.focus(), 30)
  return box
}

/** The four ready-made boards. One click to a whole working set. */
export function presetRow(onset) {
  return el('div.w-presets', null, PRESETS.map((p) =>
    button(t(p.labelKey), 'ghost', { small: true, onclick: () => onset(p.charts) })))
}

/* ===========================================================================
   THE COMPUTE BAR — nothing computes by itself, and stale results say so.
   =========================================================================== */
export function runBar() {
  const bar = el('div.w-run', { 'data-state': S.busy ? 'busy' : S.dirty ? 'stale' : 'fresh', role: 'status' })
  bar.appendChild(el('span.w-run__msg', {
    text: S.busy ? t('run.busy') : S.dirty ? tf('run.changes', { n: S.pendingChanges }) : t('run.fresh'),
  }))
  // This button IS gr_simulateYearToCalculateKPIs. Tagged as such so the reachability check can
  // see it: a control that is present as an affordance but not as a row is still present.
  const go = button(t('run.button'), 'primary', { icon: 'play', small: true, onclick: compute,
    attrs: { 'data-control': 'gr_simulateYearToCalculateKPIs' } })
  go.disabled = S.busy || !S.dirty
  bar.appendChild(go)
  return bar
}

/**
 * gr_errorScreen — the engine refused something, and the only way on is button_errorOK.
 * Returns null when there is nothing to say, so a variant can append it unconditionally.
 */
export function errorDialog() {
  if (!S.error) return null
  return el('div.w-err', { role: 'alertdialog', 'aria-modal': 'true', 'aria-label': t('err.title') }, [
    el('div.w-err__box', null, [
      el('h2.w-err__t', { text: t('err.title') }),
      el('p.w-err__m', { text: t(S.error) }),
      el('div.w-err__f', null, [
        button(t('c.button_errorOK'), 'primary',
          { onclick: dismissError, attrs: { 'data-control': 'button_errorOK' } }),
      ]),
    ]),
  ])
}

/** gr_GCisPausedScreenText — pause or activate this connection, labelled from the state it is in. */
export function pauseButton() {
  const on = !!S.values.gr_GCisPausedScreenText
  return button(on ? t('portal.pause') : t('portal.activate'), 'secondary', {
    icon: on ? 'pause' : 'play', small: true,
    onclick: () => setValue('gr_GCisPausedScreenText', on ? 0 : 1),
    attrs: { 'data-control': 'gr_GCisPausedScreenText' },
  })
}

/** The coverage sentence — how many of the original's 43 controls actually work. */
export function coverageNote() {
  return el('p.w-cov', { text: tf('honest.coverage', { live: COVERAGE.live, total: COVERAGE.total }) })
}

/* ===========================================================================
   THE TRIP CONFIGURATOR — the original's 7 x 24 grid, per vehicle class.
   Kept because the inventory says keep it: it is the one control on the whole
   screen with no equivalent anywhere else in the app.
   =========================================================================== */
const DAY_IDS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']
export function tripDialog(type, onclose) {
  const grid = el('div.w-trip__grid', { role: 'grid', 'aria-label': t('grp.tripconfig') })
  const cells = {}
  DAY_IDS.forEach((d) => {
    const on = !!S.values['cb_configureVehicleTrips' + d]
    const rowEl = el('div.w-trip__row', { role: 'row' })
    rowEl.appendChild(el('span.w-trip__day', { role: 'rowheader', text: t('c.cb_configureVehicleTrips' + d).slice(0, 2) }))
    for (let h = 0; h < 24; h++) {
      const away = on && ((h >= 7 && h < 12) || (h >= 13 && h < 17))
      const c = el('button.w-trip__c', {
        type: 'button', role: 'gridcell', 'data-on': away || null, 'data-off': !on || null,
        'aria-label': t('c.cb_configureVehicleTrips' + d) + ' ' + h + ':00',
        'aria-pressed': away ? 'true' : 'false',
        onclick: (e) => {
          const b = e.currentTarget
          const now = b.getAttribute('data-on') != null
          if (now) b.removeAttribute('data-on'); else b.setAttribute('data-on', '')
          b.setAttribute('aria-pressed', now ? 'false' : 'true')
        },
      })
      rowEl.appendChild(c)
      cells[d + h] = c
    }
    grid.appendChild(rowEl)
  })
  const hours = el('div.w-trip__hours', null,
    [el('span.w-trip__day')].concat([...Array(24)].map((_, h) => el('span.w-trip__h', { text: h % 6 === 0 ? String(h) : '' }))))

  return el('div.w-trip', null, [
    el('header.w-trip__h1', null, [
      el('h2', { text: t('grp.tripconfig') + ' — ' + t('veh.' + (type === 'CAR' ? 'cars' : type === 'VAN' ? 'vans' : 'trucks')) }),
      iconButton('close', t('c.button_cancel_configureVehicleTrips'), onclose),
    ]),
    el('div.w-trip__body', null, [
      controlRow('cb_configureVehicleTrips_dailyDistinction'),
      hours, grid,
      el('div.w-trip__days', null, DAY_IDS.map((d) => controlRow('cb_configureVehicleTrips' + d))),
      controlRow('eb_configureVehicleTrips_weeklyDistance_km'),
    ]),
    el('footer.w-trip__f', null, [
      controlRow('button_configureVehicleTrips_reset', { variant: 'quiet' }),
      controlRow('button_cancel_configureVehicleTrips', { variant: 'quiet', onclick: onclose }),
      controlRow('button_confirm_configureVehicleTrips', { variant: 'cta', onclick: onclose }),
    ]),
  ])
}

/* ===========================================================================
   THE MAP BACKDROP — a stand-in, and only a stand-in.
   Variants 2 and 3 both argue that the portal should not throw the map away,
   so both need something map-shaped behind them. It is deliberately QUIET:
   this study is not proposing a map design, and a loud backdrop would make
   every judgement about the portal a judgement about the backdrop instead.
   Colours are the app's own --lux-map-* tokens, washed back so the portal in
   front stays the thing you look at.
   =========================================================================== */
export function mapBackdrop(seed, o) {
  const cfg = o || {}
  let s = seed >>> 0
  const rnd = () => { s = (s * 1103515245 + 12345) & 0x7fffffff; return s / 0x7fffffff }
  // A near-square viewBox: the pane it lands in is often tall and narrow, and `slice` on a wide
  // box would crop away most of it and magnify what is left into a handful of huge blocks.
  const W = 900, H = 760
  const road = [[0, 190], [0, 430], [0, 620]]        // horizontals, as y
  const street = [180, 400, 560, 730]                // verticals, as x
  const parts = []
  // Buildings sit in the blocks between the streets, which is what makes it read as a town
  // rather than as confetti.
  for (let i = 0; i < 900; i++) {
    const x = rnd() * W, y = rnd() * H
    // keep the roadways clear
    if (road.some(([, ry]) => Math.abs(y - ry) < 16) || street.some((sx) => Math.abs(x - sx) < 14)) continue
    const w = 5 + rnd() * 15, h = 4 + rnd() * 11
    const r = rnd()
    parts.push('<rect x="' + x.toFixed(0) + '" y="' + y.toFixed(0) + '" width="' + w.toFixed(0) +
      '" height="' + h.toFixed(0) + '" rx="1.5" fill="var(' +
      (r > 0.72 ? '--lux-map-detailed' : r > 0.24 ? '--lux-map-standard' : '--lux-map-other') + ')"/>')
  }
  const roads =
    '<g stroke="var(--lux-border-strong)" stroke-width="13" fill="none" opacity="0.55">' +
    road.map(([, y]) => '<path d="M0 ' + y + ' H' + W + '"/>').join('') +
    street.map((x) => '<path d="M' + x + ' 0 V' + H + '"/>').join('') + '</g>'
  // The connection this portal is about, marked the way the app marks a selection.
  const here =
    '<rect x="418" y="362" width="46" height="32" rx="2" fill="var(--lux-map-selected)"/>' +
    '<circle cx="441" cy="378" r="30" fill="none" stroke="var(--lux-map-marker)" stroke-width="3"/>'
  return el('div.w-map', { 'aria-hidden': 'true', 'data-dim': cfg.dim ? '' : null,
    html: '<svg viewBox="0 0 ' + W + ' ' + H + '" preserveAspectRatio="xMidYMid slice">' +
      '<rect width="' + W + '" height="' + H + '" fill="var(--lux-surface-2)"/>' +
      '<path d="M0 700 H' + W + ' V' + H + ' H0 Z" fill="var(--lux-map-water)" opacity="0.5"/>' +
      roads + '<g opacity="0.8">' + parts.join('') + '</g>' + here + '</svg>' })
}

/* ── the paused overlay — gr_GCisPausedScreen ────────────────────────────── */
export function pausedNotice() {
  if (S.values.gr_GCisPausedScreenText) return null
  return el('div.w-paused', { role: 'status' }, [
    el('strong', { text: t('portal.paused') }),
    el('p', { text: t('portal.pausedBody') }),
    button(t('portal.activate'), 'primary', { small: true, onclick: () => setValue('gr_GCisPausedScreenText', 1) }),
  ])
}

export { S, opts }
