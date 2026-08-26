<script lang="ts">
  // Exact LUX KPI DOM (DESIGN.md §5 / dc.html §04): .lux-panel > .lux-kpi > (label, value[+unit], context).
  // `deltaText` = optioneel verschil t.o.v. de Huidige situatie (al voorzien van +/− teken); neutraal getoond
  // (geen goed/fout-kleur, want "meer export" is niet universeel goed) — het teken draagt de richting.
  //
  // COLOURBLIND RULE (E2, audit §7 row 6). `good` used to turn the value green and change nothing else, so
  // the meaning "this number is on target" rode on colour alone. It now also carries a check glyph — the
  // same mark and the same reasoning as CustomButton's selected state. Remove all colour and it still reads.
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
