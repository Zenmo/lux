<script lang="ts">
    // A project's own results column: a row of tabs and, under it, the card of the tab that is open.
    //
    // The usual results column (`ResultsPanel`) is a menu over a fixed set of charts, made for a model of a
    // year. A project whose model shows something else gives its own tabs through `resultTabs` in
    // render-options.ts and gets this column instead. The tab row and the card take the look of the usual
    // ones, so both columns read as the same app. What a card holds is the project's own component: this
    // column knows nothing about charts.
    import { labelText, t } from "../../i18n/labels"
    import type { ResultTab } from "../../render-options"
    import { icon } from "../../resultsIcons"

    let { tabs }: { tabs: readonly ResultTab[] } = $props()

    let chosenId = $state<string | null>(null)
    /** The first tab until one is chosen, and again when the chosen one is no longer offered. */
    const open = $derived(tabs.find((tab) => tab.id === chosenId) ?? tabs[0])
</script>

<div class="prp" data-testid="project-results">
    <div
        class="prp-bar"
        role="tablist"
        aria-label={t("results.header.modeGroup")}
    >
        {#each tabs as tab (tab.id)}
            {@const on = tab.id === open.id}
            <button
                type="button"
                role="tab"
                class="prp-tab"
                class:is-on={on}
                aria-selected={on}
                data-tab={tab.id}
                onclick={() => (chosenId = tab.id)}
            >
                {#if tab.icon}
                    <span class="prp-tab__icon">
                        {@html icon(tab.icon, 20)}
                    </span>
                {/if}
                <span class="prp-tab__word">{labelText(tab.label)}</span>
            </button>
        {/each}
    </div>
    <div class="prp-card" role="tabpanel" aria-label={labelText(open.label)}>
        <header class="prp-head">
            {#if open.icon}
                <span class="prp-headmark" aria-hidden="true">
                    {@html icon(open.icon, 22)}
                </span>
            {/if}
            <span class="prp-heads">
                <h2 class="prp-title">{labelText(open.label)}</h2>
                {#if open.note}
                    <span class="prp-note">{labelText(open.note)}</span>
                {/if}
            </span>
        </header>
        <!-- Keyed, so a tab starts fresh when it is opened: its live stream opens then and closes on leaving. -->
        {#key open.id}
            <open.component {...open.props ?? {}} />
        {/key}
    </div>
</div>

<style>
    /* The measures and colours below are those of the usual column: the tab row of ResultsBar and the card
       head of ChartView. Svelte scopes styles per component, so they cannot be shared as classes. */
    .prp {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        font-family: var(--lux-font-body);
        color: var(--lux-text);
    }
    .prp-bar {
        display: grid;
        grid-auto-flow: column;
        grid-auto-columns: 1fr;
        gap: 4px;
        padding: 6px;
        background: var(--lux-tabrow-bg);
        border: 1px solid var(--lux-border-overlay);
        background-clip: padding-box;
        /* corner-audit: exempt — the same plain rounded corners as the usual results menu. */
        border-radius: 14px;
        box-shadow: var(--lux-elevation-overlay);
        font-family: var(--lux-font-heading);
    }
    .prp-tab {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 2px;
        min-height: 46px;
        min-width: 0;
        padding: 5px 2px 6px;
        background: none;
        border: 1px solid transparent;
        /* corner-audit: exempt — a tab of the usual results menu, folded. */
        border-radius: 10px;
        color: var(--lux-tabrow-fg-muted);
        font: inherit;
        cursor: pointer;
        transition:
            background var(--lux-transition),
            color var(--lux-transition);
    }
    .prp-tab:hover {
        background: color-mix(in srgb, var(--lux-tabrow-fg) 8%, transparent);
        color: var(--lux-tabrow-fg);
    }
    .prp-tab.is-on {
        background: var(--lux-surface);
        border-color: var(--lux-border);
        color: var(--lux-accent-strong);
    }
    .prp-tab:focus-visible {
        outline: 2px solid var(--lux-tabrow-focus);
        outline-offset: -3px;
    }
    .prp-tab.is-on:focus-visible {
        outline-color: var(--lux-focus);
    }
    .prp-tab__icon {
        display: inline-flex;
    }
    .prp-tab__word {
        max-width: 100%;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        line-height: 1.15;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .prp-tab.is-on .prp-tab__word {
        font-weight: 800;
    }
    .prp-card {
        display: flex;
        flex-direction: column;
        gap: 10px;
        padding: 10px 12px;
        background: var(--lux-surface);
        border: 1px solid var(--lux-border-overlay);
        background-clip: padding-box;
        /* corner-audit: exempt — the same plain rounded corners as the usual chart card. */
        border-radius: 14px;
        box-shadow: var(--lux-elevation-overlay);
    }
    .prp-head {
        display: flex;
        align-items: flex-start;
        gap: 9px;
        margin: -10px -12px 0;
        padding: 10px 12px;
        background: var(--lux-tabrow-bg);
        border-bottom: 1px solid var(--lux-border);
        border-radius: 13px 13px 0 0;
    }
    .prp-headmark {
        flex: none;
        display: inline-flex;
        padding: 5px;
        background: var(--lux-surface);
        border-radius: var(--lux-radius-sm);
        color: var(--lux-accent);
    }
    .prp-heads {
        display: flex;
        flex-direction: column;
        gap: 1px;
        min-width: 0;
    }
    .prp-title {
        margin: 0;
        font: 700 var(--lux-text-base) / 1.2 var(--lux-font-heading);
        color: var(--lux-tabrow-accent);
    }
    .prp-note {
        font-size: var(--lux-text-xs);
        line-height: 1.45;
        color: var(--lux-tabrow-fg-muted);
    }
</style>
