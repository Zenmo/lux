// KENGETALLEN-VARIANTEN — de vergelijkings-schakelaar van issue #150.
//
// De klacht (issue #150): "in certain views and graphs there is a list of key figures/kengetallen, but I need
// to search for them / I do not notice them immediately". Het blok bestaat, het is alleen te licht om op te
// vallen. Dit bestand is GEEN nieuw ontwerp: het is de schakelaar waarmee vijf ontwerpen — het huidige plus
// vier voorstellen — naast elkaar te bekijken zijn, zodat er gekozen kan worden voordat er één in main landt.
//
// REGISTRY-DRIVEN, net als `uimode.svelte.ts`: niets in de app vergelijkt tegen een variant-letterlijk. De
// enige lezer is `components/output/KeyFigures.svelte`, die per variant de bijbehorende component kiest.
// WAAR een variant tekent (boven of onder de grafiek) staat bewust NIET hier maar in de variant zelf, als
// `MY_PLACE`: dan reist dat feit met het bestand mee als de variant naar zijn eigen branch wordt gepromoveerd.
//
// TIJDELIJK VAN OPZET. Zodra de keuze valt, draait `tools/kf-promote.sh <id>` de gekozen variant uit tot de
// enige: dat script verwijdert dit bestand, de schakelaar-component en de vier niet-gekozen takken, en laat
// één ontwerp achter dat naar main kan. Zie `components/output/kf/READ-ME-FIRST.md`.

/** De vijf posities van de schakelaar, in de volgorde waarin de switcher ze toont. */
export const KF_VARIANTS = ['current', 'panel', 'cards', 'hero', 'strip'] as const

export type KfVariant = (typeof KF_VARIANTS)[number]

export interface KfVariantDef {
  readonly id: KfVariant
  /** Korte naam in de schakelaar. */
  readonly name: string
  /** Eén regel: wat dit ontwerp anders doet, en waarom dat het opvallen-probleem zou oplossen. */
  readonly note: string
}

/**
 * De registry — één rij per ontwerp. De vier voorstellen vallen elk op een ANDERE as aan, zodat de
 * vergelijking iets oplevert dat verder gaat dan "welke vind ik mooi":
 *
 *   panel  — GEWICHT:     zelfde vorm, maar op een eigen vlak met rand. Het blok wordt een ding.
 *   cards  — VORM:        elk getal een eigen kaartje, zoals de KpiCard die ScopePanel al gebruikt.
 *   hero   — HIËRARCHIE:  het eerste getal groot, de rest klein eronder. Eén ding om naar te kijken.
 *   strip  — POSITIE:     een band bóven de grafiek in plaats van tekst eronder. Je leest hem eerst.
 *
 * `current` staat er als CONTROLE bij: zonder het huidige ontwerp in dezelfde schakelaar is "valt meer op"
 * een gevoel en geen vergelijking.
 */
export const KF_VARIANT_REGISTRY: readonly KfVariantDef[] = [
  { id: 'current', name: 'Huidig',
    note: 'Zoals het nu is: dunne regels in twee kolommen onder de grafiek. De controle-variant.' },
  { id: 'panel', name: 'Paneel',
    note: 'Zelfde regels, maar op een eigen vlak met rand en accentstreep — het blok wordt een object in plaats van tekst.' },
  { id: 'cards', name: 'Kaarten',
    note: 'Elk kengetal een eigen kaartje met groot cijfer; dezelfde vormtaal als de KpiCard in het scope-paneel.' },
  { id: 'hero', name: 'Uitgelicht',
    note: 'Het eerste kengetal groot uitgelicht, de rest compact ernaast — één getal trekt de blik.' },
  { id: 'strip', name: 'Balk boven',
    note: 'Een band bóven de grafiek in plaats van eronder: je leest de getallen voordat je de grafiek ziet.' },
] as const

const byId: ReadonlyMap<KfVariant, KfVariantDef> = new Map(KF_VARIANT_REGISTRY.map((v) => [v.id, v]))

export function isKfVariant(v: unknown): v is KfVariant {
  return typeof v === 'string' && byId.has(v as KfVariant)
}

export function kfVariantDef(id: KfVariant): KfVariantDef {
  const def = byId.get(id)
  if (!def) throw new Error(`unknown kengetallen variant: ${id}`)
  return def
}

/** De URL-parameter die één variant deelbaar maakt: `?kf=cards`. Zie kf/READ-ME-FIRST.md. */
export const KF_PARAM = 'kf'
const KEY = 'lux-kf-variant'

/**
 * `current` is de default: wie de branch opent zonder parameter ziet EERST het bestaande ontwerp. Dat is
 * bewust — de vergelijking begint bij wat er nu staat, niet bij een voorstel.
 */
export const DEFAULT_KF_VARIANT: KfVariant = 'current'

/** De actieve variant. Zelfde vorm als `themeState` / `langState`, zodat elke lezer vanzelf reactief is. */
export const kfVariantState = $state<{ current: KfVariant }>({ current: DEFAULT_KF_VARIANT })

/**
 * Eenmalig bij het opstarten (App.svelte, naast initTheme/initLang). Volgorde van voorrang:
 *   1. `?kf=<id>` in de URL  — een link naar één ontwerp wint altijd, ook over een eerdere keuze heen,
 *                              anders opent een gedeelde vergelijkings-URL bij de ander in de verkeerde stand.
 *   2. localStorage          — de keuze van vorige keer overleeft een herlaad.
 *   3. `current`             — het bestaande ontwerp.
 */
export function initKfVariant(): void {
  let initial: KfVariant = DEFAULT_KF_VARIANT
  try {
    const fromUrl = new URLSearchParams(window.location.search).get(KF_PARAM)
    if (isKfVariant(fromUrl)) {
      apply(fromUrl)
      return
    }
  } catch { /* ignore */ }
  try {
    const saved = localStorage.getItem(KEY)
    if (isKfVariant(saved)) initial = saved
  } catch { /* ignore */ }
  apply(initial)
}

/** Wissel van ontwerp. Schrijft de keuze in de URL, zodat het adres in de balk altijd te delen is. */
export function setKfVariant(id: KfVariant): void {
  if (id !== kfVariantState.current) apply(id)
}

function apply(id: KfVariant): void {
  kfVariantState.current = id
  try { localStorage.setItem(KEY, id) } catch { /* ignore */ }
  // De URL meeschrijven met `replaceState`: het adres blijft deelbaar, maar de terug-knop wordt geen
  // lijst van variant-wissels. De app herlaadt niet — de wissel is puur CSS en markup.
  try {
    const url = new URL(window.location.href)
    url.searchParams.set(KF_PARAM, id)
    window.history.replaceState(window.history.state, '', url)
  } catch { /* ignore */ }
}
