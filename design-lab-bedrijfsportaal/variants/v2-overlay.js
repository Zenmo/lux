/* ===========================================================================
   VARIANT 2 — OVERLAY  ("the window over the map")

   THE ARGUMENT. Opening a company is a DETOUR, not a destination. In the
   AnyLogic original, clicking a company threw the whole map away and you came
   back with "Terug naar hoofdscherm" — which is why people stopped opening
   companies at all unless they had to. This variant keeps the map behind the
   portal, dimmed but present, and makes leaving and re-entering nearly free.

   WHAT IS NEW AGAINST THE ORIGINAL.
   1. The map never goes away. It is dimmed, and you can see which building you
      are inside.
   2. The window MINIMISES TO A DOCK instead of closing. Open three companies,
      dock them, and flip between them from the strip along the bottom. That is
      the original's "compare two panels" answered a different way: you compare
      two COMPANIES, not two charts of one company.
   3. The results are a SPLIT, not a board: 1, 2 or 4 panes on a fixed grid,
      each pane holding one chart which you swap in place. The pane count is
      one click, which is the fastest possible answer to "show me two charts
      next to each other".
   4. The settings are TABBED, not stacked. A window has a fixed height, so a
      long scroll would put the compute button below the fold; five tabs keep
      every group one click deep and the compute row always visible.

   WHAT IT DELIBERATELY DOES NOT DO. It never gets as much room as variant 1:
   a window that covers the map completely is not a window any more. If the
   work is "spend an hour on one company", variant 1 is the better answer.
   =========================================================================== */

import { t, tf } from '../lab/i18n.js'
import { COMPANY, OWNED, GROUPS, STACKS, CHARTS } from '../lab/model.js'
import { S, set, replaceChart, setPanes } from '../lab/state.js'
import {
  el, icon, iconButton, segmented, controlRow, capacityTable, chartCard, chartPicker, runBar, coverageNote, tripDialog, pausedNotice, popover, mapBackdrop, errorDialog, pauseButton,
} from '../lab/widgets.js'

const ID = 'v2'

/* ── the window's title bar ──────────────────────────────────────────────── */
function bar() {
  const gc = OWNED.find((c) => c.id === S.gc) || OWNED[0]
  const size = S.v2size || 'normal'
  return el('header.v2__bar', null, [
    el('div.v2__id', null, [
      el('span.v2__kicker', { text: t('portal.title') }),
      el('h1.v2__name', { text: COMPANY.owner }),
      el('span.v2__addr', { text: gc.address }),
    ]),
    el('div.v2__barsel', null, [
      el('label.v2__barlab', { for: 'v2-gc', text: t('portal.selectGc') }),
      el('select.w-combo__i', { id: 'v2-gc', 'data-control': 'cb_selectGC', onchange: (e) => set({ gc: e.target.value }) },
        OWNED.map((c) => el('option', { value: c.id, selected: c.id === S.gc, text: c.label }))),
    ]),
    el('div.v2__bartools', null, [
      iconButton(size === 'big' ? 'narrow' : 'expand', size === 'big' ? t('portal.collapse') : t('portal.expand'),
        () => set({ v2size: size === 'big' ? 'normal' : 'big' })),
      // Sending the window to the dock IS this variant's "back to the main screen": the map is
      // free again and nothing was lost. Tagged with the original's id for exactly that reason.
      iconButton('down', t('portal.minimise'), () => set({ v2docked: true }),
        { 'data-control': 'button_returnToMainUI' }),
      iconButton('close', t('portal.close'), () => set({ v2docked: true })),
    ]),
  ])
}

/* ── the settings column: five tabs ──────────────────────────────────────── */
const TABS = [
  { id: 'grid', labelKey: 'grp.grid', icon: 'plug' },
  { id: 'electricity', labelKey: 'grp.electricity', icon: 'bolt' },
  { id: 'heat', labelKey: 'grp.heat', icon: 'flame' },
  { id: 'mobility', labelKey: 'grp.mobility', icon: 'truck' },
  { id: 'scenario', labelKey: 'grp.scenario', icon: 'compare' },
]

