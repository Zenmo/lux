<script lang="ts">
  // HET KENGETALLEN-BLOK — de ene plek waar ResultsPanel zijn kengetallen aan afgeeft.
  //
  // Zolang issue #150 loopt is dit bestand een WISSEL: het kiest tussen de vijf ontwerpen in `kf/` op grond
  // van `kfVariantState`. Zodra de keuze valt vervangt `tools/kf-promote.sh <id>` dit bestand door het
  // gekozen variant-bestand, en verdwijnen `kf/`, `kfVariant.svelte.ts` en de schakelaar uit de branch. De
  // aanroep in ResultsPanel verandert daarbij NIET — dat is de reden dat de plek (`above` / `below`) een
  // prop is en geen tak in ResultsPanel: elke variant beslist zelf waar hij tekent, en de andere plek blijft
  // leeg. Zie kf/READ-ME-FIRST.md.
  import type { KfRow, KfPlace } from './keyFigures'
  import { kfVariantState } from '../../kfVariant.svelte'
  import KfCurrent from './kf/KfCurrent.svelte'
  import KfPanel from './kf/KfPanel.svelte'
  import KfCards from './kf/KfCards.svelte'
  import KfHero from './kf/KfHero.svelte'
  import KfStrip from './kf/KfStrip.svelte'

  let { rows, windowWord = '', place, title }: {
    rows: readonly KfRow[]
    windowWord?: string
    place: KfPlace
    title: string
  } = $props()

  // Registry-gestuurd, net als elders in deze app: één tabel, geen if-ketens verspreid over de component.
  const BY_VARIANT = {
    current: KfCurrent,
    panel: KfPanel,
    cards: KfCards,
    hero: KfHero,
    strip: KfStrip,
  } as const

  // De tabel dekt alle vijf de waarden van `KfVariant`, dus dit kan niet mis: een zesde variant zonder rij
  // hierin is een typefout, geen stille terugval op het huidige ontwerp.
  const Variant = $derived(BY_VARIANT[kfVariantState.current])
</script>

<Variant {rows} {windowWord} {place} {title} />
