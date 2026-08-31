/* ===========================================================================
   VARIANT 4 — VERGELIJKER  ("the comparer")

   THE ARGUMENT. Look at what the original actually built. Its portal has TWO
   result panels, side by side, with the same tab set on both — `uI_Results`
   and `uI_Results2` in UI_company's own presentation. Nobody builds that by
   accident. The screen exists to answer "what if", and a what-if needs a
   before and an after in the same eyeful. Every other variant here treats
   comparison as something you can also do; this one makes it the layout.

   THE MODEL. The board is a MATRIX.
     COLUMNS are subjects: the connection as the sliders have it now, a frozen
     snapshot you took before changing something, another connection of the
     same owner, or one of the two per-company scenario records the loader
     fills (Huidige situatie / Toekomstplannen).
     ROWS are charts. Add a row and every column draws it.
   The original's two panels are exactly this matrix at 2 columns × 1 row, so
   nothing is lost and the ceiling is gone.

   WHAT IS NEW AGAINST THE ORIGINAL.
   1. More than two columns, and a column can be something other than "this
      connection". The original's second panel showed the same connection.
   2. "Momentopname maken" freezes the current 43 values into a column. That is
      the piece the original never had and the reason its two panels were so
      often the same picture twice.
   3. Every cell of a row shares one period and one view, set once on the row
      header — because two charts on different windows are not a comparison.
      This is the one place a card LOSES its own selector, on purpose.

   WHAT IT DELIBERATELY DOES NOT DO. It gives each cell less room than any
   other variant. A matrix is for reading differences, not detail. If the job
   is one big picture, that is variant 1 or 2.
   =========================================================================== */

import { t, tf } from '../lab/i18n.js'
import { COMPANY, OWNED, GROUPS, STACKS, CHARTS, PERIODS, chartById } from '../lab/model.js'
import {
  S, set, removeChart, addSubject, removeSubject, takeSnapshot, optsFor, subjectLabel, cardOf, cardSet,
} from '../lab/state.js'
import {
  el, icon, iconButton, segmented, controlRow, capacityTable, chartCard, chartPicker, runBar, coverageNote, tripDialog, pausedNotice, popover, errorDialog, pauseButton,
} from '../lab/widgets.js'

const ID = 'v4'

/* Everything a column could stand for. The picker only offers what is not already up. */
function subjectChoices() {
  return [
    { id: 'live', labelKey: 'cmp.live' },
    { id: 'scen:current', labelKey: 'opt.scenario.current' },
    { id: 'scen:future', labelKey: 'opt.scenario.future' },
  ].concat(OWNED.filter((c) => c.id !== S.gc).map((c) => ({ id: 'gc:' + c.id, label: c.address })))
}

/* ── header ──────────────────────────────────────────────────────────────── */
function header() {
  const gc = OWNED.find((c) => c.id === S.gc) || OWNED[0]
  return el('header.v4__top', null, [
    el('button.w-btn', {
      type: 'button', 'data-variant': 'quiet', 'data-control': 'button_returnToMainUI',
    }, [icon('left', 14), el('span', { text: t('portal.back') })]),
    el('div.v4__who', null, [
      el('p.v4__kicker', { text: t('portal.title') + ' · ' + t('cmp.title') }),
      el('h1.v4__name', { text: COMPANY.owner }),
      el('p.v4__addr', { text: gc.address }),
    ]),
    el('div.v4__gc', null, [
      el('label.v4__gclab', { for: 'v4-gc', text: t('portal.selectGc') }),
      el('select.w-combo__i', { id: 'v4-gc', 'data-control': 'cb_selectGC', onchange: (e) => set({ gc: e.target.value }) },
        OWNED.map((c) => el('option', { value: c.id, selected: c.id === S.gc, text: c.label }))),
    ]),
    el('div.v4__cap', null, [capacityTable()]),
  ])
}