function settings() {
  const tab = S.v2tab || 'grid'
  const off = !S.values.gr_GCisPausedScreenText
  const panel = el('div.v2__panel', { id: 'v2-panel', role: 'tabpanel' })

  if (tab === 'mobility') {
    panel.appendChild(controlRow('sl_mobilityDemandCompanyReduction', { disabled: off }))
    panel.appendChild(controlRow('cb_smartChargingCompany', { disabled: off }))
    STACKS.find((s) => s.id === 'transport').vehicles.forEach((v) => {
      panel.appendChild(el('div.v2__veh', null, [
        el('h4.v2__vehh', null, [
          el('span', { text: t(v.labelKey) }),
          el('span.v2__vehn', { text: tf('veh.count', { n: COMPANY.fleet[v.type] }) }),
        ]),
        ...v.ids.map((id) => controlRow(id, { disabled: off })),
        controlRow(v.button, { variant: 'quiet', disabled: off, onclick: () => set({ tripDialog: v.type }) }),
      ]))
    })
  } else {
    const g = GROUPS.find((x) => x.id === tab)
    g.controls.forEach((c) => panel.appendChild(controlRow(c.id, { disabled: off })))
    if (tab === 'grid') panel.appendChild(el('div.v2__cap', null, [capacityTable()]))
    if (tab === 'scenario') {
      panel.appendChild(el('div.v2__devnav', null, [
        controlRow('button1'), controlRow('button2'), controlRow('button3'),
      ]))
      panel.appendChild(pauseButton())
    }
  }

  const tabsRow = el('div.v2__tabs', { role: 'tablist', 'aria-label': t('portal.settings') })
  TABS.forEach((x) => tabsRow.appendChild(el('button.v2__tab', {
    type: 'button', role: 'tab', 'aria-selected': tab === x.id ? 'true' : 'false',
    'aria-controls': 'v2-panel', tabindex: tab === x.id ? '0' : '-1',
    onclick: () => set({ v2tab: x.id }),
  }, [icon(x.icon, 14), el('span', { text: t(x.labelKey) })])))

  const side = el('aside.v2__side', null, [tabsRow])
  const paused = pausedNotice()
  if (paused) side.appendChild(paused)
  side.append(panel, el('div.v2__foot', null, [runBar(), coverageNote()]))
  return side
}

/* ── the results: a fixed split of panes ─────────────────────────────────── */
function pane(chartId) {
  const swap = iconButton('search', t('board.add'), (e) =>
    popover(e.currentTarget, null, chartPicker((picked) => replaceChart(chartId, picked))))
  return chartCard(chartId, { removable: false, extraTools: [swap] })
}

function results() {
  const n = S.board.length || 1
  const split = segmented([1, 2, 4].map((k) => ({ value: k, label: String(k) })), n <= 1 ? 1 : n <= 2 ? 2 : 4,
    (k) => setPanes(k), { ariaLabel: t('board.layout') })

  return el('main.v2__res', null, [
    el('div.v2__restools', null, [
      el('span.v2__toollab', { text: t('portal.results') }),
      split,
      el('div.v2__spacer'),
      el('span.v2__count', { text: tf('board.count', { n: S.board.length, total: CHARTS.length }) }),
      el('button.w-btn', {
        type: 'button', 'data-variant': 'quiet', 'aria-pressed': S.showKpis ? 'true' : 'false',
        onclick: () => set({ showKpis: !S.showKpis }),
      }, [el('span', { text: S.showKpis ? t('kpi.hide') : t('kpi.show') })]),
    ]),
    el('div.v2__panes', { 'data-n': n }, S.board.map(pane)),
  ])
}

