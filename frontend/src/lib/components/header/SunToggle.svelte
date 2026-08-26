<script>
  // ── DE ZON-SCHAKELAAR (Auke, 27 juli) ────────────────────────────────────────────────────────────
  // Eén knopje dat de zonverlichting van de kaart HELEMAAL aan of uit zet, en dat standaard UIT staat.
  // Aanleiding: Auke meldt dat de zon flikkert. Zolang dat niet met zekerheid weg is, mag een demo-
  // functie de app niet in de weg zitten: uit betekent hier dat sunLight.js zijn NEUTRALE rij
  // teruggeeft — precies het licht dat de app had vóór de zon-unit — en dat er dus niets aan het licht
  // geschreven wordt dat kan bewegen.
  //
  // KLEUR DRAAGT NIETS (staande regel, Auke is kleurenblind). Aan of uit lees je aan:
  //   1. de VORM van het icoon — de zon staat er los, of met een streep erdoor;
  //   2. `aria-pressed`, dus een schermlezer zegt het hardop;
  //   3. de tooltip in woorden.
  // Het teal-vlak dat de aan-stand erbij krijgt is de VIERDE drager, nooit de enige.
  //
  // De tooltip is een tweetalige letterlijke tekst, geen woordenlijst-rij: labels.ts wordt op dit
  // moment door een andere sessie herschreven (de NL-EN hernoemronde) en dit bestand mag daar niet
  // doorheen fietsen. Staat in de terugmelding als openstaand i18n-werk.
  import { sunClock, toggleSun } from '../../map/sunClock.svelte.js'

  const on = $derived(sunClock.enabled)
  const hint = $derived(on
    ? 'Zonverlichting uit / turn the sun lighting off'
    : 'Zonverlichting aan — dag en nacht over de kaart / turn the sun lighting on')
</script>

<button
  type="button"
  onclick={toggleSun}
  aria-pressed={on}
  data-testid="sun-toggle"
  title={hint}
  aria-label={hint}
  class="grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {on ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
  <!-- Zon boven een horizon: bewust NIET het bolletje-met-stralen van de thema-knop, die ernaast staat
       en iets heel anders doet. Uit = dezelfde tekening met een streep erdoor. -->
  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
       stroke-linecap="round" aria-hidden="true">
    <path d="M12 4v2M5.6 8.6l1.4 1.4M18.4 8.6 17 10M3 18h18M6.5 18a5.5 5.5 0 0 1 11 0" />
    {#if !on}<path d="M4 4l16 16" />{/if}
  </svg>
</button>
