<script lang="ts">
  // LUX energy twin — het OFFICIELE logo (frontend/public/LUX-logo.svg), 1-op-1 als afbeelding. In dark mode
  // wisselt het naar LUX-logo-dark.svg: daar zijn alleen de zwarte "LUX"-letters licht gemaakt (anders
  // onzichtbaar op de donkere header); de teal tagline + het beeldmerk blijven identiek. Valt terug op de
  // merknaam als tekst als het bestand ontbreekt.
  //
  // TWEEDE MERK (27 juli): `brand="zenmo"` toont het Zenmo-logo naast het LUX-logo in de kop.
  // HERKOMST van dat bestand, zodat niemand hoeft te raden: het is het merkbestand uit de Zenmo-huisstijl,
  // C:\dev\flex-lab\docs\zenmo huisstijl\Iconen en illustraties\svg\zenmo-logo-origineel.svg — dezelfde
  // Illustrator-export-familie als het LUX-logo dat hier al stond (zelfde `id="a" data-name="Laag 1"`-kop).
  // Ongewijzigd gekopieerd naar public/zenmo-logo.svg. De donkere variant public/zenmo-logo-dark.svg is
  // ÉÉN mechanische vervanging: de 13 keer `#1d1d1b` (het woordmerk, in bijna-zwarte lijnen) is `#ffffff`
  // geworden. Roze wachtwoord-tagline, het beeldmerk en de witte binnenstip blijven exact zoals ze waren.
  // Niets is nagetekend en niets is opnieuw gezet.
  import { themeState } from '../../theme.svelte.js'
  import luxLogo from '../../assets/LUX-logo.svg'
  import luxLogoDark from '../../assets/LUX-logo-dark.svg'
  import zenmoLogo from '../../assets/zenmo-logo.svg'
  import zenmoLogoDark from '../../assets/zenmo-logo-dark.svg'

  type Brand = 'lux' | 'zenmo'
  let { height = 32, brand = 'lux', alt = undefined }: { height?: number; brand?: Brand; alt?: string } =
    $props()

  let failed = $state(false)
  const NAME: Record<Brand, string> = { lux: 'LUX energy twin', zenmo: 'Zenmo' }
  const label = $derived(alt ?? NAME[brand])
  const src = $derived(
    brand === 'lux'
      ? (themeState.current === 'dark' ? luxLogoDark : luxLogo)
      : (themeState.current === 'dark' ? zenmoLogoDark : zenmoLogo),
  )
</script>

{#if failed}
  {#if brand === 'zenmo'}
    <span class="inline-flex items-baseline align-middle" role="img" aria-label={label}
          style="font-family:var(--lux-font-display); font-size:{height * 0.5}px; line-height:1; color:var(--lux-text)">zenmo</span>
  {:else}
    <span class="inline-flex items-baseline gap-1.5 align-middle" role="img" aria-label={label}>
      <span style="font-family:var(--lux-font-display); font-size:{height * 0.62}px; line-height:1; color:var(--lux-text)">LUX</span>
      <span style="font-family:var(--lux-font-heading); font-size:{height * 0.34}px; line-height:1; letter-spacing:0.06em; color:var(--lux-accent-fill)">energy twin</span>
    </span>
  {/if}
{:else}
  <img {src} alt={label} style="height:{height}px; width:auto; display:block" onerror={() => (failed = true)} />
{/if}
