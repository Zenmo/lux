<script lang="ts">
  // THE FOUR TYPE BUTTONS — Elektriciteit · Warmte · Transport · and a fourth (E-hub on the main screen,
  // Aansluiting in the Bedrijfsportaal), as ONE component, because two screens have to draw them the same.
  // They were written for ControlPanel (Z1) and lived there alone until the Bedrijfsportaal asked for the
  // same row; copying the markup and the six colour rules would have meant two places to keep identical, so
  // the row moved here whole and both screens render this.
  //
  // Colour is never the only cue, exactly as before: the active button has a fill AND a 2 px border AND
  // weight 800 AND its own icon shape, so the row still reads in greyscale.
  import TypeIcon from './TypeIcon.svelte'
  import { rovingTabs } from '../../tablist.js'

  export interface TypeTab {
    /** What `onpick` hands back — the caller's own id for this tab. */
    readonly id: string
    /** Which of the four looks it wears (icon + colour): electricity | warmte | mobility | ehub. */
    readonly type: string
    readonly label: string
    /** Rendered, but announced as unavailable — never hidden (a missing button explains nothing). */
    readonly disabled?: boolean
    readonly title?: string
    readonly testid?: string
    /**
     * #155 — draw a small dot in this button's corner. It says "there is something standing behind this
     * tab" for a tab that is NOT the selected one: with an energy hub built, picking Elektriciteit leaves
     * the hub alive and its sliders on screen, and without a marker the row would look exactly as it does
     * when no hub exists at all. Shape, not colour alone: the dot is either there or it is not.
     */
    readonly marked?: boolean
  }

  let { tabs, active, ariaLabel, idPrefix, controls, testid = undefined, onpick }: {
    tabs: readonly TypeTab[]
    /** The selected tab's id, or null when the selection lives somewhere else entirely. */
    active: string | null
    ariaLabel: string
    /** Prefix for each button's DOM id, so a panel can point back at its tab with aria-labelledby. */
    idPrefix: string
    /** The id of the tabpanel these tabs drive. */
    controls: string
    testid?: string
    onpick: (id: string) => void
  } = $props()
</script>

<div class="types" role="tablist" aria-label={ariaLabel} use:rovingTabs data-testid={testid}>
  {#each tabs as tab (tab.id)}
    <button
      type="button"
      role="tab"
      id={`${idPrefix}-${tab.id}`}
      aria-selected={active === tab.id}
      aria-controls={controls}
      aria-disabled={tab.disabled ? 'true' : undefined}
      class="type"
      data-type={tab.type}
      data-testid={tab.testid}
      title={tab.title}
      data-marked={tab.marked ? 'true' : undefined}
      onclick={() => onpick(tab.id)}>
      <span class="type__icon"><TypeIcon id={tab.type} /></span>
      <span class="type__label">{tab.label}</span>
      {#if tab.marked}<span class="type__dot" aria-hidden="true"></span>{/if}
    </button>
  {/each}
</div>

<style>
  /* One row of equal columns, whatever the count: `minmax(0, 1fr)` is what lets a long word ellipsis
     instead of pushing the row wider than its panel. */
  .types {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: minmax(0, 1fr);
    gap: var(--lux-space-2);
  }
  .type {
    position: relative;              /* the marker dot hangs in this button's corner (#155) */
    display: flex; flex-direction: column; align-items: center; justify-content: flex-start;
    gap: var(--lux-space-1_5);
    min-height: 66px; padding: var(--lux-space-2) 2px;
    border: 1px solid var(--lux-border); border-radius: var(--lux-radius-md);
    background: var(--lux-surface); color: var(--lux-text);
    font: 600 var(--lux-text-xs)/1.15 var(--lux-font-body);
    cursor: pointer;
    transition: border-color var(--lux-transition), background var(--lux-transition);
  }
  .type:hover { border-color: var(--lux-accent-border); }
  .type[aria-disabled='true'] { opacity: 0.55; }
  .type__icon { display: grid; place-items: center; height: 20px; }
  /* #155 — the "something stands behind this tab" marker, in the corner like the count on the filter
     button in the top bar. */
  .type__dot {
    position: absolute; top: 4px; right: 4px;
    width: 7px; height: 7px; border-radius: var(--lux-radius-full);
    background: var(--lux-accent-fill);
  }
  .type__label { text-align: center; overflow-wrap: anywhere; }

  /* Inactive: the icon carries the type's own colour, so the row reads as four different things before
     anything is selected. */
  .type[data-type='electricity'] .type__icon { color: var(--lux-type-electricity); }
  .type[data-type='warmte'] .type__icon { color: var(--lux-type-heat); }
  .type[data-type='mobility'] .type__icon { color: var(--lux-type-transport); }
  .type[data-type='ehub'] .type__icon { color: var(--lux-accent); }

  /* Active: fill + 2px border + weight 800 + the word, four cues on top of the hue. */
  .type[aria-selected='true'] {
    border-width: 2px; padding: calc(var(--lux-space-2) - 1px) 1px;
    font-weight: 800; color: var(--lux-type-ink);
  }
  .type[aria-selected='true'] .type__icon { color: var(--lux-type-ink); }
  .type[data-type='electricity'][aria-selected='true'] { background: var(--lux-type-electricity); border-color: var(--lux-type-electricity); }
  .type[data-type='warmte'][aria-selected='true'] { background: var(--lux-type-heat); border-color: var(--lux-type-heat); }
  .type[data-type='mobility'][aria-selected='true'] { background: var(--lux-type-transport); border-color: var(--lux-type-transport); }
  .type[data-type='ehub'][aria-selected='true'] { background: var(--lux-type-ehub); border-color: var(--lux-type-ehub); }
</style>
