<script lang="ts">
    // One export button for a chart. It opens a small menu: the data as a file, or a picture of the chart.
    // `actions` is asked when the menu opens, because what can be exported depends on what is drawn now.
    // A choice that can't be made now is greyed out, and its hover text says it is not available.
    import { eventOrigin } from "../../uiRoot"
    import { t, tf } from "../../i18n/labels"
    import { icon } from "../../resultsIcons"

    type Action = (() => void) | null
    let {
        actions,
    }: {
        actions: () => { data: Action; photo: Action }
    } = $props()

    let open = $state(false)
    let current = $state<{ data: Action; photo: Action }>({
        data: null,
        photo: null,
    })
    let rootEl = $state<HTMLDivElement | undefined>(undefined)

    function toggle(): void {
        if (!open) {
            current = actions()
        }
        open = !open
    }
    function run(action: Action): void {
        open = false
        action?.()
    }
    $effect(() => {
        if (!open) {
            return
        }
        const onDown = (e: PointerEvent): void => {
            const origin = eventOrigin(e)
            if (
                rootEl
                && origin instanceof Node
                && !rootEl.contains(origin)
            ) {
                open = false
            }
        }
        const onKey = (e: KeyboardEvent): void => {
            if (e.key === "Escape") {
                open = false
            }
        }
        document.addEventListener("pointerdown", onDown)
        document.addEventListener("keydown", onKey)
        return () => {
            document.removeEventListener("pointerdown", onDown)
            document.removeEventListener("keydown", onKey)
        }
    })
</script>

<div class="xm" bind:this={rootEl}>
    <button
        type="button"
        class="xm__button"
        data-testid="chart-export"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-pressed={open}
        title={t("export.menu")}
        aria-label={t("export.menu")}
        onclick={toggle}
    >
        {@html icon("download", 15)}
    </button>
    {#if open}
        <div class="xm__menu" role="menu">
            <button
                type="button"
                class="xm__item"
                role="menuitem"
                data-testid="chart-export-data"
                disabled={!current.data}
                title={current.data
                    ? undefined
                    : tf("common.unavailable", { name: t("export.asData") })}
                onclick={() => run(current.data)}
            >
                {@html icon("table", 15)}
                <span>{t("export.asData")}</span>
            </button>
            <button
                type="button"
                class="xm__item"
                role="menuitem"
                data-testid="chart-export-photo"
                disabled={!current.photo}
                title={current.photo
                    ? undefined
                    : tf("common.unavailable", { name: t("export.asPhoto") })}
                onclick={() => run(current.photo)}
            >
                {@html icon("image", 15)}
                <span>{t("export.asPhoto")}</span>
            </button>
        </div>
    {/if}
</div>

<style>
    .xm {
        position: relative;
        display: inline-flex;
    }
    .xm__button {
        display: inline-grid;
        place-items: center;
        width: 24px;
        height: 24px;
        padding: 0;
        border: 1px solid var(--lux-border);
        /* corner-audit: exempt — the same rounded icon buttons as the other chart tools. */
        border-radius: 6px;
        background: none;
        color: var(--lux-text-muted);
        cursor: pointer;
    }
    .xm__button:hover,
    .xm__button[aria-pressed="true"] {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    .xm__button[aria-pressed="true"] {
        background: var(--lux-accent-subtle);
    }
    .xm__button:focus-visible,
    .xm__item:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 1px;
    }
    .xm__menu {
        position: absolute;
        top: calc(100% + 4px);
        right: 0;
        z-index: 20;
        display: flex;
        flex-direction: column;
        min-width: 190px;
        padding: 4px;
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        box-shadow: var(--lux-shadow-2);
    }
    .xm__item {
        display: flex;
        align-items: center;
        gap: 8px;
        padding: 6px 8px;
        border: 0;
        border-radius: var(--lux-radius-sm);
        background: none;
        color: var(--lux-text);
        font: inherit;
        font-size: var(--lux-text-xs);
        text-align: left;
        cursor: pointer;
    }
    .xm__item:hover:not(:disabled) {
        background: var(--lux-surface-2);
        color: var(--lux-accent);
    }
    .xm__item:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
</style>
