<script lang="ts">
  // Exact LUX KPI DOM (DESIGN.md §5 / dc.html §04): .lux-panel > .lux-kpi > (label, value[+unit], context).
  // `deltaText` = optioneel verschil t.o.v. de Huidige situatie (al voorzien van +/− teken); neutraal getoond
  // (geen goed/fout-kleur, want "meer export" is niet universeel goed) — het teken draagt de richting.
  let { label, value, unit = '', context = '', good = false, deltaText = '' }: {
    label: string
    value: string | number
    unit?: string
    context?: string
    good?: boolean
    deltaText?: string
  } = $props()
</script>

<div class="lux-panel lux-kpi">
  <div class="lux-kpi-label">{label}</div>
  <div class="lux-kpi-value" class:text-success-fg={good}>
    {value}{#if unit}<span class="lux-kpi-unit">{unit}</span>{/if}
  </div>
  {#if deltaText}<div class="mt-1 text-xs font-semibold text-accent tabular-nums" title="Verschil t.o.v. de Huidige situatie">{deltaText}<span class="font-normal text-faint"> t.o.v. nu</span></div>{/if}
  {#if context}<div class="mt-1 text-xs text-faint">{context}</div>{/if}
</div>
