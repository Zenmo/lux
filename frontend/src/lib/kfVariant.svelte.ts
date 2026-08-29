// KENGETALLEN-VARIANTEN — de vergelijkings-schakelaar van issue #150.
//
// De klacht (issue #150): "in certain views and graphs there is a list of key figures/kengetallen, but I need
// to search for them / I do not notice them immediately". Het blok bestaat, het is alleen te licht om op te
// vallen. Dit bestand is GEEN nieuw ontwerp: het is de schakelaar waarmee de voorstellen naast elkaar te
// bekijken zijn, zodat er gekozen kan worden voordat er één in main landt.
//
// TWEE ONAFHANKELIJKE KEUZES, niet één lijst. Een eerdere ronde had vijf ontwerpen waarvan er één (`strip`)
// boven de grafiek stond en de rest eronder, alsof "hoe het eruitziet" en "waar het staat" hetzelfde ding
// waren. Ze zijn het niet: elk ontwerp kan boven én onder, en welke van de twee beter werkt is precies de
// vraag die issue #150 stelt. Sinds deze ronde is het dus een KRUISPRODUCT — 4 ontwerpen x 2 plekken = 8
// varianten — en kiest de schakelaar ze met twee losse knoppenrijen. `?kf=cards-above` benoemt allebei.
//
// REGISTRY-DRIVEN, net als `uimode.svelte.ts`: niets in de app vergelijkt tegen een variant-letterlijk. De
// enige lezer is `components/output/KeyFigures.svelte`, die het ontwerp naar een component vertaalt en de
// plek als prop doorgeeft.
//
// TIJDELIJK VAN OPZET. Zodra de keuze valt, draait `tools/kf-promote.sh <ontwerp>-<plek>` die combinatie uit
// tot de enige: dat script verwijdert dit bestand, de schakelaar-component en de niet-gekozen ontwerpen, en
// bakt de gekozen plek in de component die overblijft. Zie `components/output/kf/READ-ME-FIRST.md`.

import type { KfPlace } from './components/output/keyFigures'

export type { KfPlace }

/** De vier ontwerpen, in de volgorde waarin de schakelaar ze toont. */
export const KF_DESIGNS = ['current', 'panel', 'cards', 'strip'] as const

export type KfDesign = (typeof KF_DESIGNS)[number]

/** De twee plekken. `below` staat vooraan: dat is waar het blok vandaag staat. */
export const KF_PLACES: readonly KfPlace[] = ['below', 'above'] as const

export interface KfDesignDef {
  readonly id: KfDesign
  /** Korte naam in de schakelaar. */
  readonly name: string
  /** Eén regel: wat dit ontwerp anders doet, en waarom dat het opvallen-probleem zou oplossen. */
  readonly note: string
}

/**
 * De ontwerp-registry — één rij per vorm. De drie voorstellen vallen elk op een ANDERE as aan, zodat de
 * vergelijking iets oplevert dat verder gaat dan "welke vind ik mooi":
 *
 *   panel  — GEWICHT: zelfde vorm, maar op een eigen vlak met rand. Het blok wordt een ding.
 *   cards  — VORM:    elk getal een eigen kaartje, zoals de KpiCard die ScopePanel al gebruikt.
 *   strip  — DICHTHEID: één lage band, label boven getal, in plaats van regels onder elkaar.
 *
 * `current` staat er als CONTROLE bij: zonder het huidige ontwerp in dezelfde schakelaar is "valt meer op"
 * een gevoel en geen vergelijking.
 *
 * De vierde as, POSITIE, zit niet in deze tabel maar in `KF_PLACES` — die geldt voor alle vier.
 */
export const KF_DESIGN_REGISTRY: readonly KfDesignDef[] = [
  { id: 'current', name: 'Huidig',
    note: 'Zoals het nu is: dunne regels in twee kolommen. De controle-variant.' },
  { id: 'panel', name: 'Paneel',
    note: 'Zelfde regels, maar op een eigen vlak met rand en accentstreep — het blok wordt een object in plaats van tekst.' },
  { id: 'cards', name: 'Kaarten',
    note: 'Elk kengetal een eigen kaartje met groot cijfer; dezelfde vormtaal als de KpiCard in het scope-paneel.' },
  { id: 'strip', name: 'Balk',
    note: 'Eén lage band met label boven getal, naast elkaar in plaats van onder elkaar — de compactste van de vier.' },
] as const

const designById: ReadonlyMap<KfDesign, KfDesignDef> = new Map(KF_DESIGN_REGISTRY.map((d) => [d.id, d]))

export function kfDesignDef(id: KfDesign): KfDesignDef {
  const def = designById.get(id)
  if (!def) throw new Error(`unknown kengetallen design: ${id}`)
  return def
}

/** Eén regel over wat een plek doet. De schakelaar zet hem onder de knoppen. */
export const KF_PLACE_NOTE: Readonly<Record<KfPlace, string>> = {
  below: 'Onder de grafiek, waar het blok vandaag staat: je leest het nadat je de grafiek hebt gezien.',
  above: 'Boven de grafiek: de getallen liggen op de route die je toch al aflegt, dus je hoeft er niet naar te zoeken.',
}

/** De naam van een plek in de schakelaar. */
export const KF_PLACE_NAME: Readonly<Record<KfPlace, string>> = { below: 'Onder', above: 'Boven' }

