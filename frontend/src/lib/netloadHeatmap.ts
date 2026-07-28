// NETBELASTING HEATMAP — 12 maanden x 24 uur, data-prep + kleurschaal.
//
// Dit is de dataruggegraat van `components/NetloadHeatmap.svelte`. Alles hier is puur: geen DOM behalve de
// tokenlezing voor de as-chrome onderaan, zodat de rekenkern los te testen is.
//
// ---------------------------------------------------------------------------------------------------------------
// BRON — niet uit de screenshots afgeleid maar uit de AnyLogic-broncode zelf.
//
//   C:\dev\remake-capture\zero_results_UI\_alp\Agents\ChartNetbelasting\Code\Functions.java
//     r.575-650  f_makeHeatmapTrafo()    — de 12x24 opbouw + de drie schaalkeuzes
//     r.652-707  f_heatmapColorTrafo()   — de kleurramp, tot op de int-afronding
//     r.709+     f_initHeatmap()         — vult de tegelmatrix (en dekt een dode bug af, zie MEI hieronder)
//   C:\dev\remake-capture\zero_results_UI\_alp\Agents\ChartNetbelasting\Variables.xml r.68-84
//     v_heatmapColorSetting, default = OL_heatmapColorSetting.MAX  -> "Max waarde" is de beginstand
//   C:\dev\remake-capture\zero_results_UI\_alp\Agents\ChartNetbelasting\Levels\Level.level.xml
//     r.10293 / r.10351 / r.10409  — de drie pillen zetten MAX / TRAFO / FIVEKW en hertekenen
//   C:\dev\remake-capture\zero_results_UI\_alp\Agents\UI_Results\AOC.UI_Results.xml r.64-88
//     v_consumptionAssetFlows (8) en v_electricAssetFlows (15) — de categorieënfilters van het origineel
//
// De kleurramp is daarna nog eens tegen de plaatjes GEMETEN (zie `heatmapColor`), dus broncode en pixels
// bevestigen elkaar; het is geen van tweeën een gok.
//
// ---------------------------------------------------------------------------------------------------------------
// AFWIJKING, ÉÉN, EN ZE STAAT OOK OP HET SCHERM.
//
// Het origineel vult elk maand-uur-vakje met de grootste LOSSE elektrische apparaatstroom in dat vakje: het
// loopt over `am_assetFlowsAccumulators_kW` (15 categorieën, verbruik +, opwek -) en houdt per vakje de waarde
// met de grootste absolute waarde over. Het somt de categorieën dus NIET; wie het grootst is, wint.
//
// Die reeksen-per-apparaat serialiseert de engine niet. `/results.assetFlows` levert 7 rijen van
// `{category, integral_MWh}` — jaartotalen, geen tijdreeksen (gemeten 26 jul, engine `zero-headless-phase2`).
// Wat de engine wél per kwartier levert is de NETTO reeks `/results.yearBalance_kW` (35.040 punten).
//
// Deze heatmap gebruikt daarom de netto reeks: per maand-uur-vakje de kwartierwaarde met de grootste absolute
// waarde. Zelfde vakjes, zelfde tekenafspraak (>= 0 afname, < 0 teruglevering), zelfde max-|.|-regel — andere
// grootheid: netto in plaats van grootste losse stroom. Er wordt niets bijverzonnen en niets verzwegen; de
// component zet die ene regel onder het raster. Wil je het origineel exact, dan is er een engine-uitbreiding
// nodig (per-categorie kwartierreeksen) — dat verzoek staat in de returntekst van deze unit.
//
// Terzijde, en het is de reden dat de schaal "Max waarde" hier klopt: het origineel haalt zijn schaalgrens
// ZELF uit de netto reeks (de belastingduurkromme-totaal, `ds_loadDurationCurveTotal_kW`). Voor die grens is
// deze port dus niet afwijkend maar identiek.
//
// ---------------------------------------------------------------------------------------------------------------
// MEI — een bug in de bron die niet afvuurt, en dus niet wordt nagebouwd.
//
// `f_makeHeatmapTrafo` bevat een tegelmatrix waarin de mei-rij `may22` vier keer noemt (r.634): de vakjes voor
// 19, 20 en 21 uur zouden nooit gekleurd worden en 22 uur zou de kleur van 22 uur krijgen na drie overschrijvingen.
// Die literal wordt echter nooit geëvalueerd: hij zit achter `if (v_heatmapTiles == null || length != 12)`, en
// `f_initHeatmap()` (r.709+) heeft de rij wél goed en loopt eerder (aangeroepen op r.523). Gecontroleerd:
// de vormen may19/may20/may21 bestaan (Level.level.xml r.5872/5508/5066) met ontwerp-vulkleur -1 (wit); in
// chrome_7bw5vvwDC5.png zijn die drie vakjes groen, niet wit — de bug is dus dood. Deze port doet alle 24 uren.
//
// Wat WEL levend broncodegedrag is en overgenomen wordt: de vaste dagentabel zonder schrikkeljaar-logica
// (februari altijd 28), precies zoals `monthlyBalanceBuckets` in `charts.ts` die al draagt.

