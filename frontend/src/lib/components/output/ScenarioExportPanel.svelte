<script lang="ts">
    import { API_BASE } from "../../client"
    import { downloadBlob } from "../../chartExport"
    import { t, type LabelKey } from "../../i18n/labels"
    import { getLuxContextReader, type LuxScope } from "../../luxContext"
    import { icon } from "../../resultsIcons"

    const EXPORT_FILE_NAME = "Export_scenario_output.xlsx"

    const readContext = getLuxContextReader()

    let scenarioName = $state("")
    let working = $state(false)
    let errorKey = $state<LabelKey | null>(null)

    const nameFilledIn = $derived(scenarioName.trim().length > 0)

    function scopeParams(scope: LuxScope): Record<string, string> {
        switch (scope.kind) {
            case "gc":
                return { scope: "gc", id: scope.gridConnectionId }
            case "coop":
                return scope.coopId
                    ? { scope: "coop", coop: scope.coopId }
                    : { scope: "coop", ids: scope.gridConnectionIds.join(",") }
            case "node":
                return { scope: "node", id: scope.gridNodeId }
            default:
                return {}
        }
    }

    function post(
        path: string,
        params: Record<string, string>,
    ): Promise<Response> {
        const query = new URLSearchParams({
            dataset: readContext().dataset,
            ...params,
        })
        return fetch(`${API_BASE}${path}?${query}`, { method: "POST" })
    }

    async function run(
        action: () => Promise<void>,
        failureKey: LabelKey,
    ): Promise<void> {
        working = true
        errorKey = null
        try {
            await action()
        } catch (error) {
            console.error("[scenario-export] failed", error)
            errorKey = failureKey
        } finally {
            working = false
        }
    }

    const exportScenario = (): Promise<void> =>
        run(async () => {
            const response = await post("/scenario-export", {
                name: scenarioName.trim(),
                ...scopeParams(readContext().scope),
            })
            if (!response.ok) {
                throw new Error(await response.text())
            }
            downloadBlob(await response.blob(), EXPORT_FILE_NAME)
        }, "scenarioExport.exportFailed")

    const clearExport = (): Promise<void> =>
        run(async () => {
            const response = await post("/scenario-export/clear", {})
            if (!response.ok) {
                throw new Error(await response.text())
            }
        }, "scenarioExport.clearFailed")
</script>

<div class="sx" data-testid="scenario-export">
    <div class="sx__head">
        <h3 class="sx__title">{t("results.chartTitle.scenarioExport")}</h3>
        <button
            type="button"
            class="sx__clear"
            data-testid="scenario-export-clear"
            disabled={working}
            onclick={clearExport}
        >
            {t("scenarioExport.clear")}
        </button>
    </div>
    <label class="sx__label" for="sx-name">
        {t("scenarioExport.nameLabel")}
    </label>
    <input
        id="sx-name"
        class="sx__input"
        type="text"
        data-testid="scenario-export-name"
        disabled={working}
        bind:value={scenarioName}
    />
    <button
        type="button"
        class="sx__export"
        data-testid="scenario-export-run"
        disabled={working || !nameFilledIn}
        onclick={exportScenario}
    >
        <span>{t("scenarioExport.export")}</span>
        {@html icon("download", 22)}
    </button>
    {#if errorKey}
        <p class="sx__error" role="alert">{t(errorKey)}</p>
    {/if}
</div>

<style>
    .sx {
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: var(--lux-space-2);
        padding: var(--lux-space-3);
    }
    .sx__head {
        position: relative;
        display: flex;
        justify-content: center;
        align-items: center;
        width: 100%;
        min-height: 32px;
    }
    .sx__title {
        margin: 0;
        font: 700 var(--lux-text-lg)/1.2 var(--lux-font-heading);
        color: var(--lux-text);
    }
    .sx__clear {
        position: absolute;
        right: 0;
        padding: var(--lux-space-1) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 400 var(--lux-text-xs)/1.3 var(--lux-font-body);
        color: var(--lux-text);
        cursor: pointer;
    }
    .sx__clear:disabled {
        cursor: not-allowed;
        opacity: 0.6;
    }
    .sx__label {
        margin-top: var(--lux-space-2);
        font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
        color: var(--lux-text);
    }
    .sx__input {
        width: min(100%, 240px);
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 400 var(--lux-text-sm)/1.3 var(--lux-font-body);
        color: var(--lux-text);
    }
    .sx__input:focus {
        outline: 2px solid var(--lux-accent-border);
        outline-offset: 0;
    }
    .sx__export {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: var(--lux-space-2);
        width: min(100%, 240px);
        margin-top: var(--lux-space-3);
        padding: var(--lux-space-2) var(--lux-space-3);
        border: 1px solid var(--lux-accent-fill);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-accent-fill);
        font: 800 var(--lux-text-lg)/1.2 var(--lux-font-body);
        color: var(--lux-on-accent);
        cursor: pointer;
    }
    .sx__export:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
    }
    .sx__export:disabled {
        cursor: not-allowed;
        opacity: 0.6;
    }
    .sx__export :global(svg) {
        fill: none;
        stroke: currentColor;
        stroke-width: 1.8;
    }
    .sx__error {
        margin: 0;
        font: 400 var(--lux-text-xs)/1.3 var(--lux-font-body);
        color: var(--lux-danger-fg);
    }
</style>
