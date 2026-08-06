<script lang="ts">
  // Pulserende placeholder-balk voor laadstaten (LUX surface-2 + animate-pulse). Decoratief (aria-hidden).
  let { h = '1rem', w = '100%', rounded = 'rounded-md', extra = '' }:
    { h?: string; w?: string; rounded?: string; extra?: string } = $props()
</script>

<div class="animate-pulse bg-surface-2 {rounded} {extra}" style="height:{h}; width:{w}" aria-hidden="true"></div>
