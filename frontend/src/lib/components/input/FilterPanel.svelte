<script lang="ts">
    // The filter panel BUILDS a selection of grid connections — by option, by grid loop picked on the
    // map, or by clicking buildings on and off — and hands that selection to the results panel as one
    // group.
    //
    // The option list comes from lib/filters.ts (`filterMenu`); this component renders whatever it is
    // given and knows no filter id itself. Blocked rows are shown disabled with their reason instead of
    // being hidden.
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import FloatingPanelHeader from "../common/FloatingPanelHeader.svelte"
    import { t, tf } from "../../i18n/labels"
    import type { GeoRegion } from "lux-shared"
    import type {
        ActiveFilter,
        FilterId,
        FilterMenuRow,
        PickerState,
    } from "../../filters"
    import {
        activeKey,
        activeLabelKey,
        filterDef,
        gcTypeLabelKey,
    } from "../../filters"

    let {
        menu = [] as readonly FilterMenuRow[],
        active = [] as readonly ActiveFilter[],
        pickers,
        manualMode = false,
        selectionIds = [] as readonly string[],
        labelOf = (id: string) => id,
        regions = [] as readonly GeoRegion[],
        ontoggleregion = undefined as ((id: string) => void) | undefined,
        typeCensus = [] as readonly (readonly [string, number])[],
        total = 0,
        errorText = null as string | null,
        promptText = null as string | null,
        awaitingLoop = false,
        canClearManual = false,
        floating = true,
        closable = true,
        onpick,
        onremove,
        onclearall,
        ontogglemanual,
        onclearmanual,
        onthreshold,
        onclose,
        onpickgc,
        oncancelloop,
    }: {
        menu?: readonly FilterMenuRow[]
        /** `c_selectedFilterOptions`, in the order they were switched on */
        active?: readonly ActiveFilter[]
        /** `c_filterSelectedGridLoops` + the two manual collections */
        pickers: PickerState
        /** `/geo.regions[]` — neighbourhood boundaries from the project file */
        regions?: readonly GeoRegion[]
        ontoggleregion?: (id: string) => void
        /** `b_inManualFilterSelectionMode` */
        manualMode?: boolean
        /** `c_selectedGridConnections` */
        selectionIds?: readonly string[]
        /** what a connection in the selection is called */
        labelOf?: (id: string) => string
        /** every GC class the engine reports for this dataset, with its count — measured, not assumed */
        typeCensus?: readonly (readonly [string, number])[]
        /** how many connections are switched on */
        total?: number
        /** the verbatim "filter gives no results" error, after a revert */
        errorText?: string | null
        /** the verbatim forced-click prompt of an interactive filter with an empty picker set */
        promptText?: string | null
        awaitingLoop?: boolean
        /** the open manual session has clicks to take back — false outside manual mode, and before a click */
        canClearManual?: boolean
        /** `false` when a FloatingStack places this panel instead of the panel placing itself */
        floating?: boolean
        /** `false` drops the ✕ — the energy-hub selection screen owns the way out of its own picker */
        closable?: boolean
        onpick?: (id: FilterId, arg?: string) => void
        onremove?: (key: string) => void
        onclearall?: () => void
        ontogglemanual?: () => void
        onclearmanual?: () => void
        onthreshold?: (key: string, value: number) => void
        onclose?: () => void
        onpickgc?: (id: string) => void
        oncancelloop?: () => void
    } = $props()

    const activeKeys = $derived(new Set(active.map(activeKey)))
    const keyOfRow = (row: FilterMenuRow): string =>
        row.arg ? `${row.def.id}:${row.arg}` : row.def.id
    /** A kind of connection with how many there are, for example "Batterijen (2)". */
    const typeCount = (type: string, count: number): string =>
        `${t(gcTypeLabelKey(type))} (${count})`
    /** The expanded GC_TYPE rows show their kind and its count; everything else is just the label. */
    const rowLabel = (row: FilterMenuRow): string =>
        row.arg ? typeCount(row.arg, row.count ?? 0) : t(row.def.labelKey)
    const chipLabel = (filter: ActiveFilter): string =>
        t(activeLabelKey(filter))

    /** cb_filterOptions is a plain select whose value is always reset to the placeholder (`setValueIndex(0,false)`). */
    let comboValue = $state("")
    function onCombo(e: Event) {
        const select = e.currentTarget as HTMLSelectElement
        const raw = select.value
        select.value = "" // snap back to `-`, exactly like the source
        comboValue = ""
        if (!raw) {
            return
        }
        const colonIndex = raw.indexOf(":")
        if (colonIndex < 0) {
            onpick?.(raw as FilterId)
        } else {
            onpick?.(
                raw.slice(0, colonIndex) as FilterId,
                raw.slice(colonIndex + 1),
            )
        }
    }

    const remakeRows = $derived(
        menu.filter((row) => row.def.origin === "remake"),
    )
    const luxRows = $derived(menu.filter((row) => row.def.origin === "lux2"))
    const blockedRows = $derived(
        menu.filter((row) => row.disabledReason === "blocked"),
    )

    /** t_selectedGridLoop's TextCode, all three branches. */
    const loopStatus = $derived(
        pickers.loops.length === 1
            ? tf("filter.status.loopOne", { id: pickers.loops[0] })
            : pickers.loops.length > 1
              ? t("filter.status.loopMany")
              : t("filter.status.loopNone"),
    )
    const SHOWN_CHIPS = 12
