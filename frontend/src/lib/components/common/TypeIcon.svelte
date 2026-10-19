<script module lang="ts">
    /** The looks this set draws. Any other id gets the bolt, which is also electricity's own glyph. */
    export type TypeIconId =
        "electricity" | "warmte" | "mobility" | "ehub" | "connection"
</script>

<script lang="ts">
    // One icon set for the type tabs and for the header of the card below them. All the icons share a
    // square box. The flame and the car are smaller shapes, so they use a tighter viewBox to look as big as
    // the others.
    //
    // `size` is that box's edge in px. 19 is the card header's size and stays the default; TypeTabs asks
    // for a larger one.
    let { id, size = 19 }: { id: string; size?: number } = $props()
</script>

{#if id === "warmte"}
    <svg
        viewBox="1.57 0.94 20.87 20.87"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            fill-rule="evenodd"
            d="M12 2.75c.4 2.9 2.5 4.6 4.1 6.9 1 1.4 1.65 2.8 1.65 4.6a5.75 5.75 0 0 1-11.5 0c0-2.1.95-3.7 2.3-5 .35 1.3 1.05 2.2 2 2.7-.5-3.1.1-6.4 1.45-9.2ZM12 17.25a1.9 1.9 0 0 1-1.9-1.9c0-1.1.8-1.8 1.9-3.05 1.1 1.25 1.9 1.95 1.9 3.05a1.9 1.9 0 0 1-1.9 1.9Z"
        />
    </svg>
{:else if id === "mobility"}
    <svg
        viewBox="1.29 1.86 21.43 21.43"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            fill-rule="evenodd"
            d="M5.5 10.75 7.1 6.9a2 2 0 0 1 1.85-1.25h6.1a2 2 0 0 1 1.85 1.25l1.6 3.85h.25a1.75 1.75 0 0 1 1.75 1.75v2.75a1.75 1.75 0 0 1-1.75 1.75H5.25a1.75 1.75 0 0 1-1.75-1.75V12.5a1.75 1.75 0 0 1 1.75-1.75ZM7.75 10.1h8.5l-.95-2.45a.9.9 0 0 0-.83-.55H9.53a.9.9 0 0 0-.83.55ZM8.7 13.9a1.1 1.1 0 1 1-2.2 0 1.1 1.1 0 0 1 2.2 0ZM17.5 13.9a1.1 1.1 0 1 1-2.2 0 1.1 1.1 0 0 1 2.2 0Z"
        />
        <rect x="5.25" y="16.25" width="2.75" height="3.25" rx="1" />
        <rect x="16" y="16.25" width="2.75" height="3.25" rx="1" />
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
{:else if id === "connection"}
    <svg
        viewBox="0 0 24 24"
        width={size}
        height={size}
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            d="M7.75 3.5a1 1 0 0 1 2 0V7h4.5V3.5a1 1 0 0 1 2 0V7H17a1.75 1.75 0 0 1 1.75 1.75v1.75A6.75 6.75 0 0 1 13.4 17.1V20a1.4 1.4 0 0 1-2.8 0v-2.9A6.75 6.75 0 0 1 5.25 10.5V8.75A1.75 1.75 0 0 1 7 7h.75Z"
        />
    </svg>
{:else}
    <svg
        viewBox="0 0 24 24"
        width={size}
        height={size}
        fill="currentColor"
        stroke="currentColor"
        stroke-width="1.6"
        stroke-linejoin="round"
        aria-hidden="true"
    >
        <path d="M13 2.75 4.75 13.25H11l-1 8 8.25-10.5H12l1-8Z" />
    </svg>
{/if}
