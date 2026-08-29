// ============================================================================================
// THE COMPARISON LAB — which "verouderd resultaat"-face is on screen (issue #140).
//
// HET PROBLEEM. Wie een schuif verzet, verandert de MODELSTAAT (`applyValues`, `recompute=false`),
// maar de grafieken rechts blijven het LAATST GESIMULEERDE jaar tekenen tot "Jaar simuleren" is
// ingedrukt. Alleen het kaartbeeld (View Live) loopt mee. Sinds #160 zegt de rekenbalk bovenaan het
// scherm wél dát er iets te simuleren valt — maar dat is een uitspraak over de INVOER, bovenaan,
// terwijl de gebruiker onderin rechts naar een grafiek zit te kijken. Wie dat verband niet legt,
// leest die grafiek alsof hij bij de nieuwe standen hoort. Dat moet subtiel ZICHTBAAR zijn op de
// grafieken zelf, zonder ze af te schermen: ze blijven leesbaar, klikbaar en zoombaar.
//
// WAT DIT BESTAND IS. De issue vraagt om MEERDERE ontwerpen naast elkaar, elk op zijn eigen
// localhost-URL, en om een makkelijke manier om er later één van in een eigen tak te zetten. Dit is
// dus geen productiekeuze maar een LAB, gebouwd naar hetzelfde model als dat van #160 (PR #164):
// één registry-rij per ontwerp, `?stalechrome=` in de URL, een picker om te wisselen, en
// `tools/stalechrome-pick.mjs` om er één te oogsten. Niets buiten `StaleChrome.svelte` kent de rijen.
//
// DE KEUZE KOMT UIT DE QUERYSTRING, niet uit de hash: App.svelte HERSCHRIJFT `location.hash` bij elke
// slider-beweging (de deelbare dataset/scenario-staat), dus een keuze in de hash zou binnen een
// seconde weggeschreven zijn. `?stalechrome=…` blijft staan en is een echte, deelbare URL per ontwerp.
//
// ÉÉN ONTWERP OOGSTEN: `node tools/stalechrome-pick.mjs <id>`. Dat script zet `FORCED_FACE` hieronder
// op één id en gooit de rijen, de imports en de bestanden van de rest weg — dáárom staan elke rij en
// elke import op hun eigen regel met een `face-row:` / `face-import:`-merk.
// ============================================================================================

import type { Component } from 'svelte'
import type { StaleChromeViewProps } from './types'
import BadgeFace from './BadgeVariant.svelte'          // face-import: badge
import VeilFace from './VeilVariant.svelte'            // face-import: veil
import BannerFace from './BannerVariant.svelte'        // face-import: banner
import WatermarkFace from './WatermarkVariant.svelte'  // face-import: watermark
import FrameFace from './FrameVariant.svelte'          // face-import: frame

/**
 * Vastgezet ontwerp. `null` = de picker en de `?stalechrome=`-parameter beslissen (de vergelijkingstak).
 * `tools/stalechrome-pick.mjs` zet hier één id neer; vanaf dat moment is de picker stil en valt er niets
 * meer te kiezen — dat is precies de tak die naar main mag.
 */
export const FORCED_FACE: string | null = null

export interface StaleFaceDef {
  /** Het id in de URL: `?stalechrome=<id>`. */
  readonly id: string
  /** Korte naam voor de picker. */
  readonly name: string
  /** Eén zin: wat dit ontwerp DOET, voor wie ze naast elkaar zet. */
  readonly note: string
  /**
   * Wat er over de resultatenkolom heen komt zodra het beeld verouderd is. `null` = niets: de
   * nulmeting, waarin alleen de rekenbalk van #160 het meldt en er aan de grafieken niets verandert.
   */
  readonly component: Component<StaleChromeViewProps> | null
}

/**
 * De ontwerpen, in de volgorde waarin de picker ze toont. `baseline` staat vooraan omdat het de
 * NULMETING is: wie het verschil wil zien, moet eerst kunnen zien wat #160 alléén al doet.
 *
 * De namen en de notities hieronder zijn ONTWIKKELAARSTEKST — de picker is een lab dat nooit meegaat
 * naar main, dus die twee velden staan bewust niet in de string-tabel. Alles wat een ECHTE gebruiker
 * te zien krijgt (elke tekst in de vijf faces) loopt wél via `t()`/`tf()`.
 */