import { cssVar } from './format.js'
import { t, tf } from './i18n/labels.js'
import type { LabelKey } from './i18n/labels.js'

/** De drie pillen boven het raster, in de volgorde van het origineel (Level.level.xml r.10293/10351/10409). */
export type HeatScaleId = 'max' | 'netcap' | 'huis'

export interface HeatScaleDef {
  readonly id: HeatScaleId
  /** The row in the string table that names this pill (A-16 sweep) — read it with `t()`. */
  readonly labelKey: LabelKey
  /** OL_heatmapColorSetting-constante waar deze pil op staat. */
  readonly setting: 'MAX' | 'TRAFO' | 'FIVEKW'
}

/** `v_heatmapColorSetting` staat op MAX bij het opstarten (Variables.xml r.84), dus 'max' is de beginstand. */
export const HEAT_SCALE_DEFAULT: HeatScaleId = 'max'

export const HEAT_SCALES: readonly HeatScaleDef[] = [
  { id: 'max', labelKey: 'heat.scale.max', setting: 'MAX' },
  { id: 'netcap', labelKey: 'heat.scale.netcap', setting: 'TRAFO' },
  { id: 'huis', labelKey: 'heat.scale.huis', setting: 'FIVEKW' },
] as const

/** Maandnamen zoals het origineel ze in de y-as zet (chrome_7bw5vvwDC5.png: Januari … December, van boven af). */
export const heatMonths = (): string[] =>
  Array.from({ length: 12 }, (_, i) => t(`common.month.full.${i + 1}` as LabelKey))

/** Korte vorm voor smalle panelen. */
export const heatMonthsShort = (): string[] =>
  Array.from({ length: 12 }, (_, i) => t(`common.month.short.${i + 1}` as LabelKey).toLowerCase())

/**
 * De zeven rijen van de WEEKPLAAT, maandag boven. Dezelfde afkortingen die `weekOption` in `charts.ts` onder
 * zijn x-as zet (ma…zo), uit dezelfde tabelrijen als de rijtijden-configurator (`company.day.*`).
 */
export const heatWeekDays = (): string[] => [
  t('company.day.mon'), t('company.day.tue'), t('company.day.wed'), t('company.day.thu'),
  t('company.day.fri'), t('company.day.sat'), t('company.day.sun'),
]

/**
 * De dagentabel van `f_makeHeatmapTrafo` (r.606), verbatim: geen schrikkeljaartak, februari dus altijd 28.
 * Som x 24 h / 0,25 h = 35.040 = exact de lengte van `yearBalance_kW` (gemeten), dus er blijft niets liggen.
 */
const DAYS_IN_MONTH: readonly number[] = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31] as const

/** Eén vakje van het raster. */
export interface HeatCell {
  /**
   * De RIJ van het vakje. In de jaarplaat (`monthHourPeakGrid`) is dat de maand, 0 = januari … 11 = december;
   * in de weekplaat (`weekHourPeakGrid`) is het de dag, 0 = maandag … 6 = zondag. Welke van de twee het is
   * zegt de rijenlijst die de optiebouwer meekrijgt (`rowLabels`), zodat één rasterstructuur beide draagt.
   */
  readonly month: number
  /** 0 … 23 */
  readonly hour: number
  /** De kwartierwaarde met de grootste absolute waarde in dit vakje, MET teken. >= 0 afname, < 0 teruglevering. */
  readonly value_kW: number
  /** Hoeveel kwartieren er in dit vakje vielen — 0 betekent: geen data, geen kleur. */
  readonly samples: number
}

export interface HeatGrid {
  /** Rijen x 24 kolommen (uur): 12 rijen in de jaarplaat (maand), 7 in de weekplaat (dag). */
  readonly cells: readonly (readonly HeatCell[])[]
  /** Hoeveel punten van de reeks daadwerkelijk gebruikt zijn. */
  readonly samplesUsed: number
  /** Hoeveel de indeling er verwachtte: 35.040 in de jaarplaat (365 x 24 / resolutie), 672 in de weekplaat. */
  readonly samplesExpected: number
  /** Sterkste teruglevering (meest negatief) en sterkste afname, met hun vakje — voor de leesregel. */
  readonly peakFeedin: HeatCell | null
  readonly peakDelivery: HeatCell | null
}

/**
 * De 12x24-aggregatie, faithful f_makeHeatmapTrafo r.604-627.
 *
 * De maandgrenzen komen uit `round(dagen * 24 / resolutie)` (r.616) en de uurindex uit `(int)((s * res) % 24)`
 * (r.618) — een cast op een positief getal, dus afkappen. Omdat elke maandlengte een veelvoud van 96 kwartieren
 * is, valt de uurindex binnen de maand samen met die over de hele reeks; de aggregatie is dus niet afhankelijk
 * van waar een maand begint. Per vakje blijft de waarde met de grootste |waarde| staan (r.619-622), teken
 * inbegrepen — een gemiddelde zou de piek wegpoetsen die deze plaat juist moet laten zien.
 */
