<script lang="ts">
    import { t } from "../../i18n/labels"
    import {
        customGcState,
        promptText,
        bannerTitle,
        canFinishPolygon,
        MIN_VERTICES,
        isSingleClick,
    } from "../../customGc.svelte"

    let {
        onfinish,
        oncancel,
    }: {
        onfinish?: () => void
        oncancel?: () => void
    } = $props()

    const showFinish = $derived(
        customGcState.mode === "ADD" && !isSingleClick(customGcState.kind),
    )
</script>

<aside
    class="cgc"
    data-testid="customgc-banner"
    data-mode={customGcState.mode}
    data-phase={customGcState.phase}
    data-kind={customGcState.kind}
>
    <div class="cgc__head">
        <span class="cgc__ico" aria-hidden="true">
            {#if customGcState.mode === "REMOVE"}
                <svg
                    viewBox="0 0 24 24"
                    width="16"
                    height="16"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                >
                    <path
                        d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14M10 11v6M14 11v6"
                    />
                </svg>
            {:else}
                <svg
                    viewBox="0 0 24 24"
                    width="16"
                    height="16"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                >
                    <path d="M12 5v14M5 12h14" />
                </svg>
            {/if}
        </span>
        <h2 class="cgc__title">{bannerTitle()}</h2>
    </div>

    {#if customGcState.error}
        <div class="cgc__error" role="alert" data-testid="customgc-error">
            <p>{customGcState.error}</p>
        </div>
    {/if}

    <div class="cgc__body">
        <div class="cgc__say">
            <p class="cgc__prompt" data-testid="customgc-prompt">
                {promptText()}
            </p>
            {#if showFinish && customGcState.phase === "polygon"}
                <p class="cgc__hint" data-testid="customgc-vertex-count">
                    {customGcState.vertices.length}/{MIN_VERTICES}
                </p>
            {/if}
        </div>
        <div class="cgc__act">
            {#if showFinish}
                <button
                    type="button"
                    class="cgc__btn cgc__btn--go"
                    data-testid="customgc-finish"
                    disabled={!canFinishPolygon() || customGcState.busy}
                    onclick={() => onfinish?.()}
                >
                    {customGcState.busy
                        ? t("customgc.busy")
                        : t("customgc.finish")}
                </button>
            {/if}
            <button
                type="button"
                class="cgc__btn"
                data-testid="customgc-cancel"
                disabled={customGcState.busy}
                onclick={() => oncancel?.()}
            >
                {t("customgc.cancel")}
            </button>
        </div>
    </div>
</aside>

<style>
    .cgc {
        position: fixed;
        left: var(--lux-space-3);
        right: var(--lux-space-3);
        top: var(--lux-header-offset);
        z-index: 26;
        max-height: min(
            calc(0.46 * var(--lux-window-h)),
            calc(
                var(--lux-window-h) - var(--lux-header-offset) -
                    var(--lux-space-5)
            )
        );
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-3);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-accent-fill) 94%, transparent);
        backdrop-filter: blur(8px);
    }
    @media (min-width: 1024px) {
        .cgc {
            /* Between the filter button in the map's top-left corner and the layer button in its top-right
             corner, which sit at this same height. */
            --cgc-left: calc(
                var(--lux-dock-left-clear) + var(--lux-map-control) +
                    var(--lux-zone-gap)
            );
            left: var(--cgc-left);
            right: auto;
            width: min(
                560px,
                calc(
                    var(--lux-window-w) - var(--cgc-left) -
                        var(--lux-map-edge-right) - var(--lux-map-layer-btn) -
                        var(--lux-zone-gap)
                )
            );
        }
    }

    .cgc__head {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        padding-bottom: var(--lux-space-2);
        border-bottom: 1px solid
            color-mix(in srgb, var(--lux-on-accent) 35%, transparent);
    }
    .cgc__title {
        flex: 1;
        min-width: 0;
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-lg);
        line-height: 1.2;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--lux-on-accent);
    }
    .cgc__ico {
        display: inline-flex;
        flex: none;
        align-items: center;
        color: var(--lux-on-accent);
    }

    .cgc__body {
        display: flex;
        flex-wrap: wrap;
        align-items: flex-start;
        gap: var(--lux-space-3);
    }
    .cgc__say {
        flex: 1 1 220px;
        min-width: 0;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    .cgc__act {
        flex: 0 0 auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        min-width: 170px;
    }

    .cgc__prompt {
        font-size: var(--lux-text-sm);
        font-weight: 700;
        color: var(--lux-on-accent);
    }
    .cgc__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-on-accent);
    }

    .cgc__btn {
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid
            color-mix(in srgb, var(--lux-on-accent) 60%, transparent);
        border-radius: var(--lux-radius-sm);
        background: transparent;
        color: var(--lux-on-accent);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .cgc__btn:hover:not(:disabled) {
        background: color-mix(in srgb, var(--lux-on-accent) 16%, transparent);
        border-color: var(--lux-on-accent);
    }
    .cgc__btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .cgc__btn--go {
        padding: var(--lux-space-2) var(--lux-space-3);
        background: var(--lux-on-accent);
        border-color: var(--lux-on-accent);
        color: var(--lux-accent-fill);
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-sm);
        text-transform: uppercase;
        letter-spacing: 0.06em;
    }
    .cgc__btn--go:hover:not(:disabled) {
        background: var(--lux-on-accent);
        border-color: var(--lux-on-accent);
        color: var(--lux-accent-fill-hover);
    }

    .cgc__error {
        padding: var(--lux-space-2);
        border: 1px solid
            color-mix(
                in srgb,
                var(--lux-warning-dialog-fg) 25%,
                var(--lux-warning-dialog-bg)
            );
        border-radius: var(--lux-radius-sm);
        background: var(--lux-warning-dialog-bg);
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-warning-dialog-fg);
    }
</style>
