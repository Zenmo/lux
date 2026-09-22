<script lang="ts">
    // Pulsing placeholder bar for loading states (LUX surface-2 + animate-pulse). Decorative (aria-hidden).
    let {
        h = "1rem",
        w = "100%",
        rounded = "rounded-md",
        extra = "",
    }: { h?: string; w?: string; rounded?: string; extra?: string } = $props()
</script>

<div
    class="animate-pulse bg-surface-2 {rounded} {extra}"
    style="height:{h}; width:{w}"
    aria-hidden="true"
></div>
