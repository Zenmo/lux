/* ===========================================================================
   VARIANT 1 — WERKBLAD  ("the workbench")

   THE ARGUMENT. The Bedrijfsportaal has two jobs that both want room: set 43
   controls, and read a lot of pictures. The AnyLogic original already knew
   this — it left the map entirely and took the whole window. This variant
   keeps that premise and modernises what sits inside it.

   WHAT IS NEW AGAINST THE ORIGINAL.
   1. The two fixed result panels become ONE BOARD you compose. The original
      had exactly two panels, always both visible, always the same shape. Here
      the board holds as many cards as you want, each card carries its own
      view and period, and cards can be one or two columns wide. That is the
      issue's own ask ("more Charts/Views visible if I want to… dynamic to add
      or remove") answered as directly as it can be answered.
   2. The left column is the ORIGINAL'S READING ORDER — Warmte, Elektriciteit,
      Transport — but as collapsible stacks with a coloured spine, so a company
      with no vehicles is not 14 sliders of nothing. The original showed all of
      them, always.
   3. The three capacity numbers become the original's table, kept, INCLUDING
      the NFATO row, which is the one number on this screen that no other
      screen in the app shows.
   4. Nothing computes by itself, and stale results say so in words. The
      original silently invalidated its charts on every slider move.

   WHAT IT DELIBERATELY DOES NOT DO. It does not keep the map. That is the
   trade this variant makes and variants 2 and 3 refuse — read all three before
   deciding.
   =========================================================================== */

import { t, tf } from '../lab/i18n.js'
import { COMPANY, OWNED, STACKS, CHARTS, controlById } from '../lab/model.js'
import { S, set, setBoard } from '../lab/state.js'
import {
  el, icon, button, segmented, controlRow, capacityTable, chartCard, chartPicker, presetRow,
  runBar, coverageNote, tripDialog, pausedNotice, popover, errorDialog, pauseButton,
} from '../lab/widgets.js'

const ID = 'v1'

/* ── the company header ──────────────────────────────────────────────────── */
function header() {
  const gc = OWNED.find((c) => c.id === S.gc) || OWNED[0]
  // Tagged with its SOURCE id: this button is the original's button_returnToMainUI, even though
  // it is drawn as the screen's own affordance rather than as a control row.
  // Tagged with its SOURCE id: this is the original's button_returnToMainUI, drawn as the
  // screen's own affordance rather than as a control row.
  const back = button(t('portal.back'), 'secondary',
    { icon: 'left', onclick: () => {}, attrs: { 'data-control': 'button_returnToMainUI' } })

  const who = el('div.v1__who', null, [
    el('p.v1__kicker', { text: t('portal.title') }),
    el('h1.v1__name', { text: COMPANY.owner }),
    el('p.v1__addr', { text: gc.address }),
  ])

  const pick = el('div.v1__pick', null, [
    el('label.v1__picklab', { for: 'v1-gc', text: t('portal.selectGc') }),
    el('select.lux-input', {
      id: 'v1-gc', 'data-control': 'cb_selectGC',
      onchange: (e) => set({ gc: e.target.value }),
    }, OWNED.map((c) => el('option', {
      value: c.id, selected: c.id === S.gc,
      text: c.label + (c.active ? '' : ' — ' + t('portal.paused')),
    }))),
  ])

  return el('header.v1__top', null, [
    back, who, pick,
    el('div.v1__cap', null, [capacityTable()]),
  ])
}

/* ── one collapsible stack in the left rail ──────────────────────────────── */
function stack(def) {
  const open = S.openStacks ? S.openStacks.includes(def.id) : def.id !== 'transport'
  const body = el('div.v1__stackbody')
  def.ids.forEach((id) => body.appendChild(controlRow(id, { disabled: !S.values.gr_GCisPausedScreenText })))
  if (def.vehicles) {
    def.vehicles.forEach((v) => {
      const count = COMPANY.fleet[v.type]
      body.appendChild(el('div.v1__veh', null, [
        el('h4.v1__vehh', null, [
          el('span', { text: t(v.labelKey) }),
          el('span.v1__vehn', { text: tf('veh.count', { n: count }) }),
        ]),
        ...v.ids.map((id) => controlRow(id, { disabled: !S.values.gr_GCisPausedScreenText })),
        controlRow(v.button, {
          variant: 'ghost', icon: 'right',
          disabled: !S.values.gr_GCisPausedScreenText,
          onclick: () => set({ tripDialog: v.type }),
        }),
      ]))
    })
  }
  // .z1-card-title out of the left rail: the display face, uppercase, with the type's icon in
  // front. The card underneath is .w-tint — the rail's own tinted carrier card — so a Warmte
  // block here is the same colour a Warmte block is on the main screen.
  const head = el('button.v1__stackh', {
    type: 'button', 'aria-expanded': open ? 'true' : 'false',
    onclick: () => {
      const cur = S.openStacks || STACKS.filter((s) => s.id !== 'transport').map((s) => s.id)
      set({ openStacks: cur.includes(def.id) ? cur.filter((x) => x !== def.id) : cur.concat([def.id]) })
    },
  }, [
    el('span.w-h2__ic', null, [icon(def.icon, 17)]),
    el('span.v1__stackt', { text: t(def.labelKey) }),
    el('span.v1__chev', { 'data-open': open || null }, [icon('down', 14)]),
  ])
  return el('section.v1__stack.w-tint', { 'data-type': def.id, 'data-open': open || null },
    open ? [head, body] : [head])
}

