<script lang="ts">
  import Slider from '../input/Slider.svelte'
  import Checkbox from '../common/Checkbox.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import type { CompanyControl } from '../../company'

  let { c, label, value, showSources = false, oninput }: {
    c: CompanyControl
    label: string
    value: number
    showSources?: boolean
    oninput: (id: string, value: number) => void
  } = $props()
</script>

{#if c.kind === 'slider'}
  <div>
    <Slider def={{ id: c.id, label, unit: c.unit ?? '', min: c.min ?? 0, max: c.max ?? 1, step: c.step ?? 1 }}
            {value}
            {oninput} />
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
  </div>
{:else if c.kind === 'radio'}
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
        onselect={(v) => oninput(c.id, v)}
        options={(c.options ?? []).map((o, i) => ({
          value: i,
          label: o,
          disabled: (c.disabledOptions ?? []).includes(i),
          testid: 'company-radio-option',
        }))} />
    </div>
    {#if c.optionReason}
      <p class="mt-1 text-xs leading-snug text-muted" data-testid="company-option-reason">{c.optionReason}</p>
    {/if}
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
  </div>
{:else}
  <div>
    <Checkbox def={{ id: c.id, label }}
              {value}
              {oninput} />
    {#if c.boundsSource}
      <p class="mt-0.5 text-xs text-faint">bereik: {c.boundsSource}</p>
    {/if}
    {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
  </div>
{/if}