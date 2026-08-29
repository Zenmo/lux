// WHICH "VEROUDERD RESULTAAT"-ONTWERP STAAT AAN — issue #140, tak FrontendUIfixes_stale-results-140.
//
// HET PROBLEEM. Wie een schuif verzet, verandert de MODELSTAAT (`applyValues`, `recompute=false`), maar de
// grafieken rechts blijven het LAATST DOORGEREKENDE jaar tekenen tot "Jaar doorrekenen" is ingedrukt. Alleen
// het kaartbeeld (View Live) loopt mee. Een gebruiker die dat niet weet, leest de oude grafieken alsof ze bij
// de nieuwe standen horen. Dat mag niet subtiel fout gaan — het moet subtiel ZICHTBAAR zijn, zonder de oude
// grafieken af te schermen: ze blijven leesbaar, klikbaar en zoombaar, precies zoals nu.
//
// WAT DIT BESTAND IS. De issue vraagt om MEERDERE ontwerpen naast elkaar, elk op zijn eigen localhost-URL, en
// om een makkelijke manier om er later één van in een eigen tak te zetten. Dit is dus geen productiekeuze maar
// een VERGELIJKINGSHARNAS: één registry-rij per ontwerp, precies zoals `UI_MODE_REGISTRY` in uimode.svelte.ts,
// met per rij het component dat de chrome tekent. Niets buiten `StaleChrome.svelte` kent de rijen.
//
// DE KEUZE KOMT UIT DE QUERYSTRING, niet uit de hash: App.svelte HERSCHRIJFT `location.hash` bij elke
// slider-beweging (de deelbare dataset/scenario-staat), dus een variant in de hash zou binnen een seconde
// weggeschreven zijn. `?variant=…` blijft staan en is daarmee een echte, deelbare URL per ontwerp.
//
// ÉÉN VARIANT OOGSTEN: zie `tools/pick-stale-variant.mjs` en de README naast de componenten. Het script zet
// `FORCED_VARIANT` hieronder op één id en gooit de rijen, de imports en de bestanden van de rest weg — dat is
// waarom elke rij en elke import op hun eigen regel staan en een `variant-row:` / `variant-import:`-merk dragen.

import type { Component } from 'svelte'
import BadgeVariant from './components/output/stale/BadgeVariant.svelte'      // variant-import: badge
import VeilVariant from './components/output/stale/VeilVariant.svelte'        // variant-import: veil
import BannerVariant from './components/output/stale/BannerVariant.svelte'    // variant-import: banner
import WatermarkVariant from './components/output/stale/WatermarkVariant.svelte' // variant-import: watermark
import FrameVariant from './components/output/stale/FrameVariant.svelte'      // variant-import: frame

/**
 * Vastgezet ontwerp. `null` = de schakelaar en de `?variant=`-parameter beslissen (de vergelijkingstak).
 * `tools/pick-stale-variant.mjs` zet hier één id neer; vanaf dat moment is de schakelaar stil en is er niets
 * meer te kiezen — dat is precies de tak die naar main mag.
 */
export const FORCED_VARIANT: string | null = null

/**
 * Wat elk ontwerp-component krijgt. Alle vijf nemen dezelfde twee props aan — óók de twee die er niets mee
 * doen — zodat `StaleChrome` er één type voor heeft en er nergens een cast nodig is.
 */
export interface StaleChromeProps {
  /** Hoeveel bewerkingen er nog te versturen zijn; 0 betekent "al toegepast, nog niet doorgerekend". */
  count?: number
  /** Dezelfde `runCalculation` als de rekenbalk — voor het ontwerp dat er zijn eigen knop bij zet. */
  oncalculate?: (() => void) | undefined
}

export interface StaleVariantDef {
  /** Het id in de URL: `?variant=<id>`. */
  readonly id: string
  /** Korte naam voor de schakelaar. */
  readonly name: string
  /** Eén zin: wat dit ontwerp DOET, voor wie de vier naast elkaar zet. */
  readonly note: string
  /**
   * Wat er over de resultatenkolom heen komt zodra het beeld verouderd is. `null` = niets: de nulmeting,
   * waarin alleen de gedeelde correctie in de rekenbalk zit en verder alles blijft zoals het was.
   */
  readonly component: Component<StaleChromeProps> | null
}

/**
 * De ontwerpen, in de volgorde waarin de schakelaar ze toont. `baseline` staat vooraan omdat het de
 * NULMETING is: wie het verschil wil zien, moet eerst kunnen zien wat er zonder ontwerp gebeurt.
 *
 * De namen en de notities hieronder zijn ONTWIKKELAARSTEKST — de schakelaar is een vergelijkingsharnas dat
 * nooit meegaat naar main, dus die twee velden staan bewust niet in de string-tabel. Alles wat een ECHTE
 * gebruiker te zien krijgt (elke tekst in de vijf componenten hieronder) loopt wél via `t()`/`tf()`.
 */