export function monthHourPeakGrid(
  series_kW: readonly number[] | null | undefined,
  timeStep_h: number,
): HeatGrid {
  const ts = series_kW ?? []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const value = Array.from({ length: 12 }, () => new Array<number>(24).fill(0))
  const samples = Array.from({ length: 12 }, () => new Array<number>(24).fill(0))

  let sampleIndex = 0
  let samplesExpected = 0
  for (let m = 0; m < 12; m++) {
    const samplesInMonth = Math.round((DAYS_IN_MONTH[m] * 24) / res) // r.616
    samplesExpected += samplesInMonth
    for (let s = 0; s < samplesInMonth; s++, sampleIndex++) {
      const hour = Math.trunc((s * res) % 24) // r.618, (int)-cast op positief = afkappen
      if (hour < 0 || hour > 23) continue
      const v = ts[sampleIndex]
      // Array-guard, net als monthlyBalanceBuckets: het origineel loopt exact tot 35.040, een deelrun niet.
      if (v == null || !Number.isFinite(v)) continue
      if (samples[m][hour] === 0 || Math.abs(v) > Math.abs(value[m][hour])) value[m][hour] = v // r.619-621
      samples[m][hour]++
    }
  }

  const cells: HeatCell[][] = []
  let peakFeedin: HeatCell | null = null
  let peakDelivery: HeatCell | null = null
  for (let m = 0; m < 12; m++) {
    const row: HeatCell[] = []
    for (let h = 0; h < 24; h++) {
      const cell: HeatCell = { month: m, hour: h, value_kW: value[m][h], samples: samples[m][h] }
      row.push(cell)
      if (cell.samples === 0) continue
      if (cell.value_kW < 0 && (peakFeedin == null || cell.value_kW < peakFeedin.value_kW)) peakFeedin = cell
      if (cell.value_kW >= 0 && (peakDelivery == null || cell.value_kW > peakDelivery.value_kW)) peakDelivery = cell
    }
    cells.push(row)
  }

  return {
    cells,
    samplesUsed: Math.min(sampleIndex, ts.length),
    samplesExpected,
    peakFeedin,
    peakDelivery,
  }
}

/**
 * DE WEEKPLAAT — 7 dagen x 24 uur, uit een weekslice van 672 kwartieren.
 *
 * Waarom deze naast de jaarplaat bestaat: de jaarplaat vraagt een chronologische reeks over het hele jaar, en
 * die heeft de engine alleen voor het HELE GEBIED (`/results.yearBalance_kW`, 35.040 punten). Per aansluiting
 * levert `/scope` twee weekslices — `summerWeek` en `winterWeek`, elk `{production_kW, consumption_kW}` van
 * 672 punten — en die zijn wél chronologisch: 7 dagen x 24 uur x 4 kwartieren, maandag eerst
 * (`RapidRunSerializer.java` r.572-579; `weekOption` in charts.ts zet er ma…zo onder). Uit 672 punten in
 * tijdsvolgorde is een dag-uur-vak exact af te lezen — dat is geen schatting maar dezelfde meting, anders
 * ingedeeld.
 *
 * NETTO = VERBRUIK - PRODUCTIE, de tekenafspraak van de rest van deze plaat en van `weekOption`:
 * >= 0 is afname van het net, < 0 is teruglevering aan het net.
 *
 * Per vakje blijft, net als in `monthHourPeakGrid` (r.619-622 van de bron), de kwartierwaarde met de GROOTSTE
 * absolute waarde staan, teken inbegrepen — een gemiddelde zou de piek wegpoetsen die deze plaat laat zien.
 */
