<script lang="ts">
    // One icon set, used both in the TYPE button and the context card header. All four icons share a
    // square box; the e-hub diamond nearly fills it, so the other three use a tighter viewBox to read at
    // the same visual size — only the framing changed, not the paths themselves.
    //
    // `size` is that box's edge in px. 19 is the card header's size and stays the default; TypeTabs asks
    // for a larger one.
    let { id, size = 19 }: { id: string; size?: number } = $props()
</script>

{#if id === "warmte"}
    <svg
        viewBox="3.12 1.52 17.76 17.76"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            d="M12.6 2c.3 2.6-.6 4.2-2.2 5.7C8.6 9.4 7 11 7 13.5A5 5 0 0 0 17 14c0-3.4-2-5.3-3-7.4-.5 1.3-1.2 2-2 2.5.9-2.3.9-4.7.6-7.1Z"
        />
    </svg>
{:else if id === "mobility"}
    <svg
        viewBox="2.51 3.01 17.97 17.97"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            d="M5.6 10.2 6.9 6.9A2.2 2.2 0 0 1 9 5.5h6a2.2 2.2 0 0 1 2.1 1.4l1.3 3.3c.9.3 1.6 1.2 1.6 2.2v3.1c0 .6-.5 1-1 1h-1v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5h-8v1.1c0 .5-.4.9-.9.9h-1c-.5 0-.9-.4-.9-.9V16.5H4c-.6 0-1-.5-1-1v-3.1c0-1 .7-1.9 1.6-2.2Zm2.1.3h8.6l-1-2.5a.8.8 0 0 0-.7-.5H9.4a.8.8 0 0 0-.7.5l-1 2.5Zm-1.4 2.2a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Zm11.4 0a1.1 1.1 0 1 0 0 2.2 1.1 1.1 0 0 0 0-2.2Z"
        />
    </svg>
{:else if id === "ehub"}
    <!-- Four dots in a diamond (top/left/right/bottom) joined by the three side links; the top and
       bottom links are deliberately open, matching the original glyph. -->
    <svg
        viewBox="0 0 24 24"
        width={size}
        height={size}
        fill="none"
        stroke="currentColor"
        stroke-width="2.1"
        stroke-linecap="round"
        aria-hidden="true"
    >
        <path d="M10.6 5.4 6 10.4M6.9 12h10.2M17.4 13.6l-4.6 5" />
        <circle cx="12" cy="4" r="2.3" fill="currentColor" stroke="none" />
        <circle cx="4.6" cy="12" r="2.3" fill="currentColor" stroke="none" />
        <circle cx="19.4" cy="12" r="2.3" fill="currentColor" stroke="none" />
        <circle cx="12" cy="20" r="2.3" fill="currentColor" stroke="none" />
    </svg>
{:else}
    <svg
        viewBox="0.93 1.43 21.14 21.14"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z" />
    </svg>
{/if}
