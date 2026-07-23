<script lang="ts">
  // LUX energy twin — het OFFICIELE logo (frontend/public/LUX-logo.svg), 1-op-1 als afbeelding. In dark mode
  // wisselt het naar LUX-logo-dark.svg: daar zijn alleen de zwarte "LUX"-letters licht gemaakt (anders
  // onzichtbaar op de donkere header); de teal tagline + het beeldmerk blijven identiek. Valt terug op de
  // merknaam als tekst als het bestand ontbreekt.
  import { themeState } from '../theme.svelte.js'
  let { height = 32, alt = 'LUX energy twin' }: { height?: number; alt?: string } = $props()
  let failed = $state(false)
  const src = $derived(themeState.current === 'dark' ? '/LUX-logo-dark.svg' : '/LUX-logo.svg')
</script>

{#if failed}
  <span class="inline-flex items-baseline gap-1.5 align-middle" role="img" aria-label={alt}>
    <span style="font-family:var(--lux-font-display); font-size:{height * 0.62}px; line-height:1; color:var(--lux-text)">LUX</span>
    <span style="font-family:var(--lux-font-heading); font-size:{height * 0.34}px; line-height:1; letter-spacing:0.06em; color:var(--lux-accent-fill)">energy twin</span>
  </span>
{:else}
  <img {src} {alt} style="height:{height}px; width:auto; display:block" onerror={() => (failed = true)} />
{/if}