export function weekHourPeakGrid(
  consumption_kW: readonly number[] | null | undefined,
  production_kW: readonly number[] | null | undefined,
  timeStep_h: number,
): HeatGrid {
  const cons = consumption_kW ?? []
  const prod = production_kW ?? []
  const res = timeStep_h > 0 ? timeStep_h : 0.25
  const perHour = Math.max(1, Math.round(1 / res))   // 4 kwartieren per uur
  const perDay = perHour * 24                        // 96 kwartieren per dag
  const samplesExpected = perDay * 7                 // 672 — de lengte die de engine levert

  const value = Array.from({ length: 7 }, () => new Array<number>(24).fill(0))
  const samples = Array.from({ length: 7 }, () => new Array<number>(24).fill(0))

  let samplesUsed = 0
  for (let i = 0; i < samplesExpected; i++) {
    const c = cons[i]
    const p = prod[i]
    const cOk = c != null && Number.isFinite(c)
    const pOk = p != null && Number.isFinite(p)
    // Array-guard zoals in de jaarplaat: een deelreeks vult minder vakjes in plaats van nullen te verzinnen.
    if (!cOk && !pOk) continue
    const v = (cOk ? (c as number) : 0) - (pOk ? (p as number) : 0)
    const day = Math.floor(i / perDay)
    const hour = Math.floor((i % perDay) / perHour)
    if (day < 0 || day > 6 || hour < 0 || hour > 23) continue
    if (samples[day][hour] === 0 || Math.abs(v) > Math.abs(value[day][hour])) value[day][hour] = v
    samples[day][hour]++
    samplesUsed++
  }

  const cells: HeatCell[][] = []
  let peakFeedin: HeatCell | null = null
  let peakDelivery: HeatCell | null = null
  for (let d = 0; d < 7; d++) {
    const row: HeatCell[] = []
    for (let h = 0; h < 24; h++) {
      const cell: HeatCell = { month: d, hour: h, value_kW: value[d][h], samples: samples[d][h] }
      row.push(cell)
      if (cell.samples === 0) continue
      if (cell.value_kW < 0 && (peakFeedin == null || cell.value_kW < peakFeedin.value_kW)) peakFeedin = cell
      if (cell.value_kW >= 0 && (peakDelivery == null || cell.value_kW > peakDelivery.value_kW)) peakDelivery = cell
    }
    cells.push(row)
  }

  return { cells, samplesUsed, samplesExpected, peakFeedin, peakDelivery }
}

/** Wat de gekozen pil als 100 % neemt, plus of dat een gemeten of een geschat getal is. */
export interface HeatScaleRef {
  readonly id: HeatScaleId
  readonly label: string
  /** De noemer in kW. `null` = de pil kan niet gevuld worden; dan géén raster, maar een geschreven regel. */
  readonly ref_kW: number | null
  /** Is deze noemer een gemeten waarde uit de bron, of een aanname van de engine? */
  readonly known: boolean
  /** Eén regel: waar dit getal vandaan komt. Gaat onder het raster. */
  readonly provenance: string
  /** Gezet wanneer `ref_kW` null is: waarom deze schaal niets kan tonen. */
  readonly blocked: string | null
}

/** De velden van `/results.netLoad` (en `/scope.netLoad`) die deze plaat nodig heeft. */
export interface HeatNetLoad {
  contractedDeliveryCapacity_kW?: number | null
  deliveryCapacityKnown?: boolean | null
  peakDelivery_kW?: number | null
  peakFeedin_kW?: number | null
}

/**
 * De schaalgrens per pil, faithful f_makeHeatmapTrafo r.585-598.
 *
 *  • MAX    -> `max(max(0, LDC.getYMax()), abs(min(0, LDC.getYMin())))`. De engine serveert diezelfde twee
 *              uitersten al als `netLoad.peakDelivery_kW` / `peakFeedin_kW`; gemeten 26 jul kloppen die tot
 *              zes decimalen met de uitersten van `yearBalance_kW` (7155,689424 en 20304,491058), dus dit is
 *              hetzelfde getal langs een kortere weg. Zonder netLoad valt hij terug op de reeks zelf.
 *  • TRAFO  -> `connectionMetaData.getContractedDeliveryCapacity_kW()`. Let op: op gebiedsniveau meldt de
 *              engine `deliveryCapacityKnown: false`, dan is het een aanname en zégt het label dat ook.
 *  • FIVEKW -> 5. Een constante in de bron (r.588), geen meting.
 */
export function heatScaleRef(
  id: HeatScaleId,
  netLoad: HeatNetLoad | null | undefined,
  grid: HeatGrid | null,
): HeatScaleRef {
  const lk = HEAT_SCALES.find((s) => s.id === id)?.labelKey
  const label = lk ? t(lk) : id

  if (id === 'huis') {
    return {
      id, label, ref_kW: 5, known: true, blocked: null,
      provenance: t('heat.prov.huis'),
    }
  }

  if (id === 'netcap') {
    const cap = netLoad?.contractedDeliveryCapacity_kW
    if (cap == null || !Number.isFinite(cap) || cap <= 0) {
      return {
        id, label, ref_kW: null, known: false,
        provenance: '',
        blocked: t('heat.blocked.netcap'),
      }
    }
    const known = netLoad?.deliveryCapacityKnown === true
    return {
      id, label, ref_kW: cap, known, blocked: null,
      provenance: tf(known ? 'heat.prov.netcapKnown' : 'heat.prov.netcapEstimated', { cap: fmtKW(cap) }),
    }
  }

  // 'max'
  const pd = numOrNull(netLoad?.peakDelivery_kW)
  const pf = numOrNull(netLoad?.peakFeedin_kW)
  let ref: number | null = null
  let how = ''
  if (pd != null || pf != null) {
    ref = Math.max(Math.max(0, pd ?? 0), Math.abs(Math.min(0, -(pf ?? 0))))
    how = t('heat.how.fromCurve')
  } else if (grid) {
    let hi = 0
    for (const row of grid.cells) for (const c of row) if (c.samples > 0) hi = Math.max(hi, Math.abs(c.value_kW))
    ref = hi > 0 ? hi : null
    how = t('heat.how.fromGrid')
  }
  if (ref == null || ref <= 0) {
    return {
      id, label, ref_kW: null, known: false, provenance: '',
      blocked: t('heat.blocked.allZero'),
    }
  }
  return { id, label, ref_kW: ref, known: true, blocked: null, provenance: tf('heat.prov.max', { ref: fmtKW(ref), how }) }
}

