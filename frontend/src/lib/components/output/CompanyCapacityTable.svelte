<script lang="ts">
    import { t } from "../../i18n/labels"
    import { fmt1 } from "../../format.js"
    import type { CompanyResponse } from "lux-shared"

    let { doc }: { doc: CompanyResponse | null } = $props()

    // JUST THE TABLE. It used to bring its own `lux-panel` and the coverage sentence with it, because it
    // stood alone in the portal's header; it sits inside the "Geselecteerde aansluiting" card now, which is
    // already a panel, and the sentence went with the second round of feedback.

    const capStatus = (value: number | null | undefined): string =>
        t(
            typeof value === "number" && Number.isFinite(value)
                ? "company.cap.known"
                : "company.cap.unknown",
        )
</script>

<table class="cap__table" aria-label={t("company.cap.aria")}>
    <thead>
        <tr>
            <th scope="col">{t("company.cap.colType")}</th>
            <th scope="col">{t("company.cap.colStatus")}</th>
            <th scope="col">{t("company.cap.colValue")}</th>
        </tr>
    </thead>
    <tbody>
        <tr>
            <th scope="row">{t("company.capacity.physical")}</th>
            <td>{capStatus(doc?.physicalCapacity_kW)}</td>
            <td class="cap__num">{fmt1(doc?.physicalCapacity_kW)} kW</td>
        </tr>
        <tr>
            <th scope="row">{t("company.capacity.delivery")}</th>
            <td>{capStatus(doc?.contractedDelivery_kW)}</td>
            <td class="cap__num">{fmt1(doc?.contractedDelivery_kW)} kW</td>
        </tr>
        <tr>
            <th scope="row">{t("company.capacity.feedin")}</th>
            <td>{capStatus(doc?.contractedFeedin_kW)}</td>
            <td class="cap__num">{fmt1(doc?.contractedFeedin_kW)} kW</td>
        </tr>
    </tbody>
</table>

<style>
    .cap__table {
        width: 100%;
        border-collapse: collapse;
        font-size: var(--lux-text-xs);
    }
    .cap__table th,
    .cap__table td {
        padding: 2px var(--lux-space-2);
        text-align: left;
        border-bottom: 1px solid var(--lux-border);
    }
    .cap__table thead th {
        font-weight: 700;
        color: var(--lux-text-muted);
        background: var(--lux-surface-2);
        white-space: nowrap;
    }
    .cap__table tbody th {
        font-weight: 400;
        color: var(--lux-text);
    }
    .cap__num {
        font-variant-numeric: tabular-nums;
        text-align: right;
        white-space: nowrap;
    }
</style>
