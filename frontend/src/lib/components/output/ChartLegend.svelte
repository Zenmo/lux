<script lang="ts">
    import { t } from "../../i18n/labels"

    export interface LegendRow {
        label: string
        colorVar?: string
        cls?: string
        value?: string
        share?: string
        toggle?: string
        lap?: number
    }

    /** Marks drawn as a RULE rather than a filled square: they read `currentColor`, so the row sets `color`. */
    const LINE_MARKS: ReadonlySet<string> = new Set([
        "rc-mark--dash",
        "rc-mark--line",
    ])

    let {
        rows,
        hiddenSeries = [],
        ontoggle,
        onhover,
    }: {
        rows: readonly LegendRow[]
        hiddenSeries?: readonly string[]
        ontoggle?: (name: string) => void
        onhover?: (name: string | null) => void
    } = $props()

    const isOff = (name: string): boolean => hiddenSeries.includes(name)
</script>

<!-- ONE LEGEND, RENDERED UNDER THE CHART IT NAMES. An empty `rows` draws nothing, so a panel with no
     names to give costs no space. -->
{#if rows.length > 0}
    <div class="rc-legend">
        {#each rows as r (r.label)}
            {@const tg = r.toggle}
            {@const off = !!tg && isOff(tg)}
            <svelte:element
                this={tg ? "button" : "div"}
                class="rc-lrow"
                class:rc-lrow--btn={!!tg}
                class:rc-lrow--off={off}
                type={tg ? "button" : undefined}
                role={tg ? "button" : undefined}
                aria-pressed={tg ? !off : undefined}
                title={tg
                    ? t(off ? "rc.legend.show" : "rc.legend.hide")
                    : undefined}
                aria-label={tg
                    ? `${r.label} — ${t(off ? "rc.legend.show" : "rc.legend.hide")}`
                    : undefined}
                onclick={tg ? () => ontoggle?.(tg) : undefined}
                onmouseenter={tg ? () => onhover?.(tg) : undefined}
                onmouseleave={tg ? () => onhover?.(null) : undefined}
                onfocus={tg ? () => onhover?.(tg) : undefined}
                onblur={tg ? () => onhover?.(null) : undefined}
            >
                <!-- background-COLOR, not the `background` shorthand: the shorthand resets background-image,
             and an inline one beats the stylesheet — which silently killed the lap hatch below. -->
                <span
                    class="rc-mark {r.cls ?? ''}"
                    class:rc-mark--lap1={r.lap === 1}
                    class:rc-mark--lap2={(r.lap ?? 0) >= 2}
                    style={r.cls
                        ? LINE_MARKS.has(r.cls) && r.colorVar
                            ? `color:var(${r.colorVar})`
                            : ""
                        : r.colorVar
                          ? `background-color:var(${r.colorVar})`
                          : ""}
                    aria-hidden="true"
                ></span>
                <span class="rc-lname">{r.label}</span>
                <span class="rc-lval">{r.value ?? ""}</span>
                <span class="rc-lshare">{r.share ?? ""}</span>
            </svelte:element>
        {/each}
    </div>
{/if}

<style>
    /* A legend names the chart directly ABOVE it, so it sits tight against it: 4px up to its own chart
     against the column's wider gap to the next panel. Read as one block with the picture it labels. */
    .rc-legend {
        display: grid;
        grid-template-columns: repeat(2, minmax(0, 1fr));
        column-gap: 14px;
        row-gap: 0;
        margin-top: 4px;
        padding-left: var(--rc-plot-left, 0px);
        padding-right: var(--rc-plot-right, 0px);
    }
    .rc-lrow {
        display: flex;
        align-items: baseline;
        gap: 6px;
        min-width: 0;
        padding: 1px 0;
        font-size: var(--lux-text-xs);
    }
    .rc-mark {
        display: inline-block;
        width: 10px;
        height: 10px;
        border-radius: 2px;
        flex: none;
        align-self: center;
    }
    .rc-mark--tlimp {
        background: color-mix(in srgb, var(--dv-cap) 50%, transparent);
    }
    .rc-mark--tlexp {
        background: color-mix(in srgb, var(--dv-batt) 45%, transparent);
    }
    /* The lap cue of a per-connection swatch, past the tenth member: the hue repeats, so the swatch is hatched
     to say so. This is the ONLY lap cue left — the chart draws fills with no band edge, and an ECharts
     area fill takes no texture. */
    .rc-mark--lap1,
    .rc-mark--lap2 {
        background-blend-mode: normal;
    }
    .rc-mark--lap1 {
        background-image: repeating-linear-gradient(
            45deg,
            transparent 0 2px,
            var(--lux-surface) 2px 3px
        );
    }
    .rc-mark--lap2 {
        background-image: repeating-linear-gradient(
            45deg,
            transparent 0 1px,
            var(--lux-surface) 1px 3px
        );
    }
    .rc-mark--dash {
        border-radius: 0;
        background-color: transparent;
        background-image: repeating-linear-gradient(
            to right,
            currentColor 0 4px,
            transparent 4px 7px
        );
        background-size: 100% 2px;
        background-position: 0 50%;
        background-repeat: no-repeat;
    }
    /* The net line: the same rule, unbroken — solid on the chart, solid in the legend. */
    .rc-mark--line {
        border-radius: 0;
        background-color: transparent;
        background-image: linear-gradient(to right, currentColor 0 100%);
        background-size: 100% 2px;
        background-position: 0 50%;
        background-repeat: no-repeat;
    }
    /* A row that switches something carries the affordance; a row that only reads stays plain text. */
    .rc-lrow--btn {
        -webkit-appearance: none;
        appearance: none;
        width: 100%;
        margin: 0;
        border: 0;
        background: none;
        font-family: inherit;
        color: inherit;
        text-align: left;
        cursor: pointer;
        border-radius: var(--lux-radius-sm);
    }
    .rc-lrow--btn:hover .rc-lname {
        color: var(--lux-accent-strong);
    }
    .rc-lrow--btn:focus-visible {
        outline: 2px solid var(--lux-accent);
        outline-offset: 2px;
    }
    /* OFF, never by colour alone: the swatch empties to an outline, the name is struck through, the whole
     row dims, and `aria-pressed` says it in words to anything that does not see it. */
    .rc-lrow--off {
        opacity: 0.6;
    }
    .rc-lrow--off .rc-lname {
        text-decoration: line-through;
    }
    .rc-lrow--off .rc-mark {
        background: transparent;
        background-image: none;
        box-shadow: inset 0 0 0 1.5px var(--lux-border-strong);
    }
    .rc-lname {
        min-width: 0;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        font-family: var(--lux-font-heading);
        color: var(--lux-text);
    }
    .rc-lval {
        margin-left: auto;
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-muted);
        white-space: nowrap;
    }
    .rc-lshare {
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-faint);
        min-width: 42px;
        text-align: right;
    }
</style>
