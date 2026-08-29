<script lang="ts">
  // HET KENGETALLEN-BLOK — de ene plek waar ResultsPanel zijn kengetallen aan afgeeft.
  //
  // Zolang issue #150 loopt is dit bestand een WISSEL: het vertaalt het gekozen ONTWERP naar een component
  // uit `kf/` en geeft de gekozen PLEK als prop door. Die twee keuzes staan los van elkaar — elk ontwerp kan
  // boven én onder de grafiek — en dat kruisproduct is precies wat er te vergelijken valt.
  //
  // Zodra de keuze valt vervangt `tools/kf-promote.sh <ontwerp>-<plek>` dit bestand door het gekozen
  // ontwerp-bestand, met de plek in zijn `homePlace`-default gebakken; `kf/`, `kfVariant.svelte.ts` en de
  // schakelaar verdwijnen dan uit de branch. De aanroep in ResultsPanel verandert daarbij NIET — dat is de
  // reden dat de plek een prop is en geen tak in ResultsPanel: het blok wordt op beide plekken aangeroepen
  // en de component tekent alleen in de zijne. Zie kf/READ-ME-FIRST.md.
  import type { KfRow, KfPlace } from './keyFigures'
  import { kfVariantState } from '../../kfVariant.svelte'
  import KfCurrent from './kf/KfCurrent.svelte'
  import KfPanel from './kf/KfPanel.svelte'
  import KfCards from './kf/KfCards.svelte'
  import KfStrip from './kf/KfStrip.svelte'

  let { rows, windowWord = '', place, title }: {
    rows: readonly KfRow[]
    windowWord?: string
    place: KfPlace
    title: string
  } = $props()

  // Registry-gestuurd, net als elders in deze app: één tabel, geen if-ketens verspreid over de component.
  // De tabel dekt alle vier de waarden van `KfDesign`, dus dit kan niet mis: een vijfde ontwerp zonder rij
  // hierin is een typefout, geen stille terugval op het huidige ontwerp.
  const BY_DESIGN = {
    current: KfCurrent,
    panel: KfPanel,
    cards: KfCards,
    strip: KfStrip,
  } as const

  const Design = $derived(BY_DESIGN[kfVariantState.design])
</script>

<Design {rows} {windowWord} {place} {title} homePlace={kfVariantState.place} />