function numOrNull(v: number | null | undefined): number | null {
  return v != null && Number.isFinite(v) ? v : null
}

/** Nederlandse duizendscheiding, kW erachter. */
export function fmtKW(v: number): string {
  return `${Math.round(v).toLocaleString('nl-NL')} kW`
}

/**
 * EXACTE PORT van `f_heatmapColorTrafo` (Functions.java r.652-707). De Java-cast `(int)` op een positief
 * getal kapt af, dus `Math.trunc`, niet `Math.round`.
 *
 * Twee takken, op het TEKEN van de waarde:
 *   value >= 0 (afname)         wit -> geel -> oranje -> rood -> donkerrood
 *   value <  0 (teruglevering)  wit -> groen -> blauw -> donkerblauw
 * en in beide takken loopt t = |waarde| / noemer, afgekapt op 1,2 — alles boven de noemer landt dus in de
 * verzadigde eindkleur.
 *
 * GEMETEN TEGEN DE PLAATJES (26 jul, mediaan van een 9x9-blokje per vakje, 288 vakjes per plaat):
 *   chrome_VgpVcDE14k.png ("5 kW huis")     288/288 vakjes exact #00007F. Port: t >= 1,2 -> b = trunc(255 x 0,5)
 *                                           = 127 -> #00007F. Klopt, en het bevestigt dat elk vakje in dit
 *                                           gebied negatief is (opwek overheerst) — anders was het donkerrood.
 *   chrome_qmJXWmlNVE.png ("Netcapaciteit") 114/288 vakjes exact #0000FF. Port: 0,9 <= t < 1,0 -> #0000FF.
 *   chrome_7bw5vvwDC5.png ("Max waarde")    o.a. #00D32B (59x). Port: t = 0,569 -> g = trunc(255 x 0,8275)
 *                                           = 211 = 0xD3, b = trunc(255 x 0,1725) = 43 = 0x2B. Klopt.
 * In alle drie de platen was g + b = 254 en r = 0 — de groen->blauw-tak, byte voor byte zoals de bron rekent.
 *
 * Geeft `null` als er geen noemer is: geen kleur is het eerlijke antwoord, geen grijs dat een waarde suggereert.
 */
export function heatmapColor(value_kW: number, ref_kW: number | null): string | null {
  if (ref_kW == null || !(ref_kW > 0) || !Number.isFinite(value_kW)) return null
  let r: number, g: number, b: number
  if (value_kW >= 0) {
    const t = Math.min(value_kW / ref_kW, 1.2) // r.657
    if (t < 0.5) {            // wit -> geel
      r = 255; g = 255; b = Math.trunc(255 * (1 - t / 0.5))
    } else if (t < 0.9) {     // geel -> oranje
      r = 255; g = Math.trunc(255 * (1 - ((t - 0.5) / 0.4) * 0.5)); b = 0
    } else if (t < 1.0) {     // oranje -> rood
      r = 255; g = Math.trunc(128 * (1 - (t - 0.9) / 0.1)); b = 0
    } else {                  // rood -> donkerrood
      r = Math.trunc(255 * (1 - Math.min((t - 1.0) / 0.2, 1.0) * 0.5)); g = 0; b = 0
    }
  } else {
    const t = Math.min(Math.abs(value_kW) / ref_kW, 1.2) // r.681
    if (t < 0.5) {            // wit -> groen
      r = Math.trunc(255 * (1 - t / 0.5)); g = 255; b = Math.trunc(255 * (1 - t / 0.5))
    } else if (t < 0.9) {     // groen -> blauw
      r = 0; g = Math.trunc(255 * (1 - (t - 0.5) / 0.4)); b = Math.trunc((255 * (t - 0.5)) / 0.4)
    } else if (t < 1.0) {     // blauw
      r = 0; g = 0; b = 255
    } else {                  // donkerblauw
      r = 0; g = 0; b = Math.trunc(255 * (1 - Math.min((t - 1.0) / 0.2, 1.0) * 0.5))
    }
  }
  return `#${hex2(r)}${hex2(g)}${hex2(b)}`
}

function hex2(v: number): string {
  return Math.max(0, Math.min(255, v)).toString(16).padStart(2, '0')
}

/**
 * Is dit vakje licht genoeg dat zwarte letters erop leesbaar zijn? Relatieve luminantie (WCAG), niet de hue —
 * zo blijft het teken in de cel leesbaar zonder van kleur af te hangen.
 */
