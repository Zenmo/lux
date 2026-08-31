/* ===========================================================================
   The measuring tape. `window.LAB_MEASURE()` in any variant's console returns
   the numbers NUMBERS.md quotes, so nothing in that file is a claim you have
   to take on trust — you can re-run it and get the same rows.

   Two things it does that a naive check gets wrong:

   1. COLOUR IS READ OFF A CANVAS, not scraped out of the string.
      getComputedStyle returns `color(srgb 0.36 0.35 0.33)` for anything that
      came from a color-mix(), and a number-scrape reads 0.36 as if it were an
      8-bit channel — out by 255×. Painting the value onto a 1×1 canvas and
      reading the pixel back is the only way to get the number the eye sees.
   2. THE BACKGROUND IS THE FIRST OPAQUE ANCESTOR. A contrast figure against
      `rgba(0,0,0,0)` is not a contrast figure.
   =========================================================================== */

const cv = document.createElement('canvas')
cv.width = cv.height = 1
const cx = cv.getContext('2d', { willReadFrequently: true })

function px(css, under) {
  cx.clearRect(0, 0, 1, 1)
  if (under) { cx.fillStyle = under; cx.fillRect(0, 0, 1, 1) }
  cx.fillStyle = css
  cx.fillRect(0, 0, 1, 1)
  const d = cx.getImageData(0, 0, 1, 1).data
  return [d[0], d[1], d[2]]
}
const lin = (c) => { const x = c / 255; return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4) }
const lum = (rgb) => 0.2126 * lin(rgb[0]) + 0.7152 * lin(rgb[1]) + 0.0722 * lin(rgb[2])
export function contrast(a, b) {
  const l1 = lum(a), l2 = lum(b)
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05)
}
/**
 * The colour actually behind a node — COMPOSITED, not "the first non-transparent one".
 *
 * This is the correction that matters most in this codebase. Half the surfaces here are
 * translucent by design (`rgb(0 0 0 / 0.07)` sheens on the petrol band, `--lux-warning-bg` at
 * alpha 0.14 behind the "werkt nog niet" badge). Taking the first non-`rgba(0,0,0,0)` background
 * and measuring against THAT reads a 7 %-alpha black as if it were black, and reports a perfectly
 * legible badge at 1.2:1. So: walk to the root collecting every background, then paint them onto
 * the canvas bottom-up and read the pixel. That is what the eye receives.
 */
function backdrop(node) {
  const stack = []
  let n = node
  while (n && n !== document.documentElement) {
    const c = getComputedStyle(n).backgroundColor
    if (c && c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent') stack.push(c)
    n = n.parentElement
  }
  stack.push(getComputedStyle(document.documentElement).backgroundColor)
  stack.push('#ffffff')   // the canvas the browser itself paints on, so nothing is left transparent
  cx.clearRect(0, 0, 1, 1)
  for (let i = stack.length - 1; i >= 0; i--) { cx.fillStyle = stack[i]; cx.fillRect(0, 0, 1, 1) }
  const d = cx.getImageData(0, 0, 1, 1).data
  return 'rgb(' + d[0] + ',' + d[1] + ',' + d[2] + ')'
}

/** Lab ΔE (CIE76) between two CSS colours over one backdrop — for legend swatches. */
function lab(rgb) {
  const f = (t) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116)
  const [r, g, b] = rgb.map((c) => lin(c))
  const X = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047
  const Y = 0.2126 * r + 0.7152 * g + 0.0722 * b
  const Z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883
  return [116 * f(Y) - 16, 500 * (f(X) - f(Y)), 200 * (f(Y) - f(Z))]
}
function deltaE(a, b) {
  const A = lab(a), B = lab(b)
  return Math.hypot(A[0] - B[0], A[1] - B[1], A[2] - B[2])
}

