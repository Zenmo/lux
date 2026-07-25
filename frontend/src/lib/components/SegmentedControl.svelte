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

<style>
  /* E4 — the remake's tab-label style, mapped, and the one piece of its geometry that does NOT apply here.
     Spec (REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea §2.1): the four tab buttons are
     RoundedRectangle 92.5x92.5 with an icon on top and the label underneath in HOLONline 14 CENTER,
     colour dimgray (AnyLogic -9868951).
       - LABEL COLOUR: that value is theme-deaf, so it cannot ship as-is. The nearest LUX token by value
         is --lux-text-faint in the light theme (within 7/255 on one channel, 1/255 on the other two),
         but faint is declared "alleen voor niet-essentiele metadata" and a tab label carries the choice,
         so this maps to --lux-text-muted — which is what .lux-seg button already uses.
         Nothing to change; recorded so the mapping is not re-litigated.
       - LABEL SIZE: 14 px is off the LUX type scale (12/13/15/18). Taken one step down to 13 px
         (--lux-text-sm) rather than up to 15, so a four-option strip still fits the header.
       - CENTER: buttons centre their text already.
       - 92.5x92.5 RECT: deliberately NOT applied. This component is the header's dataset / view / basemap
         strip (App.svelte 1008-1010), 2-4 short options wide; the app's real four-domain tab bar — the
         actual counterpart of UI_Tabs — is ControlPanel.svelte:60, which is unit E6's file, not E4's.
         The square-rect geometry is handed to E6 in this PR's body rather than forced on the wrong control. */
  .lux-seg button { font-size: var(--lux-text-sm); }
</style>
