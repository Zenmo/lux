<script lang="ts">
  // THE TINTED CONTEXT CARD that sits under the type buttons — the tab PAGE. Tinted by the type whose tab
  // is open, blocky title with that type's icon, then whatever the page is: sliders on the main screen, the
  // e-hub body, the Bedrijfsportaal's stack of company controls.
  //
  // It left ControlPanel with TypeTabs, for the same reason: the tint, the dark-mode mix and the title are
  // what make a page belong to its button, and a second copy of those rules is a second thing to keep true.
  import TypeIcon from './TypeIcon.svelte'
  import type { Snippet } from 'svelte'

  let { id, labelledBy, type, page = undefined, title, testid = undefined, tight = false,
        busy = false, scope = undefined, children }: {
    id: string
    /** The DOM id of the tab this page belongs to (TypeTabs' `idPrefix`-`id`). */
    labelledBy: string
    /** Which of the four looks it wears — the same value the tab carries. */
    type: string
    /** Which page of that type is open, when the type has more than one. */
    page?: string
    title: string
    testid?: string
    /** Slider rows sit tighter than the card's default gap. */
    tight?: boolean
    /**
     * #155 — WHOSE page this is, as `data-scope`. On the main screen the same card can carry the whole
     * model's sliders or one energy hub's, and they look identical by design; this makes which one is on
     * screen readable from the DOM instead of only from the sentence inside it.
     */
    scope?: string
    busy?: boolean
    children: Snippet
  } = $props()
</script>

<!-- A <div>, not a <section>: `role="tabpanel"` on a sectioning element trips Svelte's
     a11y_no_noninteractive_element_to_interactive_role check. -->
<div
  {id}
  role="tabpanel"
  aria-labelledby={labelledBy}
  tabindex="0"
  class="card"
  data-type={type}
  data-page={page}
  data-scope={scope}
  data-testid={testid}>
  <h3 class="card__title">
    <span class="card__icon"><TypeIcon id={type} /></span>
    <span>{title}</span>
  </h3>
  <div class="card__body" class:is-controls={tight} class:is-busy={busy}>{@render children()}</div>
</div>

<style>
  .card {
    --card-tint: var(--lux-type-electricity-card);
    padding: var(--lux-space-4);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-lg);
    box-shadow: var(--lux-shadow-1);
    background: var(--card-tint);
  }
  .card[data-type='warmte'] { --card-tint: var(--lux-type-heat-card); }
  .card[data-type='mobility'] { --card-tint: var(--lux-type-transport-card); }
  /* E-hub's pale teal tint, on the same card shell the other three types share. */
  .card[data-type='ehub'] { --card-tint: var(--lux-type-ehub-card); }
  /* Card tints are light-theme colours; dark mode mixes the same hue into the dark surface instead so
     text tokens keep working. */
  :global([data-theme='dark']) .card { background: color-mix(in srgb, var(--card-tint) 18%, var(--lux-surface)); }

  .card__title {
    display: flex; align-items: center; gap: var(--lux-space-2);
    margin: 0 0 var(--lux-space-4);
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    letter-spacing: 0.04em; text-transform: uppercase; color: var(--lux-text);
  }
  .card__icon { display: grid; place-items: center; color: var(--lux-text); }

  .card__body { display: flex; flex-direction: column; gap: var(--lux-space-5); }
  .card__body.is-controls { gap: var(--lux-space-4); }
  .card__body.is-busy { opacity: 0.6; }
</style>
