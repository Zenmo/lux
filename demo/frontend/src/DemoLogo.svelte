<script lang="ts">
    let { height = 32 }: { height?: number } = $props()
</script>

<span
    style="height:{height}px; line-height:{height}px; font-family:var(--lux-font-display); font-size:{height
        * 0.5}px; color:var(--lux-text); display:inline-block;"
>
    Demo
</span>
