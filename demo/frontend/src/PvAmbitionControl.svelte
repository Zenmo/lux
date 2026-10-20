<script lang="ts">
    // A control the library does not have: three named ambition levels that each set the household and the
    // company PV slider together. It is a plain Svelte component in the demo's own package, and it reaches
    // the model the same way a built-in control does, through the rail's context.
    import {
        getControlContext,
        getLuxContext,
        labelText,
        ElectricitySliderIds,
    } from "lux-frontend"

    const controlContext = getControlContext()
    const luxContext = getLuxContext()

    // The demo's own words, in both languages. `labelText` picks the one the header switch is on.
    const TITLE = { nl: "Zonne-ambitie", en: "Solar ambition" }
    const AMBITION_LEVELS = [
        {
            label: { nl: "Laag", en: "Low" },
            householdPv_pct: 10,
            companyPv_pct: 10,
        },
        {
            label: { nl: "Midden", en: "Medium" },
            householdPv_pct: 40,
            companyPv_pct: 35,
        },
        {
            label: { nl: "Hoog", en: "High" },
            householdPv_pct: 80,
            companyPv_pct: 70,
        },
    ]
    type AmbitionLevel = (typeof AMBITION_LEVELS)[number]

    const HOUSEHOLD_PV = ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT
    const COMPANY_PV = ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT

    /** Which level the two sliders currently stand on, or -1 when they stand on none of them. */
    const activeLevelIndex = $derived(
        AMBITION_LEVELS.findIndex(
            (level) =>
                controlContext.values[HOUSEHOLD_PV] === level.householdPv_pct
                && controlContext.values[COMPANY_PV] === level.companyPv_pct,
        ),
    )

    /** What the last run produced, when the whole model is on screen. */
    const produced_MWh = $derived(
        luxContext.scope.kind === "model"
            ? luxContext.results?.kpis.totalElectricityProduced_MWh
            : null,
    )

    function applyLevel(level: AmbitionLevel) {
        controlContext.values[HOUSEHOLD_PV] = level.householdPv_pct
        controlContext.values[COMPANY_PV] = level.companyPv_pct
        controlContext.oncommit(HOUSEHOLD_PV, level.householdPv_pct)
        controlContext.oncommit(COMPANY_PV, level.companyPv_pct)
    }
</script>

<div class="pv" data-testid="demo-pv-ambition">
    <p class="pv__label">{labelText(TITLE)}</p>
    <div class="pv__row" role="group" aria-label={labelText(TITLE)}>
        {#each AMBITION_LEVELS as level, index (level.label.nl)}
            <button
                type="button"
                class="pv__btn"
                class:is-on={activeLevelIndex === index}
                aria-pressed={activeLevelIndex === index}
                disabled={controlContext.busy}
                onclick={() => applyLevel(level)}
            >
                {labelText(level.label)}
            </button>
        {/each}
    </div>
    {#if produced_MWh != null}
        <p class="pv__note">
            Laatste run: {Math.round(produced_MWh).toLocaleString("nl-NL")} MWh opgewekt
        </p>
    {/if}
</div>

<style>
    .pv {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
    }
    .pv__label {
        font-size: var(--lux-text-sm);
        font-weight: 600;
        color: var(--lux-text);
    }
    .pv__row {
        display: flex;
        gap: var(--lux-space-1);
    }
    .pv__btn {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 600 var(--lux-text-xs) / 1.2 var(--lux-font-body);
        color: var(--lux-text-muted);
        cursor: pointer;
    }
    .pv__btn:hover:not(:disabled) {
        border-color: var(--lux-accent);
        color: var(--lux-accent);
    }
    .pv__btn.is-on {
        border-color: var(--lux-accent);
        background: var(--lux-accent-subtle);
        color: var(--lux-text);
    }
    .pv__btn:disabled {
        opacity: 0.5;
        cursor: default;
    }
    .pv__note {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }
</style>