/** Een variant is een ontwerp op een plek: `cards-above`. Beide helften staan in de URL. */
export type KfVariant = `${KfDesign}-${KfPlace}`

export function variantId(design: KfDesign, place: KfPlace): KfVariant {
  return `${design}-${place}`
}

/** Het volledige kruisproduct, ontwerp-eerst — de volgorde waarin READ-ME-FIRST.md ze opsomt. */
export const KF_VARIANTS: readonly KfVariant[] =
  KF_DESIGNS.flatMap((d) => KF_PLACES.map((p) => variantId(d, p)))

function isDesign(v: unknown): v is KfDesign {
  return typeof v === 'string' && designById.has(v as KfDesign)
}

function isPlace(v: unknown): v is KfPlace {
  return v === 'above' || v === 'below'
}

/**
 * `cards-above` -> { design: 'cards', place: 'above' }, of null als het geen geldige combinatie is.
 * Splitst op de LAATSTE koppelstreep, zodat een ontwerpnaam met een streep erin later niet stilletjes breekt.
 */
export function splitVariant(id: unknown): { design: KfDesign; place: KfPlace } | null {
  if (typeof id !== 'string') return null
  const cut = id.lastIndexOf('-')
  if (cut < 0) return null
  const design = id.slice(0, cut)
  const place = id.slice(cut + 1)
  if (!isDesign(design) || !isPlace(place)) return null
  return { design, place }
}

/**
 * De korte namen uit de EERSTE ronde, toen de plek nog aan het ontwerp vastzat. Ze staan in PR #165 en in
 * links die al gedeeld zijn, dus ze blijven werken en wijzen naar de combinatie die ze toen betekenden.
 * `hero` is er niet meer (dat ontwerp is geschrapt) en valt daarom terug op de default — een dode link mag
 * hier stil degraderen naar de controle, want er is niets meer om naartoe te wijzen.
 */
const LEGACY_IDS: Readonly<Record<string, KfVariant>> = {
  current: 'current-below',
  panel: 'panel-below',
  cards: 'cards-below',
  strip: 'strip-above',
}

/** De URL-parameter die één variant deelbaar maakt: `?kf=cards-above`. Zie kf/READ-ME-FIRST.md. */
export const KF_PARAM = 'kf'
const KEY = 'lux-kf-variant'

/**
 * `current-below` is de default: wie de branch opent zonder parameter ziet EERST het bestaande ontwerp op
 * de bestaande plek. Dat is bewust — de vergelijking begint bij wat er nu staat, niet bij een voorstel.
 */
export const DEFAULT_DESIGN: KfDesign = 'current'
export const DEFAULT_PLACE: KfPlace = 'below'

/** De actieve keuze. Zelfde vorm als `themeState` / `langState`, zodat elke lezer vanzelf reactief is. */
export const kfVariantState = $state<{ design: KfDesign; place: KfPlace }>({
  design: DEFAULT_DESIGN,
  place: DEFAULT_PLACE,
})

/** De huidige stand als één id, voor de adresbalk en de schakelaar. */
export function currentVariantId(): KfVariant {
  return variantId(kfVariantState.design, kfVariantState.place)
}

/**
 * Eenmalig bij het opstarten (App.svelte, naast initTheme/initLang). Volgorde van voorrang:
 *   1. `?kf=<id>` in de URL  — een link naar één combinatie wint altijd, ook over een eerdere keuze heen,
 *                              anders opent een gedeelde vergelijkings-URL bij de ander in de verkeerde stand.
 *   2. localStorage          — de keuze van vorige keer overleeft een herlaad.
 *   3. `current-below`       — het bestaande ontwerp op de bestaande plek.
 */
export function initKfVariant(): void {
  try {
    const raw = new URLSearchParams(window.location.search).get(KF_PARAM)
    const parsed = splitVariant(raw) ?? splitVariant(raw ? LEGACY_IDS[raw] : undefined)
    if (parsed) {
      apply(parsed.design, parsed.place)
      return
    }
  } catch { /* ignore */ }
  try {
    const parsed = splitVariant(localStorage.getItem(KEY))
    if (parsed) {
      apply(parsed.design, parsed.place)
      return
    }
  } catch { /* ignore */ }
  apply(DEFAULT_DESIGN, DEFAULT_PLACE)
}

/** Wissel van ontwerp, met dezelfde plek. */
export function setKfDesign(design: KfDesign): void {
  if (design !== kfVariantState.design) apply(design, kfVariantState.place)
}

/** Verhuis het blok, met hetzelfde ontwerp. */
export function setKfPlace(place: KfPlace): void {
  if (place !== kfVariantState.place) apply(kfVariantState.design, place)
}

function apply(design: KfDesign, place: KfPlace): void {
  kfVariantState.design = design
  kfVariantState.place = place
  const id = variantId(design, place)
  try { localStorage.setItem(KEY, id) } catch { /* ignore */ }
  // De URL meeschrijven met `replaceState`: het adres blijft deelbaar, maar de terug-knop wordt geen
  // lijst van variant-wissels. De app herlaadt niet — de wissel is puur CSS en markup.
  try {
    const url = new URL(window.location.href)
    url.searchParams.set(KF_PARAM, id)
    window.history.replaceState(window.history.state, '', url)
  } catch { /* ignore */ }
}