/* ── the dock: minimised portals, and the other connections of this owner ── */
function dock() {
  const chips = OWNED.map((c) => el('button.v2__chip', {
    type: 'button', 'data-on': c.id === S.gc && !S.v2docked ? '' : null,
    onclick: () => set({ gc: c.id, v2docked: false }),
  }, [
    icon('plug', 13),
    el('span.v2__chipn', { text: c.address }),
    el('span.v2__chipm', { text: c.active ? '' : t('portal.paused') }),
  ]))
  return el('footer.v2__dock', null, [
    el('span.v2__docklab', { text: t('cap.owned') }),
    ...chips,
    el('span.v2__spacer'),
    el('span.v2__dockhint', { text: t('portal.mapHint') }),
  ])
}

/* ── mount ───────────────────────────────────────────────────────────────── */
window.LAB_VAR[ID] = {
  mount(root) {
    const paint = () => {
      root.textContent = ''
      const page = el('div.v2', { 'data-size': S.v2size || 'normal' }, [mapBackdrop(4821, { dim: true })])
      if (!S.v2docked) {
        page.appendChild(el('div.v2__scrim', { onclick: () => set({ v2docked: true }) }))
        page.appendChild(el('section.v2__win', { role: 'dialog', 'aria-label': t('portal.title') }, [
          bar(),
          el('div.v2__cols', null, [settings(), results()]),
        ]))
      } else {
        page.appendChild(el('div.v2__restorewrap', null, [el('button.w-btn', {
          type: 'button', 'data-variant': 'cta', onclick: () => set({ v2docked: false }),
        }, [icon('expand', 14), el('span', { text: t('portal.restore') + ' — ' + COMPANY.owner })])]))
      }
      page.appendChild(dock())
      root.appendChild(page)
      if (S.tripDialog) {
        root.appendChild(el('div.v2__scrim2', {
          onclick: (e) => { if (e.target === e.currentTarget) set({ tripDialog: null }) },
        }, [el('div.v2__dialog', { role: 'dialog', 'aria-modal': 'true' },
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
  num: '2', name: 'Overlay',
  tagline: 'Het portaal is een venster over de kaart. De kaart blijft staan, het venster kan naar de balk onderin.',
  drive:
    'Het venster staat over de kaart; klik naast het venster of op ▾ om het naar de balk onderin te sturen — ' +
    'de kaart is dan weer helemaal vrij en één klik op een chip brengt het portaal terug. Links vijf tabbladen ' +
    'met de bedieningen, met de doorrekenbalk altijd onderin zichtbaar. Rechts kies je 1, 2 of 4 vakken; het ' +
    'vergrootglas in een vak wisselt de grafiek in dat vak.',
  why: [
    'Een bedrijf openen is een omweg, geen bestemming. Het origineel gooide de kaart weg en je kwam alleen ' +
      'terug via één knop; hier verlies je nooit waar je was.',
    'Het venster minimaliseert in plaats van te sluiten. Drie bedrijven in de balk zetten en heen en weer ' +
      'springen, is het antwoord van deze variant op “vergelijken”: je vergelijkt bedrijven, niet grafieken.',
    '1 / 2 / 4 vakken is één klik. Dat is de snelst mogelijke bediening voor “zet er nog een naast”, en ' +
      'de prijs is dat de vakken even groot zijn — dat is precies de ruil met variant 1.',
    'De bediening staat in tabbladen, niet in een lange kolom. Een venster heeft een vaste hoogte; met scrollen ' +
      'zou de doorrekenknop onder de vouw verdwijnen, en dat is de enige knop die er echt toe doet.',
    'De capaciteitstabel hangt onder het tabblad Aansluiting, waar hij hoort: hij hoort bij de twee ' +
      'contractschuiven die er direct boven staan.',
  ],
  carries: [
    'Alle 43 bedieningen, verdeeld over vijf tabbladen; niets verdwijnt, ook de drie dode AnyLogic-knoppen niet.',
    'De capaciteitstabel met NFATO, onder Aansluiting.',
    'De andere aansluitingen van dezelfde eigenaar, zowel in de combobox als als chips in de balk.',
    'De rijtijdenconfigurator, als eigen dialoog boven het venster.',
    'Alle 14 grafieken, verwisselbaar per vak, met hun eigen perioden en views.',
    'Doorrekenen, pauzeren/activeren en de dekkingszin over wat wel en niet werkt.',
  ],
}
