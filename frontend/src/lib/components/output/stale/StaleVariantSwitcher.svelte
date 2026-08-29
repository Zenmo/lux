<script lang="ts">
  // DE VERGELIJKINGSSCHAKELAAR — het harnas van issue #140, en het enige stuk van deze tak dat NIET bedoeld is
  // om ooit in main te staan. `tools/pick-stale-variant.mjs` gooit hem er samen met zijn twee regels in
  // App.svelte uit zodra er één ontwerp gekozen is; hij houdt zichzelf ook stil als `FORCED_VARIANT` gezet is,
  // zodat een half opgeschoonde tak nooit een keuzelijst toont bij iets wat niet meer te kiezen valt.
  //
  // ELK ONTWERP IS EEN ECHTE `<a href>`. Dat is de vraag uit de issue: één URL per ontwerp, om door te sturen of
  // naast elkaar in twee tabbladen te zetten. De klik zelf wordt afgevangen en wisselt ZONDER herladen, want
  // herladen zou de motorsessie opnieuw opzetten en juist de staat wegdoen die je wilt vergelijken (verzette
  // schuiven, verouderd beeld). Ctrl/Cmd/middenklik laten we met rust — dat is "open in een nieuw tabblad", en
  // dan hoort de browser zijn gewone werk te doen.
  //
  // De teksten hier zijn ontwikkelaarstekst en lopen bewust niet via de string-tabel; zie staleVariants.svelte.ts.
  import { STALE_VARIANTS, staleVariantState, staleVariantUrl, setStaleVariant,
    staleVariantsSelectable } from '../../../staleVariants.svelte'

  let open = $state(true)

  function choose(e: MouseEvent, id: string): void {
    if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return
    e.preventDefault()
    setStaleVariant(id)
  }
</script>

{#if staleVariantsSelectable}
  <aside class="sw" data-testid="stale-variant-switcher" class:sw--closed={!open}>
    <button type="button" class="sw__head" aria-expanded={open} onclick={() => (open = !open)}>
      <span class="sw__dot" aria-hidden="true"></span>
      <span class="sw__title">#140 · verouderd-ontwerp</span>
      <span class="sw__chev" aria-hidden="true">{open ? '▾' : '▴'}</span>
    </button>
    {#if open}
      <ul class="sw__list">
        {#each STALE_VARIANTS as v (v.id)}
          {@const on = v.id === staleVariantState.current}
          <li>
            <a class="sw__item" class:sw__item--on={on} href={staleVariantUrl(v.id)}
               aria-current={on ? 'true' : undefined} title={v.note}
               onclick={(e) => choose(e, v.id)}>
              <span class="sw__name">{v.name}</span>
              <span class="sw__note">{v.note}</span>
            </a>
          </li>
        {/each}
      </ul>
      <p class="sw__foot">Verzet een schuif links om het verschil te zien. De URL in de adresbalk is de link naar dit ontwerp.</p>
    {/if}
  </aside>
{/if}

<style>
  /* Linksonder: rechtsonder zit de resultatenkolom, en dit paneel mag juist het ding niet afdekken waar het
     over gaat. Boven de kaart (z-20) maar onder de modals. */
  .sw {
    position: fixed;
    left: var(--lux-space-3);
    bottom: var(--lux-space-3);
    z-index: 30;
    width: min(300px, calc(100vw - 2 * var(--lux-space-3)));
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-2);
    font-family: var(--lux-font-body);
    color: var(--lux-text);
    overflow: hidden;
  }
  .sw--closed { width: auto; }

  .sw__head {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    width: 100%;
    padding: var(--lux-space-2) var(--lux-space-3);
    border: 0;
    background: var(--lux-surface-2);
    color: var(--lux-text);
    cursor: pointer;
    text-align: left;
  }
  .sw__dot { width: 8px; height: 8px; border-radius: 50%; background: var(--lux-warning-fg); flex: none; }
  .sw__title { flex: 1 1 auto; font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading); letter-spacing: 0.02em; }
  .sw__chev { flex: none; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

  .sw__list { list-style: none; margin: 0; padding: var(--lux-space-1); display: flex; flex-direction: column; gap: 2px; }
  .sw__item {
    display: flex;
    flex-direction: column;
    gap: 1px;
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border-radius: var(--lux-radius-sm);
    color: inherit;
    text-decoration: none;
  }
  .sw__item:hover { background: var(--lux-surface-2); }
  .sw__item:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -2px; }
  /* Gekozen leest als vulling + vet + een streep links; niet als kleur alleen. */
  .sw__item--on { background: var(--lux-accent-subtle); box-shadow: inset 3px 0 0 var(--lux-accent); }
  .sw__name { font: 700 var(--lux-text-xs)/1.3 var(--lux-font-heading); letter-spacing: 0.02em; }
  .sw__item--on .sw__name { font-weight: 800; }
  .sw__note { font-size: 11px; line-height: 1.35; color: var(--lux-text-muted); }

  .sw__foot {
    margin: 0;
    padding: var(--lux-space-1_5) var(--lux-space-3) var(--lux-space-2);
    border-top: 1px solid var(--lux-border);
    font-size: 11px;
    line-height: 1.35;
    color: var(--lux-text-faint);
  }
</style>