/* ── the left rail ───────────────────────────────────────────────────────── */
function rail() {
  const scenario = controlById('rb_scenariosPrivateUI')
  const r = el('aside.v1__rail', { 'aria-label': t('portal.settings') })
  r.appendChild(el('div.v1__runwrap', null, [runBar()]))
  const paused = pausedNotice()
  if (paused) r.appendChild(paused)
  r.appendChild(el('section.v1__scenario.lux-panel', null, [
    el('h2.w-h1', { text: t('grp.scenario') }), controlRow(scenario.id),
  ]))
  STACKS.forEach((s) => r.appendChild(stack(s)))
  r.appendChild(el('details.v1__other.lux-panel', null, [
    el('summary', { text: t('grp.identity') }),
    controlRow('button1'), controlRow('button2'), controlRow('button3'),
    el('div.v1__pausebtn', null, [pauseButton()]),
  ]))
  r.appendChild(coverageNote())
  return r
}

/* ── the board toolbar ───────────────────────────────────────────────────── */
function toolbar() {
  const addBtn = button(t('board.add'), 'primary', {
    icon: 'plus', onclick: (e) => popover(e.currentTarget, null, chartPicker(() => {})),
  })

  const layout = segmented(
    [1, 2, 3].map((n) => ({ value: n, label: t('board.layout.' + n) })),
    S.columns, (n) => set({ columns: n }), { ariaLabel: t('board.layout') })

  const kpi = button(S.showKpis ? t('kpi.hide') : t('kpi.show'), 'secondary', {
    small: true, onclick: () => set({ showKpis: !S.showKpis }),
    attrs: { 'aria-pressed': S.showKpis ? 'true' : 'false' },
  })

  return el('div.v1__tools', null, [
    addBtn,
    el('div.v1__presets', null, [el('span.v1__toollab', { text: t('board.preset') }), presetRow(setBoard)]),
    el('div.v1__spacer'),
    el('span.v1__count', { text: tf('board.count', { n: S.board.length, total: CHARTS.length }) }),
    layout, kpi,
  ])
}

/* ── the board ───────────────────────────────────────────────────────────── */
function board() {
  const grid = el('div.v1__grid', {
    role: 'region', 'aria-label': t('a11y.boardRegion'),
    style: '--cols:' + S.columns,
  })
  if (!S.board.length) {
    grid.appendChild(el('p.v1__empty', { text: t('board.empty') }))
  } else {
    S.board.forEach((id) => grid.appendChild(chartCard(id)))
  }
  return el('main.v1__board', null, [toolbar(), grid])
}

/* ── mount ───────────────────────────────────────────────────────────────── */
window.LAB_VAR[ID] = {
  mount(root) {
    const paint = () => {
      root.textContent = ''
      const page = el('div.v1', null, [header(), el('div.v1__body', null, [rail(), board()])])
      root.appendChild(page)
      if (S.tripDialog) {
        const scrim = el('div.v1__scrim', {
          onclick: (e) => { if (e.target === e.currentTarget) set({ tripDialog: null }) },
        }, [el('div.v1__dialog', { role: 'dialog', 'aria-modal': 'true' },
          [tripDialog(S.tripDialog, () => set({ tripDialog: null }))])])
        root.appendChild(scrim)
      }
      const err = errorDialog()
      if (err) root.appendChild(err)
    }
    paint()
    return { paint }
  },
}

window.LAB_META[ID] = {
  num: '1', name: 'Werkblad',
  tagline: 'Het portaal is een eigen scherm: instellingen als stapels links, een zelf samengesteld grafiekbord rechts.',
  drive:
    'De linkerkolom is de bediening — klap Warmte, Elektriciteit of Transport open. Elke wijziging maakt de ' +
    'resultaten oud; de balk bovenaan zegt dat en de knop Doorrekenen zet het recht. Rechts: “Grafiek ' +
    'toevoegen” opent de zoeklijst, elke kaart heeft eigen knoppen voor breedte, volgorde en verwijderen, ' +
    'en elke kaart kiest zijn eigen venster (jaar, winterweek, zomerweek, dag).',
  why: [
    'Het portaal krijgt het hele venster, net als het origineel. Beide taken van dit scherm — 43 bedieningen ' +
      'zetten én veel grafieken lezen — willen ruimte, en de rechterkolom van 440 px op het hoofdscherm heeft die niet.',
    'Twee vaste resultaatpanelen worden één bord dat je zelf vult. Het origineel had er precies twee, altijd ' +
      'beide zichtbaar, altijd even groot.',
    'Kaarten hebben een eigen periode. Zonder dat is “naast elkaar analyseren” alleen dezelfde grafiek twee keer.',
    'De stapels staan in de leesvolgorde van het origineel (Warmte, Elektriciteit, Transport), maar zijn ' +
      'inklapbaar: een bedrijf zonder wagenpark hoeft geen negen lege voertuigschuiven te tonen.',
    'De NFATO-rij blijft in de capaciteitstabel. Dat getal staat nergens anders in de app, en het is met ' +
      'een + of − geschreven, niet alleen groen of rood.',
    'Een geblokkeerde bediening blijft staan, uitgeschakeld, met de reden ernaast. Een gat dat je kunt lezen, ' +
      'is een gat dat iemand kan dichten.',
  ],
  carries: [
    'Alle 43 bedieningen van UI_company, in acht groepen, inclusief de drie AnyLogic-navigatieknoppen die niet werken.',
    'De capaciteitstabel met fysiek, gecontracteerd en NFATO.',
    'De combobox met de andere aansluitingen van dezelfde eigenaar.',
    'De 7 × 24 rijtijdenconfigurator per voertuigklasse.',
    'Alle 14 grafieken uit results.ts (het origineel bood er 9), met hun perioden, views en dragers.',
    'Pauzeren/activeren, de foutmelding-OK en “Simuleer jaar voor KPI’s” als expliciete doorrekenknop.',
  ],
}
