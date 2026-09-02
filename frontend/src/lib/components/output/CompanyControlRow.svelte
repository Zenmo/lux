<script lang="ts">
  import Slider from '../input/Slider.svelte'
  import Checkbox from '../common/Checkbox.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import type { CompanyControl } from '../../company'

  let { control, label, value, showSources = false, oninput }: {
    control: CompanyControl
    label: string
    value: number
    showSources?: boolean
    oninput: (id: string, value: number) => void
  } = $props()
</script>

{#if control.kind === 'slider'}
  <div>
    <Slider def={{ id: control.id, label, unit: control.unit ?? '', min: control.min ?? 0, max: control.max ?? 1, step: control.step ?? 1 }}
            {value}
            {oninput} />
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{control.id} → {control.source}</p>{/if}
  </div>
{:else if control.kind === 'radio'}
  <!-- An option the engine can't build is disabled inside the control itself, with its reason spelled
       out underneath — never colour alone. -->
  <div>
    <div class="text-xs font-semibold text-text">{label}</div>
    <div class="mt-1">
      <SegmentedControl
        as="radio"
        layout="wrap"
        size="sm"
        ariaLabel={label}
        testid="company-radio"
        {value}
        onselect={(selectedValue) => oninput(control.id, selectedValue)}
        options={(control.options ?? []).map((optionLabel, index) => ({
          value: index,
          label: optionLabel,
          disabled: (control.disabledOptions ?? []).includes(index),
          testid: 'company-radio-option',
        }))} />
    </div>
    {#if control.optionReason}
      <p class="mt-1 text-xs leading-snug text-muted" data-testid="company-option-reason">{control.optionReason}</p>
    {/if}
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{control.id} → {control.source}</p>{/if}
  </div>
{:else}
  <div>
    <Checkbox def={{ id: control.id, label }}
              {value}
              {oninput} />
    {#if control.boundsSource}
      <p class="mt-0.5 text-xs text-faint">bereik: {control.boundsSource}</p>
    {/if}
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{control.id} → {control.source}</p>{/if}
  </div>
{/if}
