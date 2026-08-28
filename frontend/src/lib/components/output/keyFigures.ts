// De rij-vorm van het kengetallen-blok, en waar dat blok mag staan.
//
// Dit bestandje is het PERMANENTE deel van issue #150: het overleeft de variantkeuze. De vijf ontwerpen in
// `kf/` lezen alle dezelfde `KfRow[]`, zodat wisselen van ontwerp nooit iets aan de data verandert — precies
// wat een eerlijke vergelijking nodig heeft. ResultsPanel bouwt de rijen (zie `kfRows` daar); een variant
// beslist alleen hoe ze eruitzien.

/** Eén kengetal: een naam, een al opgemaakt getal, en optioneel een eenheid en een verschil-tekst. */
export interface KfRow {
  label: string
  /** Al geformatteerd (fmtMWh / fmt1 / fmtEur / fmtPct) — een variant rekent nooit. */
  value: string
  unit?: string
  /** Verschil t.o.v. de Huidige situatie, inclusief teken. Neutraal getoond: het teken draagt de richting. */
  delta?: string
}

/**
 * Boven of onder de grafiek. ResultsPanel rendert het blok op BEIDE plekken en geeft de sleuf mee; de
 * variant tekent alleen in zijn eigen sleuf en blijft in de andere leeg. Zo kost een variant die verhuist
 * (`strip`) geen enkele wijziging in ResultsPanel — ook niet nadat hij is uitgedraaid naar een eigen branch.
 */
export type KfPlace = 'above' | 'below'
