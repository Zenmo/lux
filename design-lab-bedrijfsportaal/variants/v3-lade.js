/* ===========================================================================
   VARIANT 3 — LADE  ("the drawer")

   THE ARGUMENT. Most visits to a company are a LOOK, not a rebuild. Someone
   clicks a building because they want to know what that building does to the
   grid — and then they click the next building. The original made every one of
   those visits cost a full screen change, both ways. This variant makes the
   cheap visit cheap and lets the expensive one grow into the room it needs.

   WHAT IS NEW AGAINST THE ORIGINAL.
   1. THREE WIDTHS, one button: peek (420 px) → work (760 px) → full. The
      drawer starts at peek with the profile and the capacity table, which is
      what a look is. Nothing is hidden at peek that was reachable before; the
      drawer just does not claim room it is not using.
   2. THE SHELF. Every chart is a chip along the top; a chip is a toggle, not a
      menu. Click it on, it joins the feed; click it off, it leaves. You can
      see at a glance which of the fourteen are on, which is the one thing a
      "+ add" menu can never show. This is the same add/remove mechanism as
      variant 1, made visible instead of hidden behind a button.
   3. THE FEED. Charts stack down, one column at peek, two from work width up.
      A feed scrolls, so "how many charts at once" stops being a question with
      a maximum answer.
   4. THE QUICK BAR. The three settings that move on almost every visit
      (contracted capacity, PV, battery) sit in a sticky strip; the other forty
      live under "Instellingen", one click away. The original gave all 43 the
      same weight, which is why its left column was two metres of sliders.

   WHAT IT DELIBERATELY DOES NOT DO. It never puts two charts side by side at
   peek width — there is no room, and pretending otherwise is how you get a
   200 px chart nobody can read. If side-by-side is the job, widen it, or use
   variant 4.
   =========================================================================== */

import { t, tf } from '../lab/i18n.js'
import { COMPANY, OWNED, GROUPS, STACKS, CHARTS, MODES, COVERAGE } from '../lab/model.js'
import { S, set, addChart, removeChart, setBoard } from '../lab/state.js'
import {
  el, icon, iconButton, controlRow, capacityTable, chartCard, presetRow,
  runBar, coverageNote, tripDialog, pausedNotice, mapBackdrop, errorDialog, pauseButton,
} from '../lab/widgets.js'

const ID = 'v3'
const WIDTHS = ['peek', 'work', 'full']

/* ── head ────────────────────────────────────────────────────────────────── */
function head() {
  const gc = OWNED.find((c) => c.id === S.gc) || OWNED[0]
  const w = S.v3w || 'peek'
  const next = WIDTHS[(WIDTHS.indexOf(w) + 1) % WIDTHS.length]
  return el('header.v3__head', null, [
    el('div.v3__id', null, [
      el('span.v3__kicker', { text: t('portal.title') }),
      el('h1.v3__name', { text: COMPANY.owner }),
      el('span.v3__addr', { text: gc.address }),
    ]),
    el('div.v3__headtools', null, [
      iconButton(next === 'peek' ? 'narrow' : 'wide',
        next === 'peek' ? t('portal.collapse') : t('portal.expand'),
        () => set({ v3w: next })),
      iconButton('close', t('portal.back'), () => {}, { 'data-control': 'button_returnToMainUI' }),
    ]),
    el('div.v3__gc', null, [
      el('label.v3__gclab', { for: 'v3-gc', text: t('portal.selectGc') }),
      el('select.w-combo__i', { id: 'v3-gc', 'data-control': 'cb_selectGC', onchange: (e) => set({ gc: e.target.value }) },
        OWNED.map((c) => el('option', { value: c.id, selected: c.id === S.gc, text: c.label }))),
    ]),
    el('div.v3__cap', null, [capacityTable()]),
  ])
}

/* ── the quick bar: the three that move on nearly every visit ────────────── */
function quick() {
  const off = !S.values.gr_GCisPausedScreenText
  return el('div.v3__quick', null, [
    controlRow('sl_GCCapacityCompany', { disabled: off }),
    controlRow('sl_rooftopPVCompany', { disabled: off }),
    controlRow('sl_batteryCompany', { disabled: off }),
    runBar(),
  ])
}

/* ── the shelf: every chart as a toggle chip ─────────────────────────────── */
function shelf() {
  const box = el('div.v3__shelf', { role: 'group', 'aria-label': t('board.shelf') })
  box.appendChild(el('span.v3__shelflab', { text: t('board.shelf') }))
  MODES.forEach((m) => {
    const grp = el('div.v3__shelfgrp')
    grp.appendChild(el('span.v3__shelfm', null, [icon(m.icon, 12), el('span', { text: t(m.labelKey) })]))
    CHARTS.filter((c) => c.mode === m.id).forEach((c) => {
      const on = S.board.includes(c.id)
      grp.appendChild(el('button.v3__chip', {
        type: 'button', 'aria-pressed': on ? 'true' : 'false',
        onclick: () => (on ? removeChart(c.id) : addChart(c.id)),
      }, [
        icon(on ? 'minus' : 'plus', 12),
        el('span', { text: t('chart.' + c.id) }),
      ]))
    })
    box.appendChild(grp)
  })
  box.appendChild(el('div.v3__shelfsets', null, [
    el('span.v3__shelfm', { text: t('board.preset') }), presetRow(setBoard),
  ]))
  return box
}

