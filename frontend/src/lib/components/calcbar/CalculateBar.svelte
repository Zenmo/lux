<script lang="ts">
  // ============================================================================================
  // THE CALCULATE-YEAR MODULE (issue #160)
  //
  // The one control that runs the engine, as a module of its own. It used to be the first row of
  // the results column — `.rc-calc` in ResultsPanel.svelte, welded into that panel's slab. It is
  // the same control with the same behaviour; only its owner and its place changed:
  //
  //   BEHAVIOUR, UNCHANGED. Four states (rest / stale / busy / flash), the same `rc.calc.*` words
  //   for each, the same 1.6 s "done" flash after a run ends, the same `disabled` while busy, the
  //   same `data-testid="rc-calc"` on the button. The flash bookkeeping below is the block that
  //   stood in ResultsPanel, moved across unedited.
  //
  //   PLACE, NEW. Top centre of the screen, directly under the header. It is not a statement about
  //   the results column, it is what produces the whole screen, so it no longer lives inside one
  //   panel. Which screens it appears on did NOT change with the move — App.svelte still decides
  //   that, and `showCalcBar` there spells out the same set the button always had.
  //
  // This file owns the brain and the dock, and nothing else. The FACE it draws is a separate
  // component with a single job: turn the six props below into pixels. There are several to choose
  // from while the design is being settled — see README.md in this folder for the comparison URLs
  // and for the one command that keeps one face and deletes the rest.
  // ============================================================================================
  import { t, tf } from '../../i18n/labels'
  import type { CalcState, CalcBarViewProps } from './types'
  import CalcBarBar from './CalcBarBar.svelte' /* calcbar:default */
  import CalcBarLab from './CalcBarLab.svelte' /* calcbar:lab */
  import { readVariant } from './variants'     /* calcbar:lab */

  let { busy = false, staged = 0, onrun }:
    { /** The engine is running. */ busy?: boolean
      /** Edits made in the left rail that no run has picked up yet. */ staged?: number
      /** Run the engine with the staged inputs. */ onrun: () => void } = $props()

  // Someone typed `?calcbar=` — draw the comparison lab instead of the default face. Read once,   /* calcbar:lab */
  // at mount: the design under review is a property of the address you opened.                    /* calcbar:lab */
  const lab = readVariant().explicit                                                               /* calcbar:lab */

  // ---- the four states, moved verbatim out of ResultsPanel ---------------------------------------
  // A run that has just finished says so for 1.6 s and then falls back to rest; without that the
  // only difference between "the run just finished" and "nothing is staged" would be a count
  // quietly vanishing, which is not a change anyone watching the map would notice.
  let calcFlash = $state(false)
  let wasBusy = false
  let flashTimer = 0
  $effect(() => {
    const b = busy
    if (wasBusy && !b) {
      calcFlash = true
      clearTimeout(flashTimer)
      flashTimer = window.setTimeout(() => (calcFlash = false), 1600)
    }
    wasBusy = b
    return () => clearTimeout(flashTimer)
  })
  const calcState = $derived<CalcState>(busy ? 'busy' : staged > 0 ? 'stale' : calcFlash ? 'flash' : 'rest')
  // The note is the honesty of this module: three of its four states say the picture on screen is
  // NOT the current inputs, so a stale result can never look fresh.
  const note = $derived(
    calcState === 'busy' ? t('rc.calc.busy')
      : calcState === 'stale' ? tf('rc.calc.stale', { n: staged })
        : calcState === 'flash' ? t('rc.calc.done')
          : t('rc.calc.rest'))

  /* The whole contract with a face, in one object: every one of them gets exactly this and nothing
     else, which is what makes them swappable and what keeps the words identical across all of them. */
  const view = $derived<CalcBarViewProps>({
    state: calcState, note, staged, busy,
    label: t('rc.calc.run'),
    ariaLabel: t('rc.calc.aria'),
    onrun: () => onrun(),
  })
</script>

<!-- Four lines where one would do, and the odd indent on the third, are both deliberate: the tagged
     lines are what tools/calcbar-pick.mjs deletes and repoints, and the survivor has to land already
     correct. Delete the three tagged lines by hand and what is left is a single component call at the
     right indent - which is exactly what the script leaves behind. README.md has the rules. -->
<div class="calcbar" data-testid="calcbar">
  {#if lab}<CalcBarLab {view} />{/if} <!-- calcbar:lab -->
  {#if !lab} <!-- calcbar:lab -->
  <CalcBarBar {...view} /> <!-- calcbar:default -->
  {/if} <!-- calcbar:lab -->
</div>

<style>
  /* ---- where the module sits ---------------------------------------------------------------------
     Below lg the header is `sticky` and everything on the page is in normal flow, so the module is
     simply the first block under it — which is already "top centre, under the menu bar".
     From lg up the header is `fixed` and <main> clears it with padding-top: --lux-header-gap, so the
     module has to be fixed too, at exactly that gap: the top of the working canvas, centred on the
     screen, floating over the map between the two rails.

     WIDTH. The two rails start at the same y as this module, so a fixed 440 px block centred on a
     1280 px screen would sit on top of the right one. Centred on the screen, the binding constraint
     is the WIDER clearance of the two: the module may grow to 100vw - 2 x --lux-dock-right-clear
     (464 px = gap + the 440 px rail + gap) before its right edge reaches that rail. That is the full
     440 px from 1368 px up, and a narrower module below it, down to a 260 px floor.
     Two things the arithmetic does not cover, both deliberate. Below ~1190 px the floor wins and the
     module does overlap the rails' top edge — the air between them is only ~160 px there, so nothing
     both centred and legible fits; it floats over them with an opaque ground and a shadow, the way
     the app's other centred cards already do. And from 1700 px up the right rail widens to 600 px,
     which the 440 px cap clears on its own (at 1700 px the module ends at 1070, the rail starts at
     1088), so the token stays the right one to read. The faces are built for the narrow end too:
     v1 drops its note under 1280 px, and the others shrink their sentence before their label. */
  .calcbar {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--lux-space-2);
    width: min(440px, 92vw);
    margin: var(--lux-space-3) auto;
  }
  @media (min-width: 1024px) {
    .calcbar {
      position: fixed;
      top: var(--lux-header-gap);
      left: 50%;
      transform: translateX(-50%);
      /* Above the map and the two rails, below the header (z-30) and the floating alerts (z-40),
         which have to be able to cover it. */
      z-index: 25;
      width: clamp(260px, calc(100vw - 2 * var(--lux-dock-right-clear)), 440px);
      margin: 0;
    }
  }
  /* A face that sizes itself (the pill, the quiet chip) must not be stretched to the dock's full
     width; one that fills a row (the slab, the split pair) already asks for 100 %. */
  .calcbar :global(> *) { max-width: 100%; }
</style>
