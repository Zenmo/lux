<!-- Tile picture for the cable layer: two cables and their stations over grey buildings. -->
<script lang="ts">
    const BLOCKS: ReadonlyArray<readonly [number, number, number, number]> = [
        [4, 4, 9, 9],
        [15, 4, 8, 20],
        [4, 15, 9, 9],
        [33, 4, 19, 9],
        [33, 16, 8, 8],
        [44, 16, 8, 8],
        [4, 34, 19, 8],
        [4, 45, 8, 7],
        [15, 45, 8, 7],
        [33, 34, 8, 18],
        [44, 34, 8, 8],
        [44, 45, 8, 7],
    ]
</script>

<svg
    class="net-tile"
    viewBox="0 0 56 56"
    preserveAspectRatio="xMidYMid slice"
    aria-hidden="true"
>
    <rect width="56" height="56" class="net-tile__ground" />
    {#each BLOCKS as [x, y, width, height], i (i)}
        <rect {x} {y} {width} {height} rx="1" class="net-tile__block" />
    {/each}
    <path
        d="M28 -2 L28 58"
        fill="none"
        class="net-tile__cable-lv"
        stroke-width="2"
    />
    <path
        d="M-2 40 L20 29 L36 31 L58 12"
        fill="none"
        class="net-tile__cable-mv"
        stroke-width="3"
    />
    <circle cx="20" cy="29" r="3.5" fill="var(--dv-station-net)" />
    <circle cx="36" cy="31" r="3.5" fill="var(--dv-station-net)" />
</svg>

<style>
    .net-tile {
        display: block;
        width: 100%;
        height: 100%;
    }
    .net-tile__ground {
        fill: var(--lux-surface-2);
    }
    .net-tile__block {
        fill: var(--lux-border);
    }
    /* The two kinds of cable, in the colours the map draws them in. The picture has a pale ground on the
     light theme, like a pale map, so it takes the deeper pair there. */
    .net-tile__cable-mv {
        stroke: var(--dv-cable-mv);
    }
    .net-tile__cable-lv {
        stroke: var(--dv-cable-lv);
    }
    :global([data-theme="light"]) .net-tile__cable-mv {
        stroke: var(--dv-cable-mv-pale-map);
    }
    :global([data-theme="light"]) .net-tile__cable-lv {
        stroke: var(--dv-cable-lv-pale-map);
    }
</style>