export function measure() {
  const out = {
    variant: document.querySelector('[data-var]')?.dataset.var ?? '?',
    theme: document.documentElement.getAttribute('data-theme'),
    lang: document.documentElement.getAttribute('lang'),
    viewport: window.innerWidth + '×' + window.innerHeight,
  }

  // ── smallest rendered text, over leaf nodes that actually have words in them
  let minFs = Infinity, minWhere = ''
  for (const n of document.querySelectorAll('.lab-root *')) {
    if (n.children.length || !n.textContent.trim()) continue
    const f = parseFloat(getComputedStyle(n).fontSize)
    if (f && f < minFs) { minFs = f; minWhere = n.className || n.tagName }
  }
  out.minTextPx = minFs === Infinity ? null : minFs
  out.minTextWhere = minWhere

  // ── smallest chart text, in real pixels (the viewBox is drawn at the measured width)
  const svgSizes = [...document.querySelectorAll('.lab-root .cx text')]
    .map((n) => parseFloat(getComputedStyle(n).fontSize))
  out.minChartTextPx = svgSizes.length ? Math.min.apply(null, svgSizes) : null

  // ── smallest hit target. Native checkbox/radio glyphs are reported separately: their
  //    target is the 28 px row (the whole row is a <label>), which WCAG 2.2 accepts under
  //    its spacing exception. Reporting them in one bucket would hide both facts.
  let minHit = Infinity, hitWhere = '', minGlyph = Infinity
  for (const n of document.querySelectorAll('.lab-root button, .lab-root select, .lab-root a, .lab-root input')) {
    const r = n.getBoundingClientRect()
    if (!r.width || !r.height) continue
    const s = Math.min(r.width, r.height)
    const nativeToggle = n.tagName === 'INPUT' && (n.type === 'checkbox' || n.type === 'radio')
    if (nativeToggle) { if (s < minGlyph) minGlyph = s; continue }
    if (s < minHit) { minHit = s; hitWhere = (n.className || n.tagName) + '' }
  }
  out.minHitPx = minHit === Infinity ? null : Math.round(minHit * 10) / 10
  out.minHitWhere = hitWhere
  out.nativeToggleGlyphPx = minGlyph === Infinity ? null : minGlyph
  const rows = [...document.querySelectorAll('.lab-root .w-cb, .lab-root .w-rb__o')]
    .map((n) => n.getBoundingClientRect().height)
  out.toggleRowPx = rows.length ? Math.round(Math.min.apply(null, rows) * 10) / 10 : null

  // ── contrast of every text-bearing leaf against its own backdrop
  let worst = 99, worstWhere = ''
  const fails = []
  for (const n of document.querySelectorAll('.lab-root *')) {
    if (n.children.length || !n.textContent.trim()) continue
    const cs = getComputedStyle(n)
    if (cs.visibility === 'hidden' || cs.display === 'none') continue
    const r = n.getBoundingClientRect()
    if (!r.width || !r.height) continue
    const fs = parseFloat(cs.fontSize)
    const bold = parseInt(cs.fontWeight, 10) >= 700
    const large = fs >= 24 || (fs >= 18.66 && bold)
    // The ink is painted OVER its own backdrop too: --lux-text-faint and friends are opaque here,
    // but a translucent ink would otherwise be measured as if it sat on nothing.
    const bg = backdrop(n)
    const ratio = contrast(px(cs.color, bg), px(bg))
    const need = large ? 3 : 4.5
    if (ratio < worst) { worst = ratio; worstWhere = (n.className || n.tagName) + '' }
    if (ratio < need) {
      fails.push({ where: (n.className || n.tagName) + '', text: n.textContent.trim().slice(0, 34),
        fs, ratio: Math.round(ratio * 100) / 100, need })
    }
  }
  out.worstContrast = Math.round(worst * 100) / 100
  out.worstContrastWhere = worstWhere
  out.contrastFailures = fails

  // ── legend swatches inside one card must stay apart
  let minDe = Infinity, dePair = ''
  for (const card of document.querySelectorAll('.lab-root .w-card')) {
    const sw = [...card.querySelectorAll('.w-legend__s')]
    const bg = backdrop(card)
    for (let i = 0; i < sw.length; i++) {
      for (let j = i + 1; j < sw.length; j++) {
        // Only marks of the SAME SHAPE are held to the ΔE bar: a dashed rule and a filled square
        // are already distinguishable without any colour difference at all.
        if (sw[i].dataset.mark !== sw[j].dataset.mark) continue
        const a = px(getComputedStyle(sw[i]).getPropertyValue('--sw').trim(), bg)
        const b = px(getComputedStyle(sw[j]).getPropertyValue('--sw').trim(), bg)
        const d = deltaE(a, b)
        if (d < minDe) {
          minDe = d
          dePair = (card.dataset.chart || '?') + ': ' +
            (sw[i].nextElementSibling?.textContent || '?') + ' / ' +
            (sw[j].nextElementSibling?.textContent || '?')
        }
      }
    }
  }
  out.minLegendDeltaE = minDe === Infinity ? null : Math.round(minDe * 10) / 10
  out.minLegendPair = dePair

  // ── layout
  const doc = document.documentElement
  out.overflowX = doc.scrollWidth - doc.clientWidth
  out.charts = document.querySelectorAll('.lab-root .cx').length
  out.emptyCharts = [...document.querySelectorAll('.lab-root [data-fig]')].filter((n) => !n.firstChild).length
  out.controlsRendered = document.querySelectorAll('.lab-root .w-row').length
  out.blockedShown = document.querySelectorAll('.lab-root .w-blocked').length
  out.focusableCount = document.querySelectorAll(
    '.lab-root button:not([disabled]), .lab-root input:not([disabled]), .lab-root select:not([disabled]), .lab-root a[href], .lab-root [tabindex="0"]').length
  out.missingLabelKeys = [...document.querySelectorAll('.lab-root *')]
    .filter((n) => !n.children.length && /^\[[a-z0-9.]+\]$/i.test(n.textContent.trim()))
    .map((n) => n.textContent.trim())
  return out
}

