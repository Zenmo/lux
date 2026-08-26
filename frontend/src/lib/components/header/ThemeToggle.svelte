<script>
  // ICOON ALLEEN (Auke, 27 juli). De knop toonde het WOORD "Licht" / "Donker" naast het icoon; in een kop
  // die inmiddels drie keuzelijsten, vier knoppen en twee logo's draagt is dat woord de duurste pixel van
  // de rij. Het woord is niet weg — het staat in de tooltip én in het aria-label, dus muisgebruiker en
  // schermlezer horen precies hetzelfde als eerst.
  //
  // KLEUR DRAAGT HIER NIETS (staande regel, Auke is kleurenblind): welk thema actief is lees je aan de
  // VORM van het icoon — een zon (licht thema actief) of een maan (donker thema actief) — en aan de tekst
  // in de tooltip/aria. Er is geen kleurverschil tussen de twee standen.
  import { themeState, toggleTheme } from '../../theme.svelte.js'
  import { t } from '../../i18n/labels'

  // Eén zin, en die zegt zowel waar je staat als waar je heen gaat: "Schakel naar licht thema" staat op de
  // maan-knop (dus: nu donker), "Schakel naar donker thema" op de zon-knop (dus: nu licht).
  const hint = $derived(t(themeState.current === 'dark' ? 'theme.toLight' : 'theme.toDark'))
</script>

<button class="nd-theme-toggle nd-theme-toggle--icon" onclick={toggleTheme}
        title={hint} aria-label={hint} data-testid="theme-toggle"
        data-theme-state={themeState.current}>
  {#if themeState.current === 'dark'}
    <!-- moon -->
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />
    </svg>
  {:else}
    <!-- sun -->
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
    </svg>
  {/if}
</button>

<style>
  /* Zonder label is de 6/10-padding van .nd-theme-toggle scheef; dit maakt er een vierkantje van dat
     naast de ronde ?-knop (32 px) en de LEGENDA/Lagen-pillen (32 px) op dezelfde lijn staat. */
  .nd-theme-toggle--icon { padding: 0; width: 29px; height: 29px; justify-content: center; gap: 0; }
</style>