/* ── the settings rail ───────────────────────────────────────────────────── */
function rail() {
  const off = !S.values.gr_GCisPausedScreenText
  const r = el('aside.v4__rail', { 'aria-label': t('portal.settings') })
  r.appendChild(el('div.v4__runwrap', null, [
    runBar(),
    el('button.w-btn', {
      type: 'button', 'data-variant': 'accent', onclick: takeSnapshot,
    }, [icon('pin', 14), el('span', { text: t('cmp.takeSnapshot') })]),
  ]))
  const paused = pausedNotice()
  if (paused) r.appendChild(paused)
  GROUPS.filter((g) => !g.dialog).forEach((g) => {
    const grp = el('section.v4__grp', null, [el('h3.v4__grph', { text: t(g.labelKey) })])
    if (g.id === 'mobility') {
      grp.append(controlRow('sl_mobilityDemandCompanyReduction', { disabled: off }),
        controlRow('cb_smartChargingCompany', { disabled: off }))
      STACKS.find((s) => s.id === 'transport').vehicles.forEach((v) => {
        grp.appendChild(el('div.v4__veh', null, [
          el('h4.v4__vehh', null, [
            el('span', { text: t(v.labelKey) }),
            el('span.v4__vehn', { text: tf('veh.count', { n: COMPANY.fleet[v.type] }) }),
          ]),
          ...v.ids.map((id) => controlRow(id, { disabled: off })),
          controlRow(v.button, { variant: 'quiet', disabled: off, onclick: () => set({ tripDialog: v.type }) }),
        ]))
      })
    } else if (g.id === 'run') {
      grp.appendChild(pauseButton())
    } else {
      g.controls.forEach((c) => grp.appendChild(controlRow(c.id, { disabled: off })))
    }
    r.appendChild(grp)
  })
  r.appendChild(coverageNote())
  return r
}

/* ── the matrix ──────────────────────────────────────────────────────────── */
function columnHead(sub) {
  const l = subjectLabel(sub)
  const removable = S.compare.length > 1
  return el('div.v4__colh', { 'data-live': sub === 'live' || null }, [
    el('span.v4__coln', { text: l.suffix ? t(l.key) + ' ' + l.suffix : t(l.key) }),
    sub === 'live' ? el('span.v4__collive', { text: t('cmp.liveBadge') }) : null,
    removable ? iconButton('close', t('cmp.removeColumn'), () => removeSubject(sub)) : null,
  ])
}

function addColumnButton() {
  return el('button.v4__addcol', {
    type: 'button',
    onclick: (e) => {
      const box = el('div.v4__pickcol')
      box.appendChild(el('p.v4__pickh', { text: t('cmp.pickSubject') }))
      subjectChoices().filter((c) => !S.compare.includes(c.id)).forEach((c) => {
        box.appendChild(el('button.w-btn', {
          type: 'button', 'data-variant': 'quiet',
          onclick: () => { addSubject(c.id) },
        }, [el('span', { text: c.label || t(c.labelKey) })]))
      })
      box.appendChild(el('button.w-btn', {
        type: 'button', 'data-variant': 'accent', onclick: takeSnapshot,
      }, [icon('pin', 14), el('span', { text: t('cmp.takeSnapshot') })]))
      popover(e.currentTarget, null, box)
    },
  }, [icon('plus', 14), el('span', { text: t('cmp.addColumn') })])
}

function rowHead(chartId) {
  const def = chartById(chartId)
  const cs = cardOf(chartId)
  const box = el('div.v4__rowh')
  box.appendChild(el('h3.v4__rown', null, [
    el('span', { text: t('chart.' + chartId) }),
    iconButton('info', t('info.open'), (e) => popover(e.currentTarget, t('note.' + chartId))),
    iconButton('close', t('board.remove'), () => removeChart(chartId)),
  ]))
  // The row owns the window and the view; a cell may not differ, or the comparison is a lie.
  if (def.views) {
    box.appendChild(segmented(def.views.map((v) => ({ value: v.id, label: t(v.labelKey) })), cs.view,
      (v) => cardSet(chartId, { view: v }), { ariaLabel: t('a11y.chartTabs') }))
  }
  if (def.periods) {
    box.appendChild(segmented(PERIODS.map((p) => ({ value: p.id, label: t(p.labelKey) })), cs.period,
      (p) => cardSet(chartId, { period: p }), { ariaLabel: t('period.year') }))
  }
  return box
}

function matrix() {
  const cols = S.compare
  const grid = el('div.v4__grid', {
    role: 'region', 'aria-label': t('cmp.title'),
    style: '--cols:' + cols.length,
  })
  // column header strip
  grid.appendChild(el('div.v4__corner'))
  cols.forEach((s) => grid.appendChild(columnHead(s)))
  grid.appendChild(el('div.v4__colend', null, [addColumnButton()]))

  if (!S.board.length) {
    grid.appendChild(el('p.v4__empty', { text: t('board.empty') }))
  }
  S.board.forEach((chartId) => {
    const cs = cardOf(chartId)
    grid.appendChild(rowHead(chartId))
    cols.forEach((sub) => {
      grid.appendChild(chartCard(chartId, {
        removable: false, selectors: false,
        opts: optsFor(sub), uid: chartId + '-' + sub.replace(/[^a-z0-9]/gi, ''),
        view: cs.view, period: cs.period,
        title: (() => { const l = subjectLabel(sub); return l.suffix ? t(l.key) + ' ' + l.suffix : t(l.key) })(),
      }))
    })
    grid.appendChild(el('div.v4__rowend'))
  })
  return grid
}