window.LAB_MEASURE = measure

/* ===========================================================================
   THE REACHABILITY CHECK — `await window.LAB_REACH()`.

   The design rule (CONTRACT.md 6) is that every one of the original's 43
   controls is reachable somewhere in every variant. That is easy to believe
   and easy to get wrong: a variant that renders the settings behind a
   collapsed section and the trip grid behind a dialog LOOKS complete while
   quietly dropping twelve rows. It caught two real gaps on its first run —
   the error screen (`gr_errorScreen` / `button_errorOK`) had no affordance in
   any variant, and the back button and connection picker were drawn as bespoke
   chrome without their source ids.

   It drives the page: opens every collapsed section and tab, forces the
   engine's refusal (contracted delivery to 0, then compute), opens the trip
   configurator for all three vehicle classes, and collects every
   `[data-control]` it passes.
   =========================================================================== */
export const ALL_CONTROL_IDS = [
  'cb_selectGC', 'button_returnToMainUI', 'button1', 'button2', 'button3',
  'rb_scenariosPrivateUI',
  'sl_GCCapacityCompany', 'sl_GCCapacityCompany_Feedin', 'cb_curtailmentCompany',
  'sl_rooftopPVCompany', 'sl_batteryCompany', 'sl_electricityDemandCompanyReduction',
  'rb_heatingTypePrivateUI', 'sl_heatDemandCompanyReduction',
  'sl_mobilityDemandCompanyReduction', 'cb_smartChargingCompany',
  'sl_electricCarsCompany', 'sl_hydrogenCarsCompany', 'sl_petroleumFuelCarsCompany',
  'sl_electricVansCompany', 'sl_hydrogenVansCompany', 'sl_petroleumFuelVansCompany',
  'sl_electricTrucksCompany', 'sl_hydrogenTrucksCompany', 'sl_petroleumFuelTrucksCompany',
  'button_openVehicleTripsConfigurationMenu_car', 'button_openVehicleTripsConfigurationMenu_van',
  'button_openVehicleTripsConfigurationMenu_truck',
  'cb_configureVehicleTrips_dailyDistinction',
  'cb_configureVehicleTripsMonday', 'cb_configureVehicleTripsTuesday',
  'cb_configureVehicleTripsWednesday', 'cb_configureVehicleTripsThursday',
  'cb_configureVehicleTripsFriday', 'cb_configureVehicleTripsSaturday',
  'cb_configureVehicleTripsSunday',
  'button_confirm_configureVehicleTrips', 'button_cancel_configureVehicleTrips',
  'button_configureVehicleTrips_reset', 'eb_configureVehicleTrips_weeklyDistance_km',
  'gr_simulateYearToCalculateKPIs', 'button_errorOK', 'gr_GCisPausedScreenText',
]