export function heatCellTextIsDark(fill: string | null): boolean {
  if (!fill || fill.length !== 7) return true
  const c = [1, 3, 5].map((i) => {
    const s = parseInt(fill.slice(i, i + 2), 16) / 255
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4)
  })
  return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2] > 0.42
}

// ---------------------------------------------------------------------------------------------------------------
// LEGENDA — woorden en getallen, niet kleur alleen.
//
// Auke is kleurenblind, en deze ramp is daar het schoolvoorbeeld van: de GROOTTE zit in de lichtheid (wit = niets,
// verzadigd = vol), en dat is kleurenblind-veilig omdat lichtheid geen kleurkanaal is. Het TEKEN zit alleen in de
// kleurfamilie — groen/blauw tegen geel/rood — en dat is precies de rood-groenverwarring. Daarom draagt elk vakje
// ook een '+' of '-' (zie de component) en noemt elke band hieronder haar eigen woorden en getallen.

export interface HeatBand {
  /** 'feedin' (waarde < 0) of 'delivery' (waarde >= 0). */
  readonly sign: 'feedin' | 'delivery'
  /** Onder- en bovengrens als fractie van de noemer; `toPct` null = "en hoger". */
  readonly fromPct: number
  readonly toPct: number | null
  /** Voorbeeldkleur midden in de band, uit dezelfde functie als de vakjes. */
  readonly color: string
  /** Woorden: wat deze band betekent. */
  readonly words: string
  /** Getallen: het kW-bereik van deze band bij de huidige noemer. */
  readonly range: string
}

/** De vier banden per teken, met hun kW-grenzen bij deze noemer. Knikpunten uit de bron: 0,5 / 0,9 / 1,0 / 1,2. */
export function heatBands(ref_kW: number | null): readonly HeatBand[] {
  if (ref_kW == null || !(ref_kW > 0)) return []
  const kw = (p: number) => Math.round(ref_kW * p).toLocaleString('nl-NL')
  const band = (
    sign: 'feedin' | 'delivery', fromPct: number, toPct: number | null, at: number, words: string,
  ): HeatBand => ({
    sign,
    fromPct,
    toPct,
    color: heatmapColor(sign === 'feedin' ? -ref_kW * at : ref_kW * at, ref_kW) ?? '#ffffff',
    words,
    range: toPct == null
      ? `vanaf ${kw(fromPct)} kW`
      : `${kw(fromPct)} – ${kw(toPct)} kW`,
  })
  return [
    band('delivery', 1.0, null, 1.25, t('heat.band.deliveryOver')),
    band('delivery', 0.9, 1.0, 0.95, t('heat.band.deliveryJustUnder')),
    band('delivery', 0.5, 0.9, 0.7, t('heat.band.deliveryOverHalf')),
    band('delivery', 0, 0.5, 0.25, t('heat.band.deliveryToHalf')),
    band('feedin', 0, 0.5, 0.25, t('heat.band.feedinToHalf')),
    band('feedin', 0.5, 0.9, 0.7, t('heat.band.feedinOverHalf')),
    band('feedin', 0.9, 1.0, 0.95, t('heat.band.feedinJustUnder')),
    band('feedin', 1.0, null, 1.25, t('heat.band.feedinOver')),
  ]
}

/** Welke banden in dit raster daadwerkelijk voorkomen — een legenda die kleuren toont die er niet zijn, liegt. */
export function heatBandsPresent(grid: HeatGrid | null, ref_kW: number | null): readonly HeatBand[] {
  const all = heatBands(ref_kW)
  if (!grid || ref_kW == null || !(ref_kW > 0)) return all
  return all.filter((b) => {
    for (const row of grid.cells) {
      for (const c of row) {
        if (c.samples === 0) continue
        const isFeedin = c.value_kW < 0
        if ((b.sign === 'feedin') !== isFeedin) continue
        const t = Math.abs(c.value_kW) / ref_kW
        if (t >= b.fromPct && (b.toPct == null ? true : t < b.toPct)) return true
      }
    }
    return false
  })
}

// ---------------------------------------------------------------------------------------------------------------
// ECHARTS-OPTIE — native heatmap-serie.

/** Hoe een vakje zijn tekst draagt: het teken (kleurenblind-vangnet) of de hele waarde. */
export type HeatCellText = 'sign' | 'value'

function chartFont(): number {
  const v = parseFloat(cssVar('--lux-text-xs') || '')
  return Number.isFinite(v) && v > 0 ? v : 12
}

/** kW compact: MW met één decimaal zodra het duizenden worden, anders hele kW. */
export function fmtCompact(v: number): string {
  const a = Math.abs(v)
  if (a >= 1000) return `${(v / 1000).toLocaleString('nl-NL', { maximumFractionDigits: 1 })} MW`
  return `${Math.round(v).toLocaleString('nl-NL')} kW`
}