export const STALE_FACES: readonly StaleFaceDef[] = [
  { id: 'baseline', name: '0 · Nulmeting', component: null,
    note: 'Niets op de grafieken. Alleen de rekenbalk van #160 bovenaan meldt het — zet hier tegenover wat de andere vijf toevoegen.' },
  { id: 'badge', name: '1 · Label', component: BadgeFace,            // face-row: badge
    note: 'Een klein amber label "Niet gesimuleerd" op de rand van het resultaat, plus een amber randlijn. Het rustigste van de vijf.' },
  { id: 'veil', name: '2 · Sluier', component: VeilFace,             // face-row: veil
    note: 'Het resultaat wordt ontkleurd en licht gedempt; muis eroverheen (of toetsfocus) maakt het weer scherp. Onmisbaar signaal, niets afgeschermd.' },
  { id: 'banner', name: '3 · Balk', component: BannerFace,           // face-row: banner
    note: 'Amber strook boven de grafiek met de reden en een eigen "Jaar simuleren"-knop. Het luidste — en het enige dat een tweede knop toevoegt.' },
  { id: 'watermark', name: '4 · Watermerk', component: WatermarkFace, // face-row: watermark
    note: 'Schuine "VEROUDERD"-tekst over de grafiek, op 8 % dekking en klik-doorlatend. Altijd zichtbaar, nooit in de weg.' },
  { id: 'frame', name: '5 · Kader', component: FrameFace,            // face-row: frame
    note: 'Streepjeskader om het resultaat met een vlaggetje. Leunt op vorm in plaats van op kleur.' },
] as const

const byId: ReadonlyMap<string, StaleFaceDef> = new Map(STALE_FACES.map((f) => [f.id, f]))

export function isStaleFace(v: unknown): v is string {
  return typeof v === 'string' && byId.has(v)
}

export function staleFaceDef(id: string): StaleFaceDef {
  return byId.get(id) ?? STALE_FACES[0]
}

/** De standaard als de URL niets zegt: de nulmeting, zodat een gewone start van de app niets extra's toont. */
const DEFAULT_FACE = STALE_FACES[0].id
const PARAM = 'stalechrome'

/** De actieve keuze. Eén `$state`-object, dezelfde vorm als `langState` en `uiModeState`. */
export const staleFaceState = $state<{ current: string }>({ current: FORCED_FACE ?? DEFAULT_FACE })

/** Valt er iets te kiezen? Zodra `FORCED_FACE` gezet is, niet meer — en verdwijnt de picker. */
export const staleFacesSelectable: boolean = FORCED_FACE === null && STALE_FACES.length > 1

/**
 * Eenmalig bij het opstarten (App.svelte, naast `initTheme()`/`initLang()`): lees `?stalechrome=` uit
 * de URL. Een onbekend id valt terug op de nulmeting in plaats van de app te laten struikelen — een
 * typefout in een gedeelde link hoort een gewoon scherm op te leveren, niet een leeg scherm.
 */
export function initStaleFace(): void {
  if (FORCED_FACE !== null) return
  try {
    const v = new URLSearchParams(location.search).get(PARAM)
    if (isStaleFace(v)) staleFaceState.current = v
  } catch { /* ignore */ }
}

/**
 * Wissel van ontwerp ZONDER herladen, en schrijf de keuze in de URL zodat de adresbalk altijd de link
 * is die je aan een ander doorgeeft. Herladen zou de sessie met de motor opnieuw opzetten en juist de
 * staat wegdoen (verzette schuiven, verouderd beeld) die je wilt vergelijken.
 */
export function setStaleFace(id: string): void {
  if (FORCED_FACE !== null || !isStaleFace(id) || id === staleFaceState.current) return
  staleFaceState.current = id
  try {
    const url = new URL(location.href)
    url.searchParams.set(PARAM, id)
    history.replaceState(null, '', url.toString())
  } catch { /* ignore */ }
}

/** De deelbare URL van één ontwerp — wat de picker als `href` gebruikt en de README opsomt. */
export function staleFaceUrl(id: string): string {
  try {
    const url = new URL(location.href)
    url.searchParams.set(PARAM, id)
    return url.toString()
  } catch {
    return `?${PARAM}=${id}`
  }
}
