<script lang="ts">
  // ── v1 "Bar" — the shipped design, lifted out of the column ────────────────────────────────────
  // The argument: the control users already know should survive the move. This is the same accent
  // slab that was the first row of the results column — icon, bold label, state note pushed to the
  // right edge — now free-standing under the header. Nothing about how it reads changes; only where
  // it is. That makes it the safe default, and the baseline the other three have to beat.
  //
  // One thing the move does buy it: the slab is no longer welded to the panel below, so it gets the
  // brand corner and a shadow, and reads as a thing floating over the map rather than a table row.
  import { icon } from '../../resultsIcons'
  import type { CalcBarViewProps } from './types'

  let { state, label, note, staged, busy, ariaLabel, onrun }: CalcBarViewProps = $props()
</script>

<button
  type="button"
  class="cb-bar"
  data-testid="rc-calc"
  data-state={state}
  disabled={busy}
  aria-label={ariaLabel}
  onclick={onrun}>
  <span class="cb-bar__ic" aria-hidden="true">
    {#if busy}<span class="cb-spinner"></span>{:else}{@html icon('play', 18)}{/if}
  </span>
  <span class="cb-bar__label">{label}</span>
  <span class="cb-bar__note" aria-live="polite">{note}</span>
  {#if state === 'stale'}<span class="cb-bar__count" aria-hidden="true">{staged}</span>{/if}
</button>

<style>
  .cb-bar {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    width: 100%;
    min-height: 38px;
    padding: 6px 12px;
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    border: 0;
    border-radius: var(--lux-radius-md);
    box-shadow: var(--lux-shadow-2);
    text-align: left;
    cursor: pointer;
  }
  .cb-bar:hover:not(:disabled) { background: var(--lux-accent-fill-hover); }
  .cb-bar:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .cb-bar:disabled { cursor: progress; }
  .cb-bar__ic { display: inline-flex; flex: none; }
  .cb-bar__label {
    flex: none;
    font: 800 var(--lux-text-sm)/1.2 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
  }
  /* The note is the honesty of this design: three of its four states say the picture is NOT the
     inputs. It shrinks before the label does, and never wraps the slab onto a second line. */
  .cb-bar__note {
    margin-left: auto;
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--lux-text-xs);
    font-weight: 400;
    line-height: 1.25;
    text-align: right;
  }
  /* Staged edits make the slab the loudest thing on the screen — weight and an underline, not hue
     alone, so it still reads for anyone who cannot tell the two teals apart. */
  .cb-bar[data-state='stale'] {
    background: var(--lux-accent-fill-hover);
    box-shadow: var(--lux-shadow-2), inset 0 -3px 0 var(--lux-on-accent);
  }
  .cb-bar[data-state='stale'] .cb-bar__note { font-weight: 700; }
  .cb-bar[data-state='flash'] .cb-bar__note { font-weight: 800; }
  .cb-bar__count {
    flex: none;
    min-width: 20px;
    padding: 1px 6px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-on-accent);
    color: var(--lux-accent-fill);
    font: 800 var(--lux-text-xs)/1.5 var(--lux-font-heading);
    text-align: center;
  }
  /* Under ~1280px the screen has no room for both the sentence and the label; the label wins and
     the note keeps speaking through `aria-live` and the button's accessible name. */
  @media (max-width: 1279px) {
    .cb-bar__note { display: none; }
  }
  .cb-spinner {
    flex: none;
    width: 16px; height: 16px;
    border: 2px solid var(--lux-on-accent);
    border-top-color: transparent;
    border-radius: var(--lux-radius-full);
    animation: cb-spin 900ms linear infinite;
  }
  @keyframes cb-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .cb-spinner { animation-duration: 0.01ms; } }
</style>
