<script lang="ts">
    // Downloads the model and the results of its simulated year as an ESDL file (TNO's Energy System Description
    // Language). The app decides what a click does: it may ask to simulate the year first.
    import { t } from "../../i18n/labels"

    let {
        onclick,
        busy = false,
    }: {
        onclick: () => void | Promise<void>
        /** Something is running, the export among it: the button waits. */
        busy?: boolean
    } = $props()
</script>

<button
    type="button"
    class="flex h-[29px] cursor-pointer items-center gap-1.5 rounded-sm border border-border px-2.5 font-heading text-sm font-semibold text-muted transition hover:bg-border/40 hover:text-text disabled:cursor-default disabled:opacity-50 disabled:hover:bg-transparent"
    onclick={() => void onclick()}
    disabled={busy}
    title={t("app.esdlExport.hint")}
    aria-label={t("app.esdlExport.hint")}
    data-testid="esdl-export-button"
>
    <!-- download -->
    <svg
        class="h-[15px] w-[15px]"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2.5"
        aria-hidden="true"
    >
        <path d="M12 4v11M7 10l5 5 5-5M5 20h14" />
    </svg>
    {t("app.esdlExport")}
</button>
