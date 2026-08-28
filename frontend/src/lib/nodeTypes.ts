// OL_GridNodeType → the string table, in one place.
//
// This map used to sit inside ScopePanel.svelte, which was the only screen that had to name a grid node.
// Issue #151 adds a second (the GridNode pop-up, which names the clicked node AND every child it lists), and
// a second copy of the map is how the two screens start calling the same node different things. Same rows,
// same fallback, one home.
import { t, type LabelKey } from './i18n/labels'

/** OL_GridNodeType (model/OL_GridNodeType.java r.4-10) → label key. */
const NODE_TYPE_KEY: Readonly<Record<string, LabelKey>> = {
  LVLV: 'scope.nodeType.LVLV',
  MVLV: 'scope.nodeType.MVLV',
  MVMV: 'scope.nodeType.MVMV',
  HVMV: 'scope.nodeType.HVMV',
  // GERECONSTRUEERD: HVHV is nieuw in zero_engine@2c87d49; er bestaat nergens een team-authored NL-tekst voor
  // grid-node-types (deze hele map is lux2-eigen), dus deze regel is in dezelfde stijl bijgezet zodat een
  // HVHV-knooppunt geen kale code toont. Geen enkele dataset bevat er vandaag één.
  HVHV: 'scope.nodeType.HVHV',
  HT: 'scope.nodeType.HT',
  // SUBMV is een netlus (MS-ring), geen trafo. Zonder eigen regel viel hij op 'Trafo/station' terug en dan
  // noemt de kop van de pop-up een ring een transformator — precies het onderscheid dat issue #151 vraagt.
  SUBMV: 'scope.nodeType.SUBMV',
}

/** The node type in the active language; an unknown or missing type falls back to the generic word. */
export function nodeTypeName(code: string | null | undefined): string {
  return t((code && NODE_TYPE_KEY[code]) || 'scope.nodeType.fallback')
}