export interface HeatOptionArgs {
  readonly grid: HeatGrid
  readonly ref: HeatScaleRef
  /** Tekst in de vakjes. Bij 'sign' alleen '+'/'-', bij 'value' de waarde compact. */
  readonly cellText: HeatCellText
  /** Breedte van het paneel in px; bepaalt of er nog tekst in een vakje past. */
  readonly widthPx: number
  /**
   * De namen van de rijen, van boven naar beneden. Weggelaten = de twaalf maanden van de jaarplaat, dus elke
   * bestaande aanroep blijft ongewijzigd werken; de weekplaat geeft hier haar zeven dagnamen mee.
   */
  readonly rowLabels?: readonly string[]
  /** Ruimte links voor die namen, in px. Weggelaten = de 78 px die de maandnamen nodig hebben. */
  readonly gridLeft?: number
}

/** Ruimte links voor de maandnamen; ook de component rekent hiermee, vandaar één constante. */
const GRID_LEFT = 78

/** Ruimte links voor de zeven dagafkortingen (ma…zo) van de weekplaat — die zijn een stuk korter. */
export const HEAT_WEEK_GRID_LEFT = 34

/** Hoe breed één vakje wordt bij deze paneelbreedte. */
export function heatCellWidth(widthPx: number, gridLeft: number = GRID_LEFT): number {
  return Math.max(0, (widthPx - gridLeft - 12) / 24)
}

/**
 * Past de gevraagde tekst nog in een vakje? Eén regel voor zowel de optiebouwer als de component, zodat het
 * schakelaartje in de component nooit een dode knop is: past het niet, dan zégt de component dat.
 * Een teken is één letter (>= 13 px), een waarde als "-20,3 MW" heeft er ruim veertig nodig.
 */
export function heatCellTextFits(
  widthPx: number, cellText: HeatCellText, gridLeft: number = GRID_LEFT,
): boolean {
  const w = heatCellWidth(widthPx, gridLeft)
  return cellText === 'value' ? w >= 40 : w >= 13
}

/**
 * Een kleurenlijst langs de ECHTE ramp, van -noemer (links) naar +noemer (rechts), voor de `visualMap` hieronder.
 * Wordt alleen gebruikt als terugvaloptie; de vakjes krijgen hun kleur per stuk uit `heatmapColor`.
 */
function rampStops(ref_kW: number, n = 41): string[] {
  const out: string[] = []
  for (let i = 0; i < n; i++) {
    const v = -ref_kW + (2 * ref_kW * i) / (n - 1)
    out.push(heatmapColor(v, ref_kW) ?? '#ffffff')
  }
  return out
}

/**
 * De optie voor een native ECharts `heatmap`-serie.
 *
 * De kleur van een vakje komt PER VAKJE uit `heatmapColor`, want de ramp van het origineel is per teken een
 * andere piecewise functie met een harde witte bodem; een `visualMap` interpoleert in zijn eigen ruimte en zou
 * die knikpunten afronden. Per-vakje `itemStyle.color` wint van de visualMap-kleur (gemeten: zie hieronder), dus
 * de exacte port blijft de baas.
 *
 * ER MOET TOCH EEN `visualMap` IN, en dat is geen sierstuk: ECharts 6 gooit in HeatmapView.render
 * (node_modules/echarts/lib/chart/heatmap/HeatmapView.js r.109-113) `Error: Heatmap must use with visualMap`
 * zodra een heatmap-serie geen visualMap heeft die hem als doel heeft. Die throw zit achter
 * `process.env.NODE_ENV !== 'production'`, dus zonder deze component-regel zou de plaat in de dev-server
 * stukslaan en in een productiebuild wél werken — precies de fout die je niet wilt vinden op een demo.
 * Gemeten 26 jul met de echte echarts 6.1.0 in SSR/SVG-modus: zonder visualMap gooit hij, met de visualMap
 * hieronder rendert hij, en de 288 rect-vulkleuren zijn dan byte-voor-byte gelijk aan `heatmapColor`.
 * Hij staat op `show: false` omdat de legenda onder het raster het werk in woorden en getallen doet.
 *
 * Januari staat boven (`inverse: true` op een category-y-as), zoals in chrome_7bw5vvwDC5.png.
 */
