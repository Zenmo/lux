<script lang="ts">
  // DE VERGELIJKINGS-SCHAKELAAR van issue #150. Zweeft over de kaart (tussen de twee rails, want die zijn
  // allebei bezet) en wisselt het kengetallen-blok zonder herladen: dezelfde grafiek, dezelfde getallen,
  // alleen een andere vorm of een andere plek. Dat is wat "easily compare" hier moet betekenen — twee
  // tabbladen naast elkaar vergelijken twee verschillende simulatie-momenten, deze knoppen vergelijken twee
  // ontwerpen op hetzelfde moment.
  //
  // TWEE RIJEN, NIET ACHT KNOPPEN. Vorm en plek zijn losse keuzes (zie kfVariant.svelte.ts), en dat hoort de
  // schakelaar te laten zien: één rij ontwerpen, één rij plekken. Als kruisproduct in één lijst zouden het
  // acht chips zijn waarin je zelf moet uitrekenen welke twee alleen in hun plek verschillen — precies de
  // vergelijking die deze knop makkelijk hoort te maken.
  //
  // Elke wissel schrijft `?kf=<ontwerp>-<plek>` in de adresbalk, dus het adres in de balk is altijd de
  // deelbare link naar wat er op dat moment staat.
  //
  // TIJDELIJK. `tools/kf-promote.sh` haalt deze component en zijn aanroep in App.svelte weg zodra er een
  // combinatie gekozen is; er blijft dan niets van de schakelaar in de branch achter die naar main gaat.
  import {
    KF_DESIGN_REGISTRY, KF_PLACES, KF_PLACE_NAME, KF_PLACE_NOTE,
    kfDesignDef, kfVariantState, setKfDesign, setKfPlace, currentVariantId,
    type KfDesign, type KfPlace,
  } from '../../kfVariant.svelte'

  let open = $state(true)
  let copied = $state(false)

  const activeDesign = $derived(kfDesignDef(kfVariantState.design))
  const variant = $derived(currentVariantId())

  function pickDesign(id: KfDesign): void { setKfDesign(id); copied = false }
  function pickPlace(p: KfPlace): void { setKfPlace(p); copied = false }

  // De link naar de huidige stand. `navigator.clipboard` is niet overal beschikbaar (http op een LAN-adres
  // bijvoorbeeld), dus bij een weigering blijft de knop gewoon staan en verschijnt er geen bevestiging.
  async function copyLink(): Promise<void> {
    try {
      await navigator.clipboard.writeText(window.location.href)
      copied = true
      setTimeout(() => (copied = false), 1600)
    } catch { /* geen klembord beschikbaar — het adres staat in de balk */ }
  }
</script>

