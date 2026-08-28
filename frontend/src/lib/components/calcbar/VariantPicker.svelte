<script lang="ts">
  // ── The lab picker ─────────────────────────────────────────────────────────────────────────────
  // Exists ONLY when the address bar carries `?calcbar=` (see CalculateBar). It is the comparison
  // tool for issue #160: four designs are hard to judge from four page loads, and trivial to judge
  // by flipping between them with the same data, the same scenario and the same staged edits under
  // your hands. Every flip rewrites the URL, so whatever you are looking at is always a link you
  // can send to someone.
  //
  // WHY THERE ARE NO TRANSLATED STRINGS IN HERE. `frontend/src/lib/i18n/labels.ts` is a frozen
  // Dutch column with a CI guard (tools/i18n/freeze-nl.mjs) and a key-parity check; adding rows for
  // a tool that ships to nobody would move the freeze digest and cost a re-freeze that needs sign-
  // off. So the picker speaks only in variant IDs and names — lab identifiers, exactly like the
  // `?v=v22` of new_ui_design. It disappears entirely at merge time (tools/calcbar-pick.mjs).
  import { VARIANTS } from './variants'

  let { current, onpick }: { current: string; onpick: (id: string) => void } = $props()

  const gist = $derived(VARIANTS.find((v) => v.id === current)?.gist ?? '')
</script>

<div class="cb-lab" data-testid="calcbar-picker">
  <span class="cb-lab__tag">calcbar</span>
  <span class="cb-lab__row">
    {#each VARIANTS as v (v.id)}
      <button type="button" class="cb-lab__opt" aria-pressed={v.id === current}
              title="?{'calcbar'}={v.id} — {v.gist}" onclick={() => onpick(v.id)}>
        <span class="cb-lab__id">{v.id}</span>{v.name}
      </button>
    {/each}
  </span>
  <span class="cb-lab__gist">{gist}</span>
</div>

<style>
  /* Dashed, mono, muted: it must never be mistaken for part of the app being reviewed. */
  .cb-lab {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    max-width: 100%;
    padding: 3px 8px;
    background: var(--lux-surface);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-full);
    box-shadow: var(--lux-shadow-1);
    font-size: var(--lux-text-xs);
    line-height: 1.4;
    color: var(--lux-text-muted);
  }
  .cb-lab__tag { flex: none; font-weight: 700; letter-spacing: 0.06em; text-transform: uppercase; color: var(--lux-text-faint); }
  .cb-lab__row { display: flex; flex: none; gap: 2px; }
  .cb-lab__opt {
    display: inline-flex;
    align-items: baseline;
    gap: 4px;
    padding: 1px 8px;
    background: none;
    border: 1px solid transparent;
    border-radius: var(--lux-radius-full);
    color: var(--lux-text-muted);
    font: inherit;
    cursor: pointer;
  }
  .cb-lab__opt:hover { color: var(--lux-accent); border-color: var(--lux-border); }
  .cb-lab__opt:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }
  /* The chosen one is stated three ways — `aria-pressed`, the fill and the weight — because this is
     a strip of near-identical words and colour alone would not separate them. */
  .cb-lab__opt[aria-pressed='true'] {
    background: var(--lux-accent-subtle);
    border-color: var(--lux-accent);
    color: var(--lux-accent);
    font-weight: 700;
  }
  .cb-lab__id { font-weight: 700; opacity: 0.7; }
  .cb-lab__gist {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    color: var(--lux-text-faint);
  }
  /* The one-liner is the first thing to go when the strip runs out of room; the names never do. */
  @media (max-width: 1439px) { .cb-lab__gist { display: none; } }
</style>