const wait = (ms) => new Promise((r) => setTimeout(r, ms))

export async function reach() {
  const seen = new Set()
  const harvest = () => document.querySelectorAll('.lab-root [data-control]')
    .forEach((n) => seen.add(n.dataset.control))
  harvest()

  /* Open whatever is collapsed RIGHT NOW, re-querying each time. The first version of this
     iterated a snapshot of the openers twice and so closed everything it had just opened —
     which reported variants 2 and 3 as missing twelve controls they in fact have. Toggles are
     the reason to re-query rather than to loop over a list. */
  // `:not(.lux-info)` — the ⓘ is a disclosure too, but it opens a popover, not a section, and
  // clicking every one of them on every pass is both pointless and (before the anchor started
  // flipping its own aria-expanded) an infinite loop.
  const openCollapsed = async () => {
    for (let i = 0; i < 40; i++) {
      const c = document.querySelector('.lab-root [aria-expanded="false"]:not(.lux-info)')
      if (!c) break
      c.click(); await wait(110); harvest()
    }
    for (const d of document.querySelectorAll('.lab-root details')) d.open = true
    harvest()
  }

  /* Walk the section tabs (the ones that own a panel — a segmented chart selector does not).
     Returns true as soon as `want` exists, so the walk stops at the tab that holds it. */
  const sectionTabs = () => [...document.querySelectorAll('.lab-root [role="tab"][aria-controls]')]
  const walkTabs = async (want) => {
    const n = sectionTabs().length
    for (let i = 0; i < n; i++) {
      const tab = sectionTabs()[i]
      if (!tab) break
      tab.click(); await wait(140)
      await openCollapsed()
      if (want && document.querySelector(want)) return true
    }
    return want ? !!document.querySelector(want) : false
  }

  await openCollapsed()
  await walkTabs(null)
  await openCollapsed()

  // Force the engine's refusal, so gr_errorScreen and button_errorOK are on screen.
  let errorShown = false
  if (!document.getElementById('sl-sl_GCCapacityCompany')) await walkTabs('#sl-sl_GCCapacityCompany')
  const sl = document.getElementById('sl-sl_GCCapacityCompany')
  if (sl) {
    sl.value = 0
    sl.dispatchEvent(new Event('input', { bubbles: true }))
    sl.dispatchEvent(new Event('change', { bubbles: true }))
    await wait(250)
    const run = document.querySelector('[data-control="gr_simulateYearToCalculateKPIs"]')
    if (run) { run.click(); await wait(250); harvest() }
    errorShown = !!document.querySelector('.w-err')
    const ok = document.querySelector('[data-control="button_errorOK"]')
    if (ok) { ok.click(); await wait(180) }
    sl.value = 800
    sl.dispatchEvent(new Event('input', { bubbles: true }))
    sl.dispatchEvent(new Event('change', { bubbles: true }))
    await wait(200)
  }

  // The 12 trip-configurator controls only exist while the dialog is open.
  const tripSel = (t) => '.lab-root [data-control="button_openVehicleTripsConfigurationMenu_' + t + '"] button'
  if (!document.querySelector(tripSel('car'))) { await walkTabs(tripSel('car')); await openCollapsed() }
  for (const type of ['car', 'van', 'truck']) {
    const open = document.querySelector(tripSel(type))
    if (!open) continue
    open.click(); await wait(230); harvest()
    const cancel = document.querySelector('.lab-root [data-control="button_cancel_configureVehicleTrips"] button')
    if (cancel) { cancel.click(); await wait(180) }
  }
  await openCollapsed()
  await walkTabs(null)
  harvest()

  return {
    variant: document.querySelector('[data-var]')?.dataset.var ?? '?',
    reached: seen.size,
    of: ALL_CONTROL_IDS.length,
    errorShown,
    missing: ALL_CONTROL_IDS.filter((id) => !seen.has(id)),
  }
}

window.LAB_REACH = reach
