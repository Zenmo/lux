<script lang="ts">
    // The badge that marks an element as NOT fed by real engine output ("DEMO DATA").
    //
    // Colourblind rule: meaning lives in TEXT and SHAPE — a dashed outline and a warning glyph. Remove
    // all colour and the badge still reads.
    //
    // Refuses to render for an element not in the register (lib/demoData.ts), so a badge can never be
    // stuck on by hand without going through it.
    import { t } from "../../i18n/labels"
    import { demoRow } from "../../demoData"

    let { id, compact = false }: { id: string; compact?: boolean } = $props()
    const row = $derived(demoRow(id))
</script>

{#if row}
    <span
        class="inline-flex items-center gap-1 rounded border border-dashed border-[var(--lux-text-faint)]
           bg-[var(--lux-surface-2,transparent)] px-1.5 py-0.5 align-middle font-semibold uppercase
           tracking-wide text-[var(--lux-text)] {compact
            ? 'text-[10px]'
            : 'text-[11px]'}"
        data-testid="demo-badge"
        data-demo-id={id}
        title={`${t("badge.demoData.explain")}\n\n${row.source}`}
    >
        <svg
            viewBox="0 0 24 24"
            width="11"
            height="11"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
        >
            <path d="M12 3 2 20h20L12 3z" />
            <path d="M12 10v4M12 17h.01" />
        </svg>
        {t("badge.demoData")}
    </span>
{/if}
