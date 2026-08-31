<script lang="ts">
  // DOM shape matches DESIGN.md §5: .lux-panel > .lux-kpi > (label, value[+unit], context).
  // `deltaText` is the signed delta vs. the baseline scenario, shown in a neutral colour since a bigger
  // number isn't always "good" (e.g. more export) — the +/- sign alone carries the direction.
  //
  // Colourblind rule: "good" must not rely on colour alone, so it also renders a check glyph (same mark
  // and reasoning as CustomButton's selected state). Strip all colour and it still reads.
  let { label, value, unit = '', context = '', good = false, deltaText = '' }: {
    label: string
    value: string | number
    unit?: string
    context?: string
    good?: boolean
    deltaText?: string
  } = $props()
  import { t } from '../../i18n/labels'
</script>

<div class="lux-panel lux-kpi">
  <div class="lux-kpi-label">{label}</div>
  <div class="lux-kpi-value" class:text-success-fg={good} data-good={good ? 'true' : undefined}>
    {#if good}<svg class="kpi-mark" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor"
                   stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 6 9 17l-5-5"/></svg>{/if}{value}{#if unit}<span class="lux-kpi-unit">{unit}</span>{/if}
  </div>
  {#if deltaText}<div class="mt-1 text-xs font-semibold text-accent tabular-nums" title={t('kpi.deltaTitle')}>{deltaText}<span class="font-normal text-faint">{t('kpi.deltaSuffix')}</span></div>{/if}
  {#if context}<div class="mt-1 text-xs text-faint">{context}</div>{/if}
</div>

<style>
  /* The shape half of the "good" cue: sits on the value's baseline, one tight gap (--lux-space-1_5) away. */
  .kpi-mark { display: inline-block; vertical-align: baseline; margin-right: var(--lux-space-1_5); }
</style>
