<script>
  // Renders legend rows for whichever `groups` MapView hands it — the map's overlay legend and the
  // header's legend button both render this same component, so there's one definition of a legend
  // row rather than two colour tables that could drift apart. This component is DOM-only: it knows
  // nothing about MapLibre. Every colour arrives as `var(--dv-…)` or `var(--lux-…)` from the caller,
  // never as a hex literal here.
  //
  // COLOURBLIND RULE: colour never carries meaning alone. Each row carries three cues: (1) a swatch
  // whose SHAPE mirrors the shape drawn on the map — fill, dot, ring or line, (2) the label in words,
  // and (3) the count in digits where known.
  //
  // A group may carry a `demoId`; if that id is registered (lib/demoData.ts), the group shows the same
  // DEMO DATA badge as the layers panel. DemoBadge itself refuses to draw for an unregistered id, so
  // this can't stay on by accident, and it may never be removed while the id is still registered.
  import DemoBadge from '../components/map/DemoBadge.svelte'
  import { t } from '../i18n/labels'

  let { groups = [] } = $props()

  const shown = $derived((groups ?? []).filter((g) => g && g.rows && g.rows.length))
</script>

{#each shown as g (g.title)}
  <div class="mlg__group">
    <p class="mlg__gtitle">
      {g.title}{#if g.note}<span class="mlg__gnote"> {g.note}</span>{/if}
    </p>
    {#if g.demoId}<p class="mlg__gdemo"><DemoBadge id={g.demoId} compact /></p>{/if}
    {#each g.rows as r (r.label)}
      <span class="mlg__row" data-testid="map-legend-row" data-shape={r.shape || 'square'}>
        <!-- class:-directives instead of a composed class string, so the compiler sees all four
             shape classes and doesn't prune them as "unused CSS". -->
        <span class="mlg__sw"
              class:mlg__sw--square={(r.shape || 'square') === 'square'}
              class:mlg__sw--dot={r.shape === 'dot'}
              class:mlg__sw--ring={r.shape === 'ring'}
              class:mlg__sw--line={r.shape === 'line'}
              class:mlg__sw--dashed={r.dashed}
              style="--sw:{r.color || 'var(--lux-text-muted)'}"></span>
        <span class="mlg__label">{r.label}</span>
        {#if r.count != null}<span class="mlg__n">{r.count}</span>{/if}
      </span>
      {#if r.note}<span class="mlg__rownote">{r.note}</span>{/if}
    {/each}
  </div>
{/each}
{#if !shown.length}
  <p class="mlg__rownote">{t('mapLegend.empty')}</p>
{/if}

<style>
  .mlg__group { display: flex; flex-direction: column; gap: var(--lux-space-1); }
  .mlg__gtitle {
    font-family: var(--lux-font-heading); font-size: var(--lux-text-xs); font-weight: 700;
    letter-spacing: 0.08em; color: var(--lux-text-faint);
  }
  /* block: the note is a sentence about the group, not a continuation of its title. */
  .mlg__gnote { display: block; margin-top: 2px; font-weight: 400; letter-spacing: 0; color: var(--lux-text-faint); }
  .mlg__gdemo { margin-top: 2px; }

  .mlg__row { display: flex; align-items: center; gap: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .mlg__label { min-width: 0; }
  .mlg__n { margin-left: auto; font-variant-numeric: tabular-nums; font-weight: 700; color: var(--lux-text); }
  .mlg__rownote { font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-faint); }

  /* The four swatch shapes mirror what the map draws: a fill (building/area), a dot
     (connection/transformer/charger), a ring (the selection outline — the map draws a thick border,
     not a fill) and a line (the grid). Shape alone already tells rows apart; colour is on top of that. */
  .mlg__sw { display: inline-block; flex: none; background: var(--sw); }
  /* corner-audit: exempt — legend swatch, 13x10px; its shape IS the cue (square vs dot vs ring vs
     line), so it must not take the house corner and drift away from the other three. */
  .mlg__sw--square { width: 13px; height: 10px; border-radius: 2px; }
  .mlg__sw--dot { width: 10px; height: 10px; border-radius: var(--lux-radius-full); }
  .mlg__sw--ring { width: 12px; height: 12px; border-radius: var(--lux-radius-full); background: transparent; border: 2.5px solid var(--sw); }
  /* corner-audit: exempt — legend line swatch, 16x3px; same family as .mlg__sw--square. */
  .mlg__sw--line { width: 16px; height: 3px; border-radius: 1px; }
  .mlg__sw--dashed { background: repeating-linear-gradient(90deg, var(--sw) 0 4px, transparent 4px 7px); }
</style>
