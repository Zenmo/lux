/* ===========================================================================
   The variant list. Read by BOTH the server (to decide which port serves what)
   and the hub page (to draw the cards). One list, so a port and a card can
   never disagree about which design they are showing.

   Adding a variant = one row here + variants/<file>.js + variants/<file>.css.
   Nothing else in the lab needs touching, and `node extract.mjs <id>` will
   pick the new one up on its own.
   =========================================================================== */

export const VARIANTS = [
  {
    id: 'v1', file: 'v1-werkblad', port: 5191,
    name: 'Werkblad',
    nameEn: 'Workbench',
    tagline: [
      'Het portaal is een eigen scherm. Links de instellingen als stapels, rechts een bord met grafiekkaarten die je zelf samenstelt.',
      'The portal is a screen of its own. Settings as stacks on the left, a board of chart cards you compose yourself on the right.',
    ],
  },
  {
    id: 'v2', file: 'v2-overlay', port: 5192,
    name: 'Overlay',
    nameEn: 'Overlay',
    tagline: [
      'Het portaal opent als groot venster over de kaart. Je verliest de kaart niet, en het venster kan naar de balk onderin.',
      'The portal opens as a large window over the map. You never lose the map, and the window can be sent to the dock.',
    ],
  },
  {
    id: 'v3', file: 'v3-lade', port: 5193,
    name: 'Lade',
    nameEn: 'Drawer',
    tagline: [
      'Een brede lade naast de kaart die in drie stappen groeit. Grafieken komen van een plank en stapelen als een feed.',
      'A wide drawer beside the map that grows in three steps. Charts come off a shelf and stack as a feed.',
    ],
  },
  {
    id: 'v4', file: 'v4-vergelijker', port: 5194,
    name: 'Vergelijker',
    nameEn: 'Comparer',
    tagline: [
      'Vergelijken is de indeling zelf: kolommen zijn scenario’s of aansluitingen, rijen zijn grafieken.',
      'Comparison IS the layout: columns are scenarios or connections, rows are charts.',
    ],
  },
]

export const HUB_PORT = 5190
