<script>
  // Styleguide .lux-seg (DESIGN.md §5). options: [{value, label}]. Two-way via $bindable.
  import { rovingTabs } from '../tablist.js'
  let { options = [], value = $bindable(), ariaLabel = '' } = $props()
</script>

<div class="lux-seg" role="tablist" aria-label={ariaLabel} use:rovingTabs>
  {#each options as opt (opt.value)}
    <button role="tab" aria-selected={value === opt.value}
            class:is-active={value === opt.value}
            onclick={() => (value = opt.value)}>{opt.label}</button>
  {/each}
</div>
