<script lang="ts">
  import { t, tf } from '../../i18n/labels'
  import { fmt1 } from '../../format.js'
  import type { CompanyDoc } from '../../company'

  let { doc }: { doc: CompanyDoc | null } = $props()

  const capStatus = (value: number | null | undefined): string =>
    t(typeof value === 'number' && Number.isFinite(value) ? 'company.cap.known' : 'company.cap.unknown')
</script>

<section class="lux-panel cap" aria-label={t('company.cap.aria')}>
  <table class="cap__table">
    <thead>
      <tr><th scope="col">{t('company.cap.colType')}</th><th scope="col">{t('company.cap.colStatus')}</th><th scope="col">{t('company.cap.colValue')}</th></tr>
    </thead>
    <tbody>
      <tr>
        <th scope="row">{t('company.capacity.physical')}</th>
        <td>{capStatus(doc?.physicalCapacity_kW)}</td>
        <td class="cap__num">{fmt1(doc?.physicalCapacity_kW)} kW</td>
      </tr>
      <tr>
        <th scope="row">{t('company.capacity.delivery')}</th>
        <td>{capStatus(doc?.contractedDelivery_kW)}</td>
        <td class="cap__num">{fmt1(doc?.contractedDelivery_kW)} kW</td>
      </tr>
      <tr>
        <th scope="row">{t('company.capacity.feedin')}</th>
        <td>{capStatus(doc?.contractedFeedin_kW)}</td>
        <td class="cap__num">{fmt1(doc?.contractedFeedin_kW)} kW</td>
      </tr>
    </tbody>
  </table>
  {#if doc}
    <p class="cap__coverage" data-testid="company-coverage">
      {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
    </p>
  {/if}
</section>

<style>
  .cap { padding: var(--lux-space-2) var(--lux-space-3); min-width: 260px; }
  .cap__table { border-collapse: collapse; font-size: var(--lux-text-xs); }
  .cap__table th, .cap__table td {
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
  .cap__table tbody th { font-weight: 400; color: var(--lux-text); }
  .cap__num { font-variant-numeric: tabular-nums; text-align: right; white-space: nowrap; }
  .cap__coverage { margin-top: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
</style>
