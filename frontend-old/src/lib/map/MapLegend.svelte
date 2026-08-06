<script>
  // ── DE LEGENDA IS NAAR DE KOPBALK VERHUISD (Auke, 27 juli) ───────────────────────────────────────
  // Dit bestand tekende tot vandaag het LEGENDA-paneeltje dat boven-links OVER de kaart hing. Auke's
  // opdracht: die zwevende bediening verdwijnt en wordt een knop in de kopbalk, naast Lagen, met
  // hetzelfde paneel als uitklap eronder. Dezelfde inhoud, dezelfde swatch-vormen, dezelfde aantallen.
  //
  // WAT ER NOG STAAT. MapView rekent de legenda-groepen uit (alleen zij weet hoeveel panden getekend
  // zijn en welke klassen de kaart schildert) en rendert dit component nog in haar eigen markup.
  // MapView.svelte hoort bij een andere unit en wordt deze sessie niet aangeraakt, dus dit component
  // blijft bestaan — maar het TEKENT NIETS MEER. Het geeft zijn groepen door aan de gedeelde
  // kaart-chrome-state (lib/map/mapChrome.svelte.js), en de kopbalk leest ze daar.
  //
  // De rijen zelf staan in LegendBody.svelte, ongewijzigd uit dit bestand gelicht: één definitie van
  // een legenda-rij, twee mogelijke lezers.
  //
  // OPRUIMING VOOR DE VOLGENDE UNIT (drie regels, in MapView): vervang `<MapLegend groups={…} />`
  // door `$effect(() => publishLegend(legendGroups))` en verwijder dit bestand.
  import { publishLegend } from './mapChrome.svelte.js'

  let { groups = [] } = $props()

  // Opruimen bij het verdwijnen van de kaart: anders blijft de kopbalk de legenda van een kaart
  // tonen die er niet meer is (datasetwissel, portaal open).
  $effect(() => {
    publishLegend(groups)
    return () => publishLegend([])
  })
</script>
