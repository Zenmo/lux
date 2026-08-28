<script lang="ts">
  // ── v4 "Quiet" — loud only when it has something to say ────────────────────────────────────────
  // The argument against the other three: for most of a session there is nothing to run. Every one
  // of them still paints a full-strength accent block over the middle of the map, so the loudest
  // thing on the screen is a button whose answer is usually "nothing to do". This one inverts that.
  // At rest it is a plain outlined chip in the app's ordinary ink. The moment an edit is staged it
  // fills accent, takes the count, and grows the sentence — the escalation IS the message.
  //
  // The risk to weigh: a quiet control is a control people have to find. It keeps its place, its
  // icon and its words the whole time, so it never moves or renames itself — only its volume
  // changes. Whether that is enough is the question this variant puts on the table.
  import { icon } from '../../resultsIcons'
  import type { CalcBarViewProps } from './types'

  let { state, label, note, staged, busy, ariaLabel, onrun }: CalcBarViewProps = $props()

  // The sentence is drawn only when it says something has to happen. At rest it stays in `title`
  // and in the live region, so the quiet state is quiet on screen without going silent.
  const loud = $derived(state !== 'rest')
</script>

<button
  type="button"
  class="cb-quiet"
  data-testid="rc-calc"
  data-state={state}
  disabled={busy}
  title={note}
  aria-label={ariaLabel}
  onclick={onrun}>
  <span class="cb-quiet__ic" aria-hidden="true">
    {#if busy}<span class="cb-spinner"></span>{:else}{@html icon('play', 18)}{/if}
  </span>
  <span class="cb-quiet__label">{label}</span>
  {#if state === 'stale'}<span class="cb-quiet__count" aria-hidden="true">{staged}</span>{/if}
  {#if loud}
    <span class="cb-quiet__note">{note}</span>
  {:else}
    <span class="sr-only" aria-live="polite">{note}</span>
  {/if}
</button>

<style>
  .cb-quiet {
    display: inline-flex;
    align-items: center;
    gap: var(--lux-space-2);
    max-width: 100%;
    min-height: 34px;
    padding: 5px 14px;
    background: var(--lux-surface);
    color: var(--lux-text);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    box-shadow: var(--lux-shadow-1);
    cursor: pointer;
    transition: background 140ms ease, border-color 140ms ease, color 140ms ease;
  }
  .cb-quiet:hover:not(:disabled) { border-color: var(--lux-accent); color: var(--lux-accent); }
  .cb-quiet:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .cb-quiet:disabled { cursor: progress; }
  .cb-quiet__ic { display: inline-flex; flex: none; }
  .cb-quiet__label {
    flex: none;
    font: 700 var(--lux-text-sm)/1.2 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
  }
  .cb-quiet__note {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--lux-text-xs);
    line-height: 1.25;
  }
  .cb-quiet__count {
    flex: none;
    min-width: 20px;
    padding: 1px 6px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-on-accent);
    color: var(--lux-accent-fill);
    font: 800 var(--lux-text-xs)/1.5 var(--lux-font-heading);
    text-align: center;
  }
  /* The escalation. Three cues at once — fill, ink and a bottom rule — so it does not depend on
     anyone seeing the teal, and a bigger shadow so the chip lifts further off the map. */
  .cb-quiet[data-state='stale'],
  .cb-quiet[data-state='busy'] {
    background: var(--lux-accent-fill);
    border-color: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    box-shadow: var(--lux-shadow-2);
  }
  .cb-quiet[data-state='stale'] { box-shadow: var(--lux-shadow-2), inset 0 -3px 0 var(--lux-on-accent); }
  .cb-quiet[data-state='stale']:hover:not(:disabled) { background: var(--lux-accent-fill-hover); color: var(--lux-on-accent); }
  .cb-quiet[data-state='stale'] .cb-quiet__note { font-weight: 700; }
  /* Done is a different kind of loud: the answer arrived, so it says so in accent ink on the quiet
     ground it is about to return to, rather than shouting in a fill it no longer needs. */
  .cb-quiet[data-state='flash'] { border-color: var(--lux-accent); color: var(--lux-accent); }
  .cb-quiet[data-state='flash'] .cb-quiet__note { font-weight: 700; }
  .cb-spinner {
    flex: none;
    width: 16px; height: 16px;
    border: 2px solid currentColor;
    border-top-color: transparent;
    border-radius: var(--lux-radius-full);
    animation: cb-spin 900ms linear infinite;
  }
  @keyframes cb-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) {
    .cb-spinner { animation-duration: 0.01ms; }
    .cb-quiet { transition: none; }
  }
</style>