export function netloadHeatmapOption(args: HeatOptionArgs) {
  const { grid, ref, cellText, widthPx } = args
  const rowLabels = args.rowLabels ?? heatMonths()
  const fs = chartFont()
  const text = cssVar('--lux-text') || '#1d1d1b'
  const faint = cssVar('--lux-text-faint') || '#6a6862'
  const border = cssVar('--lux-border') || '#cfe1e0'

  // Past er nog tekst in? Rasterbreedte = paneel min de rijnamenkolom en een marge, gedeeld door 24.
  const left = args.gridLeft ?? GRID_LEFT
  const cellW = heatCellWidth(widthPx, left)
  const showText = heatCellTextFits(widthPx, cellText, left)

  const data = [] as Array<Record<string, unknown>>
  for (const row of grid.cells) {
    for (const c of row) {
      if (c.samples === 0) continue // geen data = geen vakje, geen kleur
      const fill = heatmapColor(c.value_kW, ref.ref_kW)
      data.push({
        value: [c.hour, c.month, c.value_kW],
        itemStyle: { color: fill ?? 'transparent', borderColor: border, borderWidth: 0.5 },
        label: {
          show: showText,
          color: heatCellTextIsDark(fill) ? '#1d1d1b' : '#ffffff',
          fontSize: Math.max(9, fs - 3),
          formatter: () => (cellText === 'value'
            ? `${c.value_kW < 0 ? '-' : '+'}${fmtCompact(Math.abs(c.value_kW))}`
            : (c.value_kW < 0 ? '-' : '+')),
        },
      })
    }
  }

  return {
    animation: false,
    textStyle: { fontFamily: 'inherit', color: text, fontSize: fs },
    grid: { left, right: 12, top: 10, bottom: 34 },
    tooltip: {
      trigger: 'item',
      backgroundColor: cssVar('--lux-overlay') || '#ffffff',
      borderColor: cssVar('--lux-border-strong') || '#55554f',
      textStyle: { color: text, fontSize: fs },
      formatter: (p: { value: [number, number, number] }) => {
        const [h, m, v] = p.value
        const pct = ref.ref_kW ? (Math.abs(v) / ref.ref_kW) * 100 : null
        const woord = t(v < 0 ? 'common.feedin' : 'common.offtake')
        const hh = `${String(h).padStart(2, '0')}:00 – ${String((h + 1) % 24).padStart(2, '0')}:00`
        const lines = [
          `<b>${rowLabels[m] ?? ''}</b>, ${hh}`,
          tf('heat.tooltipValue', { word: woord, kW: Math.round(Math.abs(v)).toLocaleString('nl-NL') }),
        ]
        if (pct != null) {
          // Bij "5 kW huis" loopt een percentage in de honderdduizenden ("406.090 %") en dan zegt het niets meer;
          // vanaf duizend procent is het veelvoud de leesbare vorm. Zelfde getal, andere eenheid.
          const est = ref.known ? '' : t('heat.estimatedSuffix')
          // Niet lowercasen: dat maakt van "5 kW huis" een "5 kw huis", en kW is een eenheid.
          lines.push(pct >= 1000
            ? tf('heat.tooltipMultiple', { x: (pct / 100).toLocaleString('nl-NL', { maximumFractionDigits: 0 }), label: ref.label, est })
            : tf('heat.tooltipPercent', { pct: pct.toLocaleString('nl-NL', { maximumFractionDigits: pct >= 100 ? 0 : 1 }), label: ref.label, est }))
        }
        lines.push(`<span style="opacity:.7">${t('heat.strongestInCell')}</span>`)
        return lines.join('<br>')
      },
    },
    xAxis: {
      type: 'category',
      data: Array.from({ length: 24 }, (_, h) => String(h)),
      name: t('heat.axisHourOfDay'),
      nameLocation: 'middle',
      nameGap: 22,
      nameTextStyle: { color: faint, fontSize: fs },
      axisLine: { lineStyle: { color: border } },
      axisTick: { show: false },
      axisLabel: { color: faint, fontSize: Math.max(9, fs - 2), interval: cellW >= 16 ? 0 : 1 },
      splitArea: { show: false },
    },
    yAxis: {
      type: 'category',
      // Januari boven, december onder — de leesrichting van het origineel; in de weekplaat maandag boven.
      data: rowLabels,
      inverse: true,
      axisLine: { lineStyle: { color: border } },
      axisTick: { show: false },
      axisLabel: { color: faint, fontSize: Math.max(9, fs - 2) },
      splitArea: { show: false },
    },
    // Verplicht voor een heatmap-serie (zie de kop van deze functie). Onzichtbaar, en zijn kleurenlijst volgt
    // dezelfde ramp, zodat ook de terugvalweg geen andere plaat oplevert.
    visualMap: {
      show: false,
      type: 'continuous',
      seriesIndex: 0,
      dimension: 2,
      min: -(ref.ref_kW ?? 1),
      max: ref.ref_kW ?? 1,
      inRange: { color: rampStops(ref.ref_kW ?? 1) },
    },
    series: [{
      type: 'heatmap',
      data,
      progressive: 0,
      emphasis: { itemStyle: { borderColor: cssVar('--lux-text') || '#1d1d1b', borderWidth: 1.5 } },
    }],
  }
}

/**
 * Dezelfde optiebouwer, met de weekplaat haar eigen rijen: ma…zo boven elkaar en een smallere naamkolom.
 * Eén implementatie voor beide platen, zodat kleur, tooltip, tekst-in-vakje en visualMap nooit uiteenlopen.
 */
export function weekHeatmapOption(args: Omit<HeatOptionArgs, 'rowLabels' | 'gridLeft'>) {
  return netloadHeatmapOption({ ...args, rowLabels: heatWeekDays(), gridLeft: HEAT_WEEK_GRID_LEFT })
}