function tools() {
  return el('div.v4__tools', null, [
    el('button.w-btn', {
      type: 'button', 'data-variant': 'accent',
      onclick: (e) => popover(e.currentTarget, null, chartPicker(() => {})),
    }, [icon('plus', 14), el('span', { text: t('cmp.addRow') })]),
    el('div.v4__spacer'),
    el('span.v4__count', {
      text: tf('board.count', { n: S.board.length, total: CHARTS.length }) + ' × ' + S.compare.length,
    }),
    el('button.w-btn', {
      type: 'button', 'data-variant': 'quiet', 'aria-pressed': S.showKpis ? 'true' : 'false',
      onclick: () => set({ showKpis: !S.showKpis }),
    }, [el('span', { text: S.showKpis ? t('kpi.hide') : t('kpi.show') })]),
  ])
}

/* ── mount ───────────────────────────────────────────────────────────────── */
window.LAB_VAR[ID] = {
  mount(root) {
    // A comparer with one column is not a comparer. The variant opens with the connection as it
    // stands beside its own future-plans record, which is the comparison this screen exists for.
    if (S.compare.length < 2) addSubject('scen:future')
    const paint = () => {
      root.textContent = ''
      root.appendChild(el('div.v4', null, [
        header(),
        el('div.v4__body', null, [rail(), el('main.v4__main', null, [tools(), matrix()])]),
      ]))
      if (S.tripDialog) {
        root.appendChild(el('div.v4__scrim', {
          onclick: (e) => { if (e.target === e.currentTarget) set({ tripDialog: null }) },
        }, [el('div.v4__dialog', { role: 'dialog', 'aria-modal': 'true' },
          [tripDialog(S.tripDialog, () => set({ tripDialog: null }))])]))
      }
      const err = errorDialog()
      if (err) root.appendChild(err)
    }
    paint()
    return { paint }
  },
}

window.LAB_META[ID] = {
  num: '4', name: 'Vergelijker',
  tagline: 'Vergelijken is de indeling zelf: kolommen zijn scenario’s of aansluitingen, rijen zijn grafieken.',
  drive:
    'Kolommen zijn onderwerpen, rijen zijn grafieken. “Kolom toevoegen” zet er een scenario, een andere ' +
    'aansluiting of een momentopname naast; “Momentopname maken” bevriest de 43 schuiven zoals ze nu staan, ' +
    'zodat je daarna vrij kunt schuiven en het verschil ziet. De periode en de view staan per RIJ, niet per ' +
    'vak — twee grafieken over een ander venster zijn geen vergelijking.',
  why: [
    'Het origineel bouwde al twee resultaatpanelen naast elkaar (uI_Results en uI_Results2, met dezelfde ' +
      'tabset). Dat was geen toeval; dit scherm bestaat om “wat als” te beantwoorden.',
    'Twee panelen is een plafond, geen ontwerp. Kolommen hebben geen maximum, en een kolom mag iets anders ' +
      'zijn dan dezelfde aansluiting — dat kon het origineel niet.',
    'De momentopname is het stuk dat ontbrak. Zonder een bevroren “ervoor” toonden de twee panelen van het ' +
      'origineel meestal twee keer hetzelfde plaatje.',
    'De rij bezit het venster en de view. Dit is de enige plek in de studie waar een kaart zijn eigen ' +
      'keuzeknoppen verliest, en dat is opzet: gelijke assen zijn de voorwaarde voor vergelijken.',
    'De prijs is ruimte per vak. Een matrix leest verschillen, geen details — daarvoor zijn variant 1 en 2.',
  ],
  carries: [
    'Alle 43 bedieningen in de linkerkolom, in de groepen van de server, inclusief de geblokkeerde rijen.',
    'De capaciteitstabel met NFATO in de kop.',
    'De andere aansluitingen van dezelfde eigenaar — zowel als keuze in de combobox als als kolom.',
    'De rijtijdenconfigurator per voertuigklasse.',
    'Alle 14 grafieken als rij, elk in elke kolom, met de periode en view van de rij.',
    'De twee scenariorecords per bedrijf (Huidige situatie, Toekomstplannen) als kolom.',
  ],
}
