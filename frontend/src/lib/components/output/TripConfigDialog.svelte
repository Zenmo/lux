<script lang="ts">
  import { t } from '../../i18n/labels'
  import type { StoredTripConfig } from '../../company'

  interface ConfirmPayload {
    matrix: boolean[][]
    weeklyTravelDistance_km: number
    dailyDistinction: boolean
    activeDays: string[]
  }

  let { vehicleType, stored, resetAvailable = false, resetLabel = '', working = false, message = null,
    onconfirm, onreset, onclose }: {
    vehicleType: string
    stored: StoredTripConfig | null | undefined
    resetAvailable?: boolean
    resetLabel?: string
    working?: boolean
    message?: string | null
    onconfirm: (payload: ConfirmPayload) => void
    onreset: () => void
    onclose: () => void
  } = $props()

  // Stored matrix is day-of-week 0..6 starting Sunday; the dialog shows Monday first, so DAY_INDEX maps
  // between the two rather than assuming they line up.
  const DAY_NAMES = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const
  const DAY_INDEX = [1, 2, 3, 4, 5, 6, 0]
  const DAY_LABEL_KEYS = ['company.day.mon', 'company.day.tue', 'company.day.wed', 'company.day.thu',
    'company.day.fri', 'company.day.sat', 'company.day.sun'] as const
  const DAY_LABELS = $derived(DAY_LABEL_KEYS.map((key) => t(key)))

  let tripGrid = $state<boolean[][]>([])
  let tripKm = $state(0)
  let tripDaily = $state(false)
  let tripDays = $state<string[]>([...DAY_NAMES])

  $effect(() => {
    void vehicleType
    const storedConfig = stored
    tripGrid = Array.from({ length: 7 }, (_, row) =>
      Array.from({ length: 24 }, (_, hour) => !!storedConfig?.matrix?.[DAY_INDEX[row]]?.[hour]))
    tripKm = storedConfig?.weeklyTravelDistance_km ?? 0
    tripDaily = storedConfig?.dailyDistinctionEnabled ?? false
    tripDays = storedConfig?.activeDays?.length ? [...storedConfig.activeDays] : [...DAY_NAMES]
  })

  function toggleCell(row: number, hour: number) {
    const next = tripGrid.map((dayRow) => [...dayRow])
    next[row][hour] = !next[row][hour]
    // With per-day distinction off, every day mirrors Monday.
    if (!tripDaily) for (let dayIdx = 0; dayIdx < 7; dayIdx++) next[dayIdx][hour] = next[row][hour]
    tripGrid = next
  }

  function confirm() {
    // Convert back to the stored day order for the engine.
    const matrix = Array.from({ length: 7 }, () => Array.from({ length: 24 }, () => false))
    for (let row = 0; row < 7; row++) {
      for (let hour = 0; hour < 24; hour++) {
        if (tripDays.includes(DAY_NAMES[row])) matrix[DAY_INDEX[row]][hour] = tripGrid[row][hour]
      }
    }
    onconfirm({ matrix, weeklyTravelDistance_km: tripKm, dailyDistinction: tripDaily, activeDays: tripDays })
  }
</script>

