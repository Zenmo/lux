<script>
  // ── DE ZON-SCHAKELAAR ────────────────────────────────────────────────────────────────────────────
  // Eén knopje dat de zonverlichting van de kaart HELEMAAL aan of uit zet, en dat standaard UIT staat.
  // Uit betekent hier dat sunLight.js zijn NEUTRALE rij teruggeeft — precies het licht dat de app had
  // vóór de zon-unit — en dat er dus niets aan het licht geschreven wordt dat kan bewegen.
  //
  // PLAATS: vóór de speelknop van de afspeelbediening (LiveSimControls), niet meer in de kopbalk. Zon
  // en afspelen zijn dezelfde klok; ze horen naast elkaar te staan, en de kopbalk toont geen teller
  // meer die uit het niets verschijnt zodra de zon aangaat.
  //
  // KLEUR DRAAGT NIETS (staande regel, Auke is kleurenblind). Aan of uit lees je aan:
  //   1. de VORM van het icoon — de zon staat er los, of met een streep erdoor;
  //   2. `aria-pressed`, dus een schermlezer zegt het hardop;
  //   3. de tooltip in woorden.
  // Het gevulde vlak dat de aan-stand erbij krijgt is de VIERDE drager, nooit de enige.
  //
  // De tooltip staat hier als letterlijke tekst en niet in labels.ts, om dezelfde reden als in
  // LiveSimControls.svelte: de Nederlandse kolom van de tekstentabel is bevroren (nl-freeze.json,
  // bewaakt door CI) en een nieuwe rij ontdooien vraagt Auke's akkoord.
  import { sunClock, toggleSun } from '../map/sunClock.svelte.js'
  import { getLang } from '../i18n/labels'

  const en = $derived(getLang() === 'en')
  const on = $derived(sunClock.enabled)
  const hint = $derived(
    on
      ? (en ? 'Turn the sun lighting off' : 'Zonverlichting uit')
      : (en ? 'Turn the sun lighting on — day and night over the map' : 'Zonverlichting aan — dag en nacht over de kaart'),
  )
</script>

<button
  type="button"
  class="suntgl"
  onclick={toggleSun}
  aria-pressed={on}
  data-testid="sun-toggle"
  title={hint}
  aria-label={hint}>
  <!-- Zon boven een horizon: bewust NIET het bolletje-met-stralen van de thema-knop.
       Uit = dezelfde tekening met een streep erdoor. -->
  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"
       stroke-linecap="round" aria-hidden="true">
    <path d="M12 4v2M5.6 8.6l1.4 1.4M18.4 8.6 17 10M3 18h18M6.5 18a5.5 5.5 0 0 1 11 0" />
    {#if !on}<path d="M4 4l16 16" />{/if}
  </svg>
</button>

<style>
  /* Dezelfde maat en vorm als de speel- en terugknop ernaast (28px rondje, .lsc__btn): dit is één rij
     bedieningen en die moet als één rij lezen. AAN = gevuld teal met wit teken, zoals die knoppen;
     UIT = leeg met een randje, plus de streep door de zon die de betekenis draagt. */
  .suntgl {
    flex: none;
    display: grid; place-items: center;
    width: 28px; height: 28px;
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-full);
    background: transparent;
    color: var(--lux-text-muted);
    cursor: pointer;
    transition: background var(--lux-transition), color var(--lux-transition), border-color var(--lux-transition);
  }
  .suntgl[aria-pressed='true'] {
    border-color: var(--lux-brand-teal);
    background: var(--lux-brand-teal);
    color: #ffffff;
  }
  .suntgl:hover { border-color: var(--lux-brand-teal); color: var(--lux-brand-teal); }
  .suntgl[aria-pressed='true']:hover { background: var(--lux-accent-fill-hover); color: #ffffff; }
  .suntgl:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
</style>
