<script lang="ts">
  // ── A-47 defect 4 — THE RUN AFFORDANCE, WHEREVER THE READER IS ─────────────────────────────────────────
  // Auke's rule is that a recompute is only ever started by an explicit click. That only holds if the click
  // is REACHABLE. The banner that carries it lives in the results panel, and a map click replaces that panel
  // outright with a detail screen — so a reader who queued three settings and then clicked a building was
  // left with three `gewijzigd` marks in the left rail, no run button and no way back but undoing by hand.
  //
  // This is that button, compact, in the left rail, and ONLY when the results panel is off screen: there is
  // never a second run button competing with the banner. Same words, same two actions, same failure line.
  import { t, tf } from '../i18n/labels'
  import RunNotices from './RunNotices.svelte'
  import type { Unhonoured } from '../queue'

  let { stale = false, pendingCount = 0, busy = false, error = null, firstRun = false,
        notHonoured = [], refreshFailed = false,
        onrun = undefined, ondiscard = undefined, ondismisserror = undefined, onreload = undefined }:
    { /** something is queued and has not been computed yet */
      stale?: boolean
      /** A-47: controls the last run's engine took a different value for than the one it was sent */
      notHonoured?: readonly Unhonoured[]
      /** A-47: the last run went through but the catalog re-read after it did not */
      refreshFailed?: boolean
      onreload?: () => void
      /** no full year has been computed yet — the banner's other reason to stand up */
      firstRun?: boolean
      /** how many settings are waiting */
      pendingCount?: number
      /** a run of ours is in flight */
      busy?: boolean
      /** the engine's own sentence after a failed run; the queue is still standing */
      error?: string | null
      onrun?: () => void
      ondiscard?: () => void
      ondismisserror?: () => void } = $props()

  // FOCUS IS NOT DROPPED (defect 9), but this component does not own that. A successful run empties the
  // queue, and an empty queue takes this whole bar off the screen — so the element that would receive the
  // focus is gone with it. App keeps the flag and puts the focus back, on this button when it survives (a
  // failed run) and on the right-hand rail when it does not. One owner, one focus call.
</script>

<div class="rqb" data-testid="rail-run-bar">
  {#if busy}
    <p class="rqb__busy">
      <span class="rqb__spinner" aria-hidden="true"></span>
      {t('results.stale.announceRunning')}
    </p>
  {:else}
    <!-- Same two readings as the banner: a queue says how many settings are waiting, a screen with no year
         computed yet says what the button is for. -->
    <p class="rqb__note">{#if stale}{tf('results.stale.body', { n: pendingCount })}{:else}{t('results.banner.clickToRunNote')}{/if}</p>
    <div class="rqb__row">
      <button type="button" class="lux-btn lux-btn--sm lux-btn--primary" data-testid="rail-run"
              title={stale ? t('results.stale.runTitle') : t('results.stale.runFirstTitle')}
              disabled={!onrun}
              onclick={() => onrun?.()}>{t('results.stale.run')}</button>
      {#if stale && ondiscard}
        <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="rail-discard"
                onclick={() => ondiscard?.()}>{t('results.stale.discard')}</button>
      {/if}
    </div>
  {/if}
  {#if error}
    <!-- A FAILED RUN NEVER REPLACES THE APP (defect 3). It prints the engine's own sentence right here and
         leaves the queue, the run button and the undo button exactly where they were. -->
    <div class="rqb__err" role="alert" data-testid="rail-run-error">
      <p>{t('results.stale.runFailed')} — {error}</p>
      {#if ondismisserror}
        <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="rail-run-error-ok"
                onclick={() => ondismisserror?.()}>{t('results.stale.dismissError')}</button>
      {/if}
    </div>
  {/if}
  <!-- A-47 defects 1 and 2: what the run DID, when that is not what was asked for. Same component as the
       results banner uses, so the two run affordances never word this differently. -->
  <RunNotices {notHonoured} {refreshFailed} {onreload} />
</div>

<style>
  .rqb {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
    margin-bottom: var(--lux-space-3);
    padding: var(--lux-space-3);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-1);
  }
  .rqb__note, .rqb__busy {
    margin: 0;
    font-size: var(--lux-text-xs);
    line-height: 1.35;
    color: var(--lux-text-muted);
  }
  .rqb__busy { display: flex; align-items: center; gap: var(--lux-space-2); }
  .rqb__row { display: flex; flex-wrap: wrap; gap: var(--lux-space-2); }
  .rqb__err {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: var(--lux-space-2);
    padding-top: var(--lux-space-1);
    border-top: 1px solid var(--lux-border);
  }
  .rqb__err p { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-danger-fg); }

  /* Same spinner as the results banner; reduced-motion drops the spin and keeps the ring. */
  .rqb__spinner {
    flex: none;
    width: 14px;
    height: 14px;
    border: 2px solid var(--lux-border-strong);
    border-top-color: var(--lux-accent);
    border-radius: var(--lux-radius-full);
    animation: rqb-spin 0.9s linear infinite;
  }
  @keyframes rqb-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .rqb__spinner { animation: none; } }
</style>
