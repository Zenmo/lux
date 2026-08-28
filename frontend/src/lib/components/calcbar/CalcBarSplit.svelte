<script lang="ts">
  // ── v3 "Split" — the state is a peer of the action, not its caption ────────────────────────────
  // The argument: in the slab the note is small print at the far end of the button, and small print
  // is what people stop reading. Here the module is TWO welded cells: the accent one you press, and
  // a plain one that does nothing but say what the picture on screen currently is. Equal height,
  // equal weight of frame, one shadow around both — so the sentence is read as a fact about the
  // screen rather than as a hint about the button.
  //
  // A second consequence, and the reason this is not just the slab with bigger text: the status
  // cell is NOT part of the button. It cannot be pressed, it takes no focus, and a pointer over it
  // shows no click affordance — which is exactly right for a thing that is a read-out.
  import { icon } from '../../resultsIcons'
  import type { CalcBarViewProps } from './types'

  let { state, label, note, staged, busy, ariaLabel, onrun }: CalcBarViewProps = $props()
</script>

<div class="cb-split" data-state={state}>
  <button
    type="button"
    class="cb-split__go"
    data-testid="rc-calc"
    disabled={busy}
    aria-label={ariaLabel}
    onclick={onrun}>
    <span class="cb-split__ic" aria-hidden="true">
      {#if busy}<span class="cb-spinner"></span>{:else}{@html icon('play', 18)}{/if}
    </span>
    <span class="cb-split__label">{label}</span>
  </button>
  <p class="cb-split__state" aria-live="polite">
    {#if state === 'stale'}<span class="cb-split__count" aria-hidden="true">{staged}</span>{/if}
    <span class="cb-split__note">{note}</span>
  </p>
</div>

<style>
  .cb-split {
    display: flex;
    align-items: stretch;
    width: 100%;
    min-height: 40px;
    border-radius: var(--lux-radius-md);
    box-shadow: var(--lux-shadow-2);
    overflow: hidden;
  }
  .cb-split__go {
    display: flex;
    flex: none;
    align-items: center;
    gap: var(--lux-space-2);
    padding: 6px 14px;
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    border: 0;
    cursor: pointer;
  }
  .cb-split__go:hover:not(:disabled) { background: var(--lux-accent-fill-hover); }
  .cb-split__go:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }
  .cb-split__go:disabled { cursor: progress; }
  .cb-split__ic { display: inline-flex; flex: none; }
  .cb-split__label {
    font: 800 var(--lux-text-sm)/1.2 var(--lux-font-heading);
    letter-spacing: 0.02em;
    white-space: nowrap;
  }
  /* The read-out half. Its own surface, the app's ordinary ink: it belongs to the screen, not to
     the button, and nothing about it should invite a click. */
  .cb-split__state {
    display: flex;
    flex: 1 1 auto;
    align-items: center;
    gap: var(--lux-space-2);
    min-width: 0;
    margin: 0;
    padding: 6px 12px;
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-left: 0;
    color: var(--lux-text-muted);
    font-size: var(--lux-text-xs);
    line-height: 1.3;
  }
  .cb-split__note { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .cb-split__count {
    flex: none;
    min-width: 20px;
    padding: 1px 6px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    font: 800 var(--lux-text-xs)/1.5 var(--lux-font-heading);
    text-align: center;
  }
  /* Unrun edits are the one state that has to reach across the seam: the read-out takes the app's
     full-strength ink and a bottom rule, so the pair reads as one raised alarm and not as a button
     next to a grey label. */
  .cb-split[data-state='stale'] .cb-split__state {
    background: var(--lux-surface-2);
    border-color: var(--lux-accent-fill);
    box-shadow: inset 0 -3px 0 var(--lux-accent-fill);
    color: var(--lux-text);
    font-weight: 700;
  }
  .cb-split[data-state='stale'] .cb-split__go { background: var(--lux-accent-fill-hover); }
  .cb-split[data-state='flash'] .cb-split__state { color: var(--lux-accent); font-weight: 700; }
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
