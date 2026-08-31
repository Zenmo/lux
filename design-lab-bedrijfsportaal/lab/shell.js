/* ===========================================================================
   The page shell — the thin strip above every variant, and the boot.

   The strip is NOT part of any design. It is the lab's own furniture: theme,
   language, a link back to the hub, and the design notes for the variant you
   are looking at. It sits outside the variant's root and is styled with its
   own `.lab-*` classes, so nothing a variant does can leak into it and nothing
   it does leaks into a variant.

   Deep links (they matter — the issue asks for URLs someone can compare with):
     ?theme=dark      open in the dark theme
     ?lang=en         open in English
     ?bare=1          hide the lab strip entirely, for a clean screenshot
     ?notes=1         open the design notes
   =========================================================================== */

import { t, setLang, getLang, LANGS } from './i18n.js'
import { subscribe } from './state.js'
import { el, icon, closePopover, paintFigures } from './widgets.js'
// Side-effect import: it hangs window.LAB_MEASURE off the page. NUMBERS.md quotes what it returns,
// so every number in that file can be re-run by anyone who opens the console here.
import './measure.js'

export const LAB_VAR = {}
export const LAB_META = {}
window.LAB_VAR = LAB_VAR
window.LAB_META = LAB_META

const qs = new URLSearchParams(location.search)

function setTheme(theme) {
  document.documentElement.setAttribute('data-theme', theme)
  try { localStorage.setItem('lab-theme', theme) } catch (e) { /* private window */ }
}
function theme() { return document.documentElement.getAttribute('data-theme') || 'light' }

function notesPanel(meta) {
  const box = el('aside.lab-notes', { id: 'lab-notes', hidden: true, 'aria-label': t('lab.notes') })
  const section = (title, items) => el('section.lab-notes__s', null, [
    el('h3', { text: title }),
    el('ul', null, items.map((i) => el('li', { text: i }))),
  ])
  box.append(
    el('header.lab-notes__h', null, [
      el('h2', { text: meta.name }),
      el('button.lab-b', { type: 'button', onclick: () => toggleNotes(false) },
        [icon('close', 14), el('span', { text: t('lab.notes.close') })]),
    ]),
    el('p.lab-notes__tag', { text: meta.tagline }),
    section(t('lab.drive'), [meta.drive]),
    section(t('lab.why'), meta.why || []),
    section(t('lab.carries'), meta.carries || []),
  )
  return box
}

let notesEl = null
function toggleNotes(on) {
  if (!notesEl) return
  const next = on == null ? notesEl.hidden : !on
  notesEl.hidden = next
  document.documentElement.toggleAttribute('data-notes', !next)
}

function labBar(id, meta) {
  const bar = el('div.lab-bar', { role: 'toolbar', 'aria-label': t('lab.kicker') })
  // The house mark, on a quiet white chip. The teal cut (#007e84) sits at 2.5:1 on the light
  // petrol and the white cut at 2.2:1 on it — neither reads. Recolouring the mark is the one thing
  // you never do to it, so it gets a surface of its own instead, the same in both themes.
  bar.append(
    el('a.lab-home', { href: 'http://localhost:5190/', 'aria-label': 'LUX ' + t('lab.kicker') }, [
      el('img.lab-logo', { src: '/assets/LUX-logo.svg', alt: '' }),
    ]),
    el('span.lab-name', { text: meta.num + ' · ' + meta.name }),
    el('span.lab-warn', { text: t('lab.skeleton') }),
  )
  const right = el('div.lab-right')
  const langSel = el('select.lab-sel', {
    'aria-label': t('lab.lang'),
    onchange: (e) => { setLang(e.target.value); render() },
  }, LANGS.map((l) => el('option', { value: l, selected: getLang() === l, text: l.toUpperCase() })))
  const themeBtn = el('button.lab-b', {
    type: 'button',
    onclick: () => { setTheme(theme() === 'dark' ? 'light' : 'dark'); render() },
  }, [el('span', { text: theme() === 'dark' ? t('lab.theme.light') : t('lab.theme.dark') })])
  const notesBtn = el('button.lab-b', {
    type: 'button', 'aria-controls': 'lab-notes',
    onclick: () => toggleNotes(),
  }, [icon('info', 14), el('span', { text: t('lab.notes') })])
  right.append(langSel, themeBtn, notesBtn)
  bar.appendChild(right)
  return bar
}

let mounted = null
let root = null
let rafPending = false

function render() {
  if (rafPending) return
  rafPending = true
  // The preview browser in this environment does not always fire rAF, so the repaint is
  // scheduled on a timeout too. Whichever lands first wins; the flag makes the other a no-op.
  const run = () => {
    if (!rafPending) return
    rafPending = false
    closePopover()
    // A repaint replaces nodes, so the keyboard would land back at the top of the document
    // on every click. Remember what had focus by id, and put it back afterwards. Anything
    // without an id keeps the old behaviour, which is why every control atom has one.
    const was = document.activeElement && document.activeElement.id
    if (mounted && mounted.paint) mounted.paint()
    if (was) {
      const again = document.getElementById(was)
      if (again && again !== document.activeElement) again.focus({ preventScroll: true })
    }
    // Charts can only be drawn once their box has a width, so they come after the layout —
    // twice, because a card whose column is still settling measures 0 on the first pass.
    paintFigures(root)
    setTimeout(() => paintFigures(root), 60)
  }
  requestAnimationFrame(run)
  setTimeout(run, 16)
}

export function boot(id) {
  const meta = LAB_META[id]
  const mod = LAB_VAR[id]
  if (!mod || !meta) {
    document.body.appendChild(el('p.lab-missing', {
      text: 'Variant "' + id + '" is not registered. Check variants/' + id + '.js',
    }))
    return
  }
  setTheme(qs.get('theme') === 'dark' ? 'dark' : qs.get('theme') === 'light' ? 'light'
    : (() => { try { return localStorage.getItem('lab-theme') || 'light' } catch (e) { return 'light' } })())
  if (qs.get('lang') && LANGS.includes(qs.get('lang'))) setLang(qs.get('lang'))
  document.title = meta.name + ' — ' + t('portal.title')

  const page = el('div.lab-page', { 'data-bare': qs.get('bare') === '1' || null })
  if (qs.get('bare') !== '1') page.appendChild(labBar(id, meta))
  notesEl = notesPanel(meta)
  page.appendChild(notesEl)
  root = el('div.lab-root', { 'data-var': id })
  page.appendChild(root)
  document.body.appendChild(page)
  if (qs.get('notes') === '1') toggleNotes(true)

  mounted = mod.mount(root)
  paintFigures(root)
  setTimeout(() => paintFigures(root), 60)
  subscribe(render)
  window.addEventListener('resize', render)
  window.__LAB_READY = true
}

export { render }
