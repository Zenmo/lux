<script lang="ts">
    let { height = 32 }: { height?: number } = $props()
</script>

<!-- A wordmark sized off the logo box, not off the type scale — see Logo.svelte. The `max()` keeps the
   scale's 12px floor under it all the same. -->
<span
    style="height:{height}px; line-height:{height}px; font-family:var(--lux-font-display); font-size:max({height
        * 0.5}px, var(--lux-text-xs)); color:var(--lux-text); display:inline-block;"
>
    Demo
</span>