<!-- Trip configurator: the 7x24 grid itself is the control, one cell per hour. -->
<section class="lux-panel stack" data-testid="company-trip-dialog" data-vehicle={vehicleType}>
  <h3 class="stack__title stack__title--plain">{t('company.trip.heading')}</h3>
  <p class="text-xs text-muted">{t('company.trip.explain')}</p>
  <label class="mt-2 flex items-center gap-2 text-xs text-text">
    <input type="checkbox" bind:checked={tripDaily} data-testid="company-trip-daily" />
    {t('company.trip.perDay')}
  </label>
  <div class="mt-2 overflow-x-auto">
    <table class="border-separate border-spacing-[1px] text-xs">
      <thead>
        <tr><th class="pr-1 text-right font-normal text-faint"></th>
          {#each Array(24) as _, hour (hour)}<th class="w-3 font-normal text-faint">{hour % 6 === 0 ? hour : ''}</th>{/each}
        </tr>
      </thead>
      <tbody>
        {#each DAY_LABELS as dayLabel, row (dayLabel)}
          <tr>
            <th class="pr-1 text-right font-normal text-faint">
              <label class="flex items-center justify-end gap-1">
                <input type="checkbox" class="scale-75" data-testid="company-trip-day" data-day={DAY_NAMES[row]}
                       checked={tripDays.includes(DAY_NAMES[row])} disabled={!tripDaily}
                       onchange={() => (tripDays = tripDays.includes(DAY_NAMES[row])
                         ? tripDays.filter((day) => day !== DAY_NAMES[row]) : [...tripDays, DAY_NAMES[row]])} />
                {dayLabel}
              </label>
            </th>
            {#each Array(24) as _, hour (hour)}
              <td>
                <button type="button" aria-label={`${dayLabel} ${hour}:00`} aria-pressed={tripGrid[row]?.[hour] ?? false}
                        data-testid="company-trip-cell" data-row={row} data-hour={hour}
                        disabled={!tripDays.includes(DAY_NAMES[row])}
                        class="trip-cell" class:is-on={tripGrid[row]?.[hour] ?? false}
                        onclick={() => toggleCell(row, hour)}></button>
              </td>
            {/each}
          </tr>
        {/each}
      </tbody>
    </table>
  </div>
  <div class="mt-2 flex flex-wrap items-end gap-2">
    <label class="text-xs text-text">{t('company.trip.weekKm')}
      <input type="number" min="0" step="10" bind:value={tripKm} data-testid="company-trip-km"
             class="ml-1 w-24 rounded-md border border-border bg-surface px-2 py-1 text-sm text-text" />
    </label>
    <button type="button" class="lux-btn lux-btn--sm lux-btn--primary" data-testid="company-trip-confirm"
            disabled={working || tripKm <= 0} onclick={confirm}>{t('company.trip.confirm')}</button>
    {#if resetAvailable}
      <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-reset"
              disabled={working} onclick={onreset}>{resetLabel}</button>
    {/if}
    <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-cancel"
            onclick={onclose}>{t('company.trip.cancel')}</button>
  </div>
  {#if tripKm <= 0}
    <p class="mt-1 text-xs text-muted">{t('company.trip.zeroKm')}</p>
  {/if}
  {#if message}<p class="mt-1 text-xs text-text" data-testid="company-trip-msg">{message}</p>{/if}
</section>

<style>
  .stack { padding: var(--lux-space-3); }
  .stack__title--plain {
    display: block;
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }

  /* An ON trip-grid hour carries three cues — accent fill, a diagonal hatch, and a stronger border — so the
     week pattern reads in greyscale and under any colour-vision deficiency; aria-pressed covers screen readers.
     Cells are 14px: 24 columns at a 15px pitch fits the 440px right dock next to the day labels. The 2px
     corner radius is deliberately off the standard scale — the smallest token step would read as a row of
     dots at this size. */
  .trip-cell {
    width: 14px;
    height: 14px;
    padding: 0;
    border: 1px solid var(--lux-border);
    /* These are real buttons, so they follow the house corner shape; at 2px on a 14px cell the notch is
       near-invisible, which is the intent. */
    border-radius: 2px 0 2px 2px;
    background: transparent;
    cursor: pointer;
  }
  .trip-cell:disabled { opacity: 0.4; cursor: not-allowed; }
  .trip-cell.is-on {
    background-color: var(--lux-accent-fill);
    background-image: repeating-linear-gradient(
      45deg,
      transparent 0 2px,
      color-mix(in srgb, var(--lux-on-accent) 70%, transparent) 2px 3px
    );
    border-color: var(--lux-accent-strong);
  }
</style>