<aside class="kfs" class:kfs--closed={!open} aria-label="Kengetallen-ontwerp (issue #150)">
  <div class="kfs__bar">
    <span class="kfs__title">Kengetallen&nbsp;<span class="kfs__issue">#150</span></span>
    <button type="button" class="kfs__fold" aria-expanded={open} onclick={() => (open = !open)}
            title={open ? 'Inklappen' : 'Uitklappen'} aria-label={open ? 'Schakelaar inklappen' : 'Schakelaar uitklappen'}>
      {open ? '–' : '+'}
    </button>
  </div>

  {#if open}
    <div class="kfs__row">
      <span class="kfs__legend" id="kfs-design-label">Vorm</span>
      <div class="kfs__opts" role="radiogroup" aria-labelledby="kfs-design-label">
        {#each KF_DESIGN_REGISTRY as d (d.id)}
          {@const on = d.id === kfVariantState.design}
          <!-- De stand leest als vulling ÉN als vinkje: kleur is nooit de enige drager (staande regel — Auke
               is kleurenblind), dezelfde redenering als bij CustomButton en KpiCard. -->
          <button type="button" class="kfs__opt" role="radio" aria-checked={on}
                  onclick={() => pickDesign(d.id)} title={d.note}>
            <span class="kfs__check" aria-hidden="true">{on ? '✓' : ''}</span>{d.name}
          </button>
        {/each}
      </div>
    </div>

    <div class="kfs__row">
      <span class="kfs__legend" id="kfs-place-label">Plek</span>
      <div class="kfs__opts" role="radiogroup" aria-labelledby="kfs-place-label">
        {#each KF_PLACES as p (p)}
          {@const on = p === kfVariantState.place}
          <button type="button" class="kfs__opt" role="radio" aria-checked={on}
                  onclick={() => pickPlace(p)} title={KF_PLACE_NOTE[p]}>
            <span class="kfs__check" aria-hidden="true">{on ? '✓' : ''}</span>{KF_PLACE_NAME[p]}
            <span class="kfs__arrow" aria-hidden="true">{p === 'above' ? '↑' : '↓'}</span>
          </button>
        {/each}
      </div>
    </div>

    <p class="kfs__note">{activeDesign.note}</p>
    <div class="kfs__foot">
      <code class="kfs__url">?kf={variant}</code>
      <button type="button" class="kfs__copy" onclick={copyLink}>{copied ? 'Gekopieerd' : 'Kopieer link'}</button>
    </div>
  {/if}
</aside>

<style>
  .kfs {
    position: fixed;
    left: var(--lux-dock-left-clear);   /* klaar van de linkerrail; de rechterrail is 440px breed */
    bottom: var(--lux-space-3);
    z-index: var(--lux-z-popover);
    width: 292px;
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
    background: var(--lux-surface);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    box-shadow: var(--lux-shadow-2);
    padding: var(--lux-space-2) var(--lux-space-3) var(--lux-space-3);
    font-family: var(--lux-font-body);
    color: var(--lux-text);
  }
  .kfs--closed { width: auto; padding-bottom: var(--lux-space-2); }

  .kfs__bar { display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-3); }
  .kfs__title { font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body); letter-spacing: 0.08em; text-transform: uppercase; }
  .kfs__issue { font-weight: 400; letter-spacing: 0; color: var(--lux-text-faint); }
  .kfs__fold {
    width: 22px; height: 22px;
    display: grid; place-items: center;
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    color: var(--lux-text-muted);
    font: 600 var(--lux-text-sm)/1 var(--lux-font-body);
  }
  .kfs__fold:hover { border-color: var(--lux-accent-border); color: var(--lux-text); }

  /* Vaste labelkolom, zodat de twee knoppenrijen links uitlijnen en als één tabel lezen. */
  .kfs__row { display: grid; grid-template-columns: 34px 1fr; align-items: start; gap: var(--lux-space-2); }
  .kfs__legend {
    padding-top: 4px;
    font: 700 var(--lux-text-xs)/1.4 var(--lux-font-body);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }

  .kfs__opts { display: flex; flex-wrap: wrap; gap: var(--lux-space-1); }
  .kfs__opt {
    display: inline-flex;
    align-items: center;
    gap: 2px;
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    padding: 3px var(--lux-space-2);
    color: var(--lux-text-muted);
    font: 600 var(--lux-text-xs)/1.4 var(--lux-font-body);
  }
  .kfs__opt:hover { border-color: var(--lux-accent-border); color: var(--lux-text); }
  .kfs__opt[aria-checked='true'] {
    background: var(--lux-accent-subtle);
    border-color: var(--lux-accent-border);
    color: var(--lux-text);
  }
  /* Vaste breedte, ook leeg: de knoppen mogen niet verspringen als de keuze verschuift. */
  .kfs__check { display: inline-block; width: 10px; text-align: center; color: var(--lux-accent); }
  /* De pijl is een TWEEDE drager naast het woord, niet de enige: "Boven ↑" leest ook zonder de pijl. */
  .kfs__arrow { margin-left: 1px; color: var(--lux-text-faint); }

  .kfs__note { margin: 0; font: 400 var(--lux-text-xs)/1.4 var(--lux-font-body); color: var(--lux-text-muted); }

  .kfs__foot { display: flex; align-items: center; justify-content: space-between; gap: var(--lux-space-2); }
  .kfs__url { font: 400 var(--lux-text-xs)/1.3 var(--lux-font-mono); color: var(--lux-text-faint); }
  .kfs__copy {
    background: transparent;
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    padding: 2px var(--lux-space-2);
    color: var(--lux-accent);
    font: 600 var(--lux-text-xs)/1.4 var(--lux-font-body);
  }
  .kfs__copy:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
</style>
