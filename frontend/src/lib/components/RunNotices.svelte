<script lang="ts">
  // ── A-47 — WHAT THE RUN ACTUALLY DID, IN WORDS, BESIDE THE BUTTON THAT STARTED IT ─────────────────────
  // Two things a run can do that the screen used to hide, both of which left it telling the reader something
  // that was not true. They are drawn here, once, so the results banner and the left rail's compact run bar
  // say exactly the same words in exactly the same shape:
  //
  //   1. THE ENGINE TOOK ANOTHER VALUE. A scenario can move a control's own range — measured against the
  //      live engine on 2 Aug, "Buurtbatterij" raises `grid_batteries_mwh` from min 0 to min 10, so a queued
  //      7,7 comes back as 10. The engine clamps and is right to; the screen simply never compared what it
  //      sent with what it read back, so the band cleared and the numbers were declared to match. Nothing
  //      here fights the engine or re-sends anything: it reports the two numbers and stops.
  //   2. THE RUN WENT THROUGH AND THE SCREEN COULD NOT REFRESH ITSELF. Then the settings ARE live and the
  //      controls may not be showing them. The one action that helps is reading the whole screen again.
  //
  // NO `aria-live` AND NO `role="alert"` HERE, on purpose: App.svelte owns the one polite region for this
  // screen and already announces both of these through `runAnnounce`. A second announcement of the same
  // sentence is worse than none.
  import { t, tf } from '../i18n/labels'
  import { fmt1 } from '../format.js'
  import type { Unhonoured } from '../queue'

  let { notHonoured = [], refreshFailed = false, onreload = undefined }:
    { /** controls the engine took a different value for than the one it was sent */
      notHonoured?: readonly Unhonoured[]
      /** the POST succeeded and the catalog re-read did not */
      refreshFailed?: boolean
      onreload?: () => void } = $props()

  /** The reader's own unit belongs against the number — "7,7 MWh", not a bare 7,7 in a sentence about MWh. */
  const withUnit = (v: number, unit: string): string => (unit ? `${fmt1(v)} ${unit}` : fmt1(v))
</script>

{#if notHonoured.length}
  <div class="rn" data-testid="run-not-honoured">
    <p class="rn__title">{t('results.notHonoured.title')}</p>
    <ul class="rn__list">
      {#each notHonoured as u (u.id)}
        <li data-testid="run-not-honoured-row" data-control={u.id}>
          {tf('results.notHonoured.row', { label: u.label, asked: withUnit(u.asked, u.unit), got: withUnit(u.got, u.unit) })}
        </li>
      {/each}
    </ul>
    <p class="rn__body">{t('results.notHonoured.note')}</p>
  </div>
{/if}

{#if refreshFailed}
  <div class="rn" data-testid="run-refresh-failed">
    <p class="rn__title">{t('results.refresh.title')}</p>
    <p class="rn__body">{t('results.refresh.body')}</p>
    {#if onreload}
      <button type="button" class="lux-btn lux-btn--sm lux-btn--primary rn__act"
              data-testid="run-refresh-reload" onclick={() => onreload?.()}>{t('results.refresh.reload')}</button>
    {/if}
  </div>
{/if}

<style>
  /* The same dashed frame the app already uses for "these numbers may not be what you think" (the `verouderd`
     tag, the map's staleness mark), so one shape keeps meaning one thing. */
  .rn {
    margin-top: var(--lux-space-2);
    padding: var(--lux-space-2) var(--lux-space-3);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
  }
  .rn__title {
    margin: 0;
    font-size: var(--lux-text-xs);
    font-weight: 600;
    color: var(--lux-text);
  }
  .rn__list {
    margin: var(--lux-space-1) 0 0;
    padding-left: 1.1em;
    list-style: disc;
  }
  .rn__list li {
    font-size: var(--lux-text-xs);
    line-height: 1.4;
    color: var(--lux-text);
  }
  .rn__body {
    margin: var(--lux-space-1) 0 0;
    font-size: var(--lux-text-xs);
    line-height: 1.4;
    color: var(--lux-text-muted);
  }
  .rn__act { margin-top: var(--lux-space-2); }
</style>