/* ── the feed ────────────────────────────────────────────────────────────── */
function feed() {
  const box = el('div.v3__feed', { role: 'region', 'aria-label': t('a11y.boardRegion') })
  if (!S.board.length) box.appendChild(el('p.v3__empty', { text: t('board.empty') }))
  else S.board.forEach((id) => box.appendChild(chartCard(id)))
  return box
}

/* ── the settings section, all 43, in the server's own groups ────────────── */
function settings() {
  const open = S.v3set === true
  const off = !S.values.gr_GCisPausedScreenText
  const head2 = el('button.v3__sethead', {
    type: 'button', 'aria-expanded': open ? 'true' : 'false',
    onclick: () => set({ v3set: !open }),
  }, [
    icon('plug', 14),
    el('span', { text: t('portal.settings') }),
    // How many of the original's controls actually work, as a badge. The full sentence is the
    // accessible name, so a screen reader gets the words and the eye gets the ratio.
    el('span.v3__setn', {
      text: COVERAGE.live + '/' + COVERAGE.total,
      'aria-label': tf('honest.coverage', { live: COVERAGE.live, total: COVERAGE.total }),
    }),
    el('span.v3__chev', { 'data-open': open || null }, [icon('down', 14)]),
  ])
  const wrap = el('section.v3__set', { 'data-open': open || null }, [head2])
  if (!open) return wrap

  const body = el('div.v3__setbody')
  const paused = pausedNotice()
  if (paused) body.appendChild(paused)
  GROUPS.filter((g) => !g.dialog).forEach((g) => {
    const grp = el('section.v3__grp', null, [el('h3.v3__grph', { text: t(g.labelKey) })])
    if (g.id === 'mobility') {
      grp.appendChild(controlRow('sl_mobilityDemandCompanyReduction', { disabled: off }))
      grp.appendChild(controlRow('cb_smartChargingCompany', { disabled: off }))
      STACKS.find((s) => s.id === 'transport').vehicles.forEach((v) => {
        grp.appendChild(el('div.v3__veh', null, [
          el('h4.v3__vehh', null, [
            el('span', { text: t(v.labelKey) }),
            el('span.v3__vehn', { text: tf('veh.count', { n: COMPANY.fleet[v.type] }) }),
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
    body.appendChild(grp)
  })
  body.appendChild(coverageNote())
  wrap.appendChild(body)
  return wrap
}

/* ── mount ───────────────────────────────────────────────────────────────── */
window.LAB_VAR[ID] = {
  mount(root) {
    const paint = () => {
      root.textContent = ''
      const page = el('div.v3', { 'data-w': S.v3w || 'peek' }, [
        mapBackdrop(4907, { dim: true }),
        el('aside.v3__drawer', { 'aria-label': t('portal.title') }, [
          head(), quick(), shelf(), feed(), settings(),
        ]),
      ])
      root.appendChild(page)
      if (S.tripDialog) {
        root.appendChild(el('div.v3__scrim', {
          onclick: (e) => { if (e.target === e.currentTarget) set({ tripDialog: null }) },
        }, [el('div.v3__dialog', { role: 'dialog', 'aria-modal': 'true' },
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
  num: '3', name: 'Lade',
  tagline: 'Een lade naast de kaart die in drie stappen groeit. Grafieken komen van een plank en stapelen als een feed.',
  drive:
    'De lade start smal, naast de kaart. De knop rechtsboven laat hem groeien: smal → werkbreed → volledig. ' +
    'De plank bovenin is de bediening voor grafieken: elke chip is een schakelaar, aan of uit, en je ziet in ' +
    'één oogopslag welke van de veertien aanstaan. Daaronder stapelen de kaarten. De drie schuiven die je ' +
    'bijna altijd nodig hebt staan vast bovenin; de andere veertig staan onder “Instellingen”.',
  why: [
    'De meeste bezoeken aan een bedrijf zijn kijken, niet verbouwen. Smal beginnen kost de kijker niets en ' +
      'de verbouwer één klik.',
    'Een plank van schakelaars laat zien wat aanstaat; een “+ toevoegen”-menu kan dat per definitie niet. ' +
      'Dat is het verschil met variant 1, en het is de reden dat deze variant geen popover heeft.',
    'De feed heeft geen maximum. Twaalf grafieken onder elkaar is een lange pagina, maar het is een pagina — ' +
      'geen raster dat op zeker moment weigert.',
    'De kaart blijft naast de lade klikbaar, dus “volgend bedrijf” is één klik en de lade blijft staan zoals ' +
      'je hem had.',
    'Niet alle 43 bedieningen zijn even belangrijk. Het origineel gaf ze allemaal hetzelfde gewicht; hier ' +
      'staan er drie vast en veertig één klik diep — maar geen enkele is weg.',
  ],
  carries: [
    'Alle 43 bedieningen: drie in de vaste balk, de rest onder Instellingen in de groepen van de server.',
    'De capaciteitstabel met NFATO, direct onder de bedrijfsnaam.',
    'De combobox met de andere aansluitingen van dezelfde eigenaar.',
    'De rijtijdenconfigurator per voertuigklasse.',
    'Alle 14 grafieken als schakelaars op de plank, met hun perioden, views en dragers per kaart.',
    'Doorrekenen in de vaste balk, zodat de knop nooit uit beeld scrolt.',
  ],
}