</script>

<aside
    class="fp pointer-events-auto"
    class:fp--docked={!floating}
    data-testid="filter-panel"
    data-active-filters={active.map(activeKey).join(",")}
    data-selection-count={selectionIds.length}
    data-manual-mode={manualMode}
>
    <FloatingPanelHeader
        title={t("filter.panel.title")}
        closeLabel={t("filter.panel.close")}
        closeTestid="filter-close"
        {closable}
        onclose={() => onclose?.()}
    />

    <!-- How many connections the area has, and how many of each kind. -->
    {#if typeCensus.length}
        <p class="fp__hint" data-testid="filter-type-census">
            {tf("filter.panel.census", { n: total })} · {typeCensus
                .map(([type, count]) => typeCount(type, count))
                .join(" · ")}
        </p>
    {/if}

    <!-- cb_filterOptions: placeholder `-` at index 0, dynamic items, snap-back after every pick. -->
    <p class="fp__sub">{t("filter.panel.optionsHeader")}</p>
    <select
        class="fp__combo"
        data-testid="filter-combo"
        bind:value={comboValue}
        onchange={onCombo}
        disabled={awaitingLoop}
        aria-label={t("filter.panel.optionsHeader")}
    >
        <option value="">{t("filter.panel.placeholder")}</option>
        {#each remakeRows as row (keyOfRow(row))}
            <option
                value={keyOfRow(row)}
                disabled={!row.enabled || activeKeys.has(keyOfRow(row))}
                data-source={row.def.dataSource}
            >
                {rowLabel(row)}{row.enabled ? "" : " — ✕"}
            </option>
        {/each}
        {#if luxRows.length}
            <optgroup label={t("filter.panel.extraHeader")}>
                {#each luxRows as row (keyOfRow(row))}
                    <option
                        value={keyOfRow(row)}
                        disabled={!row.enabled || activeKeys.has(keyOfRow(row))}
                        data-source={row.def.dataSource}
                    >
                        {rowLabel(row)}
                    </option>
                {/each}
            </optgroup>
        {/if}
    </select>

    <!-- Neighbourhood picker. SELECTED_NEIGHBORHOOD is interactive: without a pick it filters nothing —
       it asks for a click. Boundaries come from the project file (/geo.regions[]); which connection
       falls in which neighbourhood is resolved by coordinate here, since there's no GIS runtime
       available headless. -->
    {#if regions.length && active.some((filter) => filter.id === "SELECTED_NEIGHBORHOOD")}
        <p class="fp__sub">{t("filter.neighbourhood.pick")}</p>
        <!-- Same choice-list shape as elsewhere, but as="multi": several neighbourhoods can be on at once,
         so these are aria-pressed toggles in a role=group, not radios. -->
        <div data-testid="filter-region-picker">
            <SegmentedControl
                as="multi"
                layout="wrap"
                size="sm"
                ariaLabel={t("filter.neighbourhood.pick")}
                value={pickers.regions ?? []}
                onselect={(v) => ontoggleregion?.(v)}
                options={regions.map((region) => ({
                    value: String(region.id),
                    label: `${region.name || region.id} (${region.connectionCount})`,
                    disabled: awaitingLoop,
                    testid: "filter-region",
                }))}
            />
        </div>
        <p class="fp__hint">{t("filter.neighbourhood.membership")}</p>
    {/if}

    <!-- button_manualFilterSelection + button_removeManualSelection (§2.1 rows 14-15). -->
    <div class="fp__row">
        <button
            type="button"
            class="fp__btn"
            class:fp__btn--on={manualMode}
            data-testid="filter-manual-toggle"
            disabled={awaitingLoop}
            aria-pressed={manualMode}
            onclick={() => ontogglemanual?.()}
        >
            {manualMode
                ? t("filter.button.manualDone")
                : t("filter.button.manual")}
        </button>
        <button
            type="button"
            class="fp__btn fp__btn--ghost"
            data-testid="filter-manual-clear"
            disabled={awaitingLoop || !canClearManual}
            onclick={() => onclearmanual?.()}
        >
            {t("filter.button.clearManual")}
        </button>
    </div>
    {#if pickers.manualSelected.length || pickers.manualDeselected.length}
        <p class="fp__hint" data-testid="filter-manual-counts">
            {tf("filter.status.manualCount", {
                sel: pickers.manualSelected.length,
                des: pickers.manualDeselected.length,
            })}
        </p>
    {/if}

    <!-- t_activeFilters: one row per active filter, each removable (f_removeFilter re-applies the rest). -->
    <p class="fp__sub">
        {active.length
            ? t("filter.panel.activeHeader")
            : t("filter.panel.noneActive")}
    </p>
    {#if active.length}
        <ul class="fp__chips" data-testid="filter-active-list">
            {#each active as filter (activeKey(filter))}
                {@const def = filterDef(filter.id)}
                <li
                    class="fp__chip"
                    data-filter-key={activeKey(filter)}
                    data-source={def.dataSource}
                >
                    <span class="fp__chip-label" title={t(def.noteKey)}>
                        {chipLabel(filter)}
                    </span>
                    {#if def.threshold}
                        <input
                            class="fp__num"
                            type="number"
                            data-testid="filter-threshold"
                            data-filter-key={activeKey(filter)}
                            min={def.threshold.min}
                            step={def.threshold.step}
                            value={filter.threshold ?? def.threshold.initial}
                            disabled={awaitingLoop}
                            aria-label={`${t(def.labelKey)} (${def.threshold.unit})`}
                            oninput={(e) =>
                                onthreshold?.(
                                    activeKey(filter),
                                    Number(
                                        (e.currentTarget as HTMLInputElement)
                                            .value,
                                    ),
                                )}
                        />
                        <span class="fp__unit">{def.threshold.unit}</span>
                    {/if}
                    {#if def.dataSource === "derived"}<span
                            class="fp__tag"
                            title={t(def.noteKey)}
                        >
                            afgeleid
                        </span>{/if}
                    <button
                        type="button"
                        class="fp__chip-x"
                        data-testid="filter-remove"
                        data-filter-key={activeKey(filter)}
                        disabled={awaitingLoop
                            && filter.id !== "GRIDTOPOLOGY_SELECTEDLOOP"}
                        aria-label={`${chipLabel(filter)} — ${t("map.building.close")}`}
                        onclick={() => onremove?.(activeKey(filter))}
                    >
                        ✕
                    </button>
                </li>
            {/each}
        </ul>
    {/if}

    <!-- t_selectedGridLoop: only visible while the loop filter is active, three verbatim branches. -->
    {#if activeKeys.has("GRIDTOPOLOGY_SELECTEDLOOP")}
        <p class="fp__hint" data-testid="filter-loop-status">{loopStatus}</p>
        {#if awaitingLoop}<p class="fp__hint" data-testid="filter-loop-locked">
                {t("filter.status.loopLocked")}
            </p>{/if}
    {/if}
    {#if promptText}
        <p class="fp__prompt" data-testid="filter-prompt">{promptText}</p>
    {/if}
    {#if errorText}
        <p class="fp__error" role="alert" data-testid="filter-error">
            {errorText}
        </p>
    {/if}
    {#if awaitingLoop}
        <button
            type="button"
            class="fp__btn fp__btn--wide"
            data-testid="filter-loop-cancel"
            onclick={() => oncancelloop?.()}
        >
            {t("filter.button.cancelLoop")}
        </button>
    {/if}

    <!-- button_clearFilters -->
    <button
        type="button"
        class="fp__btn fp__btn--wide"
        data-testid="filter-clear-all"
        disabled={active.length === 0}
        onclick={() => onclearall?.()}
    >
        {t("filter.button.clearAll")}
    </button>

    <!-- The resulting selection, as chips. >1 connection means the results panel shows the engine's coop. -->
    <div class="fp__sel">
        <p class="fp__sub">
            {t("filter.selection.header")}
            <span class="fp__count" data-testid="filter-selection-count">
                {selectionIds.length}
            </span>
        </p>
        {#if selectionIds.length === 0}
            <p class="fp__hint">{t("filter.selection.empty")}</p>
        {:else}
            <p class="fp__hint">
                {tf("filter.panel.matchCount", { n: selectionIds.length })}
            </p>
            {#if selectionIds.length === 1}<p class="fp__hint">
                    {t("filter.selection.single")}
                </p>{/if}
            <ul class="fp__chips" data-testid="filter-selection-chips">
                {#each selectionIds.slice(0, SHOWN_CHIPS) as id (id)}
                    <li class="fp__chip fp__chip--gc" data-gc-id={id}>
                        <button
                            type="button"
                            class="fp__chip-label fp__chip-btn"
                            onclick={() => onpickgc?.(id)}
                        >
                            {labelOf(id)}
                        </button>
                    </li>
                {/each}
                {#if selectionIds.length > SHOWN_CHIPS}
                    <li class="fp__chip fp__chip--more">
                        {tf("filter.selection.more", {
                            n: selectionIds.length - SHOWN_CHIPS,
                        })}
                    </li>
                {/if}
            </ul>
        {/if}
    </div>

    <!-- Blocked-honest: every option the engine cannot serve yet, named, with the missing field. -->
    {#if blockedRows.length}
        <details class="fp__blocked" data-testid="filter-blocked">
            <summary>
                {t("filter.panel.blockedHeader")} ({blockedRows.length})
            </summary>
            {#each blockedRows as row (keyOfRow(row))}
                <p class="fp__blocked-row" data-filter-id={row.def.id}>
                    <b>{t(row.def.labelKey)}</b>
                    —
                    <span data-testid="filter-blocked-note">
                        {t(row.def.noteKey)}
                    </span>
                </p>
            {/each}
        </details>
    {/if}
</aside>

<style>
    /* Every colour and size here is a token — no hardcoded literals. Text never goes below
     --lux-text-xs (12px). The head row itself is FloatingPanelHeader.svelte, shared with
     EHubSelectionBanner and CapacitySharingModal. */
    /* Hangs directly below the filter button that opens it (MapFilterButton, top-left of the map), and stops
     one gutter above the bottom of the window, level with the rails, so a long filter list scrolls. */
    .fp {
        --fp-top: calc(
            var(--lux-map-controls-top) + var(--lux-map-control) +
                var(--lux-space-2)
        );
        position: fixed;
        left: var(--lux-space-3);
        top: var(--fp-top);
        z-index: 26;
        width: 300px;
        max-height: calc(
            var(--lux-window-h) - var(--fp-top) - var(--lux-zone-gap)
        );
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
        padding: var(--lux-space-3);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-surface) 95%, transparent);
        backdrop-filter: blur(8px);
        /* The pop-up of the manual selection places itself against this panel. */
        anchor-name: --lux-filter-panel;
    }
    /* Clears the docked left panel via --lux-dock-left-clear (gap + rail width + gap), so a rail-width
     change moves this panel with it instead of leaving it overlapping. */
    @media (min-width: 1024px) {
        .fp {
            left: var(--lux-dock-left-clear);
        }
    }
    /* Placed by a FloatingStack instead of by itself — it keeps its own skin and drops its geometry.
     Must stay AFTER the media query above: same specificity, so source order decides. */
    .fp--docked {
        position: static;
        left: auto;
        top: auto;
        z-index: auto;
        width: auto;
        max-height: none;
        overflow-y: visible;
    }

    .fp__sub {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-1);
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        color: var(--lux-text-muted);
    }
    .fp__count {
        display: inline-grid;
        place-items: center;
        min-width: 20px;
        height: 18px;
        padding: 0 var(--lux-space-1);
        border-radius: var(--lux-radius-full);
        background: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-size: var(--lux-text-xs);
        font-weight: 800;
    }

    .fp__combo {
        width: 100%;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
    }

    .fp__row {
        display: flex;
        gap: var(--lux-space-1);
    }
    .fp__btn {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .fp__btn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .fp__btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    /* On-state: fill + border + weight 600→800 — three cues, so it still reads without colour. */
    .fp__btn--on {
        background: var(--lux-accent-fill);
        border-color: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 800;
    }
    .fp__btn--ghost {
        background: transparent;
    }
    .fp__btn--wide {
        width: 100%;
    }

    .fp__chips {
        display: flex;
        flex-wrap: wrap;
        gap: var(--lux-space-1);
        list-style: none;
        margin: 0;
        padding: 0;
    }
    .fp__chip {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-1);
        padding: var(--lux-space-1) var(--lux-space-1) var(--lux-space-1)
            var(--lux-space-2);
        border: 1px solid var(--lux-accent-border);
        border-radius: var(--lux-radius-full);
        background: color-mix(in srgb, var(--lux-accent-fill) 12%, transparent);
        font-size: var(--lux-text-xs);
        color: var(--lux-text);
    }
    .fp__chip--gc {
        border-color: var(--lux-border);
        background: var(--lux-surface-2);
        padding: var(--lux-space-1) var(--lux-space-2);
    }
    .fp__chip--more {
        border-style: dashed;
        color: var(--lux-text-faint);
        padding: var(--lux-space-1) var(--lux-space-2);
    }
    .fp__chip-label {
        max-width: 150px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }
    .fp__chip-btn {
        border: 0;
        background: transparent;
        color: inherit;
        font: inherit;
        cursor: pointer;
        padding: 0;
    }
    .fp__chip-btn:hover {
        color: var(--lux-accent-strong);
        text-decoration: underline;
    }
    .fp__chip-x {
        border: 0;
        background: transparent;
        color: var(--lux-text-faint);
        cursor: pointer;
        font-size: var(--lux-text-xs);
        line-height: 1;
        padding: var(--lux-space-1);
    }
    .fp__chip-x:hover {
        color: var(--lux-danger-fg);
    }
    .fp__tag {
        padding: 0 var(--lux-space-1);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface-2);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.03em;
        color: var(--lux-text-faint);
    }
    .fp__num {
        width: 62px;
        padding: var(--lux-space-1);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text);
        font-size: var(--lux-text-xs);
        font-variant-numeric: tabular-nums;
    }
    .fp__unit {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }

    .fp__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }
    .fp__prompt {
        font-size: var(--lux-text-xs);
        font-weight: 700;
        color: var(--lux-accent-strong);
    }
    .fp__error {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-danger-fg);
    }

    .fp__sel {
        border-top: 1px solid var(--lux-border);
        padding-top: var(--lux-space-1_5);
    }

    .fp__blocked {
        border-top: 1px solid var(--lux-border);
        padding-top: var(--lux-space-1_5);
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
    .fp__blocked > summary {
        cursor: pointer;
        font-weight: 700;
        color: var(--lux-text-muted);
    }
    .fp__blocked-row {
        margin-top: var(--lux-space-1);
        line-height: 1.35;
    }
</style>