export const STALE_VARIANTS: readonly StaleVariantDef[] = [
  { id: 'baseline', name: '0 · Nulmeting', component: null,
    note: 'Geen extra chrome. Alleen de rekenbalk meldt het, zoals nu — zet hier tegenover wat de andere vier toevoegen.' },
  { id: 'badge', name: '1 · Label', component: BadgeVariant,                  // variant-row: badge
    note: 'Een klein amber label "Niet doorgerekend" in de hoek van het resultaat, plus een amber randlijn. Het rustigste van de vijf.' },
  { id: 'veil', name: '2 · Sluier', component: VeilVariant,                   // variant-row: veil
    note: 'Het resultaat wordt ontkleurd en licht gedempt; muis eroverheen (of toetsfocus) maakt het weer scherp. Onmisbaar signaal, niets afgeschermd.' },
  { id: 'banner', name: '3 · Balk', component: BannerVariant,                 // variant-row: banner
    note: 'Een amber strook boven de grafiek met de reden en een eigen "Jaar doorrekenen"-knop. Het luidste van de vijf.' },
  { id: 'watermark', name: '4 · Watermerk', component: WatermarkVariant,      // variant-row: watermark
    note: 'Schuine "VEROUDERD"-tekst achter de grafiek. Altijd zichtbaar, nooit in de weg — het staat ONDER de inhoud.' },
  { id: 'frame', name: '5 · Kader', component: FrameVariant,                  // variant-row: frame
    note: 'Streepjeskader om het resultaat met een vlaggetje linksboven. Leunt op vorm in plaats van op kleur.' },
] as const

const byId: ReadonlyMap<string, StaleVariantDef> = new Map(STALE_VARIANTS.map((v) => [v.id, v]))

export function isStaleVariant(v: unknown): v is string {
  return typeof v === 'string' && byId.has(v)
}

export function staleVariantDef(id: string): StaleVariantDef {
  return byId.get(id) ?? STALE_VARIANTS[0]
}

/** De standaard als de URL niets zegt: de nulmeting, zodat een gewone start van de app niets extra's toont. */
const DEFAULT_VARIANT = STALE_VARIANTS[0].id
const PARAM = 'variant'

/** De actieve keuze. Eén `$state`-object, dezelfde vorm als `langState` en `uiModeState`. */
export const staleVariantState = $state<{ current: string }>({ current: FORCED_VARIANT ?? DEFAULT_VARIANT })

/** Staat er iets te kiezen? Zodra `FORCED_VARIANT` gezet is, niet meer — en verdwijnt de schakelaar. */
export const staleVariantsSelectable: boolean = FORCED_VARIANT === null && STALE_VARIANTS.length > 1

/**
 * Eenmalig bij het opstarten (App.svelte, naast `initTheme()`/`initLang()`): lees `?variant=` uit de URL.
 * Een onbekend id valt terug op de nulmeting in plaats van de app te laten struikelen — een typefout in een
 * gedeelde link hoort een gewoon scherm op te leveren, niet een leeg scherm.
 */
export function initStaleVariant(): void {
  if (FORCED_VARIANT !== null) return
  try {
    const v = new URLSearchParams(location.search).get(PARAM)
    if (isStaleVariant(v)) staleVariantState.current = v
  } catch { /* ignore */ }
}

/**
 * Wissel van ontwerp ZONDER herladen, en schrijf de keuze in de URL zodat de adresbalk altijd de link is die
 * je aan een ander doorgeeft. Herladen zou de sessie met de motor opnieuw opzetten en juist de staat wegdoen
 * (verzette schuiven, verouderd beeld) die je wilt vergelijken.
 */
export function setStaleVariant(id: string): void {
  if (FORCED_VARIANT !== null || !isStaleVariant(id) || id === staleVariantState.current) return
  staleVariantState.current = id
  try {
    const url = new URL(location.href)
    url.searchParams.set(PARAM, id)
    history.replaceState(null, '', url.toString())
  } catch { /* ignore */ }
}

/** De deelbare URL van één ontwerp — wat de schakelaar als `href` gebruikt en de README opsomt. */
export function staleVariantUrl(id: string): string {
  try {
    const url = new URL(location.href)
    url.searchParams.set(PARAM, id)
    return url.toString()
  } catch {
    return `?${PARAM}=${id}`
  }
}
