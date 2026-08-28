<script lang="ts">
  // ── The lab: four faces, one page, one URL each ────────────────────────────────────────────────
  // Everything about COMPARING designs lives in this file and in VariantPicker next to it — the
  // registry of faces, the `?calcbar=` reading, the switching and the strip you click. CalculateBar
  // itself knows nothing about any of it: without the parameter it draws the default face directly,
  // and this component is never mounted.
  //
  // That split is the whole point. Issue #160 asked for several designs to compare AND for a way to
  // put exactly one of them on a branch that can be merged into main. Keeping the lab in its own
  // file makes the second half a deletion rather than an unpicking: `node tools/calcbar-pick.mjs v2`
  // removes this file, the picker and the faces you did not choose, and what is left is a module
  // that never had a lab in it.
  import type { Component } from 'svelte'
  import VariantPicker from './VariantPicker.svelte'
  import type { CalcBarViewProps } from './types'
  import { DEFAULT_VARIANT, readVariant, writeVariantToUrl } from './variants'
  import CalcBarBar from './CalcBarBar.svelte'     /* calcbar:v1 */
  import CalcBarPill from './CalcBarPill.svelte'   /* calcbar:v2 */
  import CalcBarSplit from './CalcBarSplit.svelte' /* calcbar:v3 */
  import CalcBarQuiet from './CalcBarQuiet.svelte' /* calcbar:v4 */

  let { view }: { view: CalcBarViewProps } = $props()

  /* One line per face, tagged like the registry rows in variants.ts, so tools/calcbar-pick.mjs can
     read the component name off the id you chose. Keep it one variant per line. */
  const VIEWS: Record<string, Component<CalcBarViewProps>> = {
    v1: CalcBarBar,   /* calcbar:v1 */
    v2: CalcBarPill,  /* calcbar:v2 */
    v3: CalcBarSplit, /* calcbar:v3 */
    v4: CalcBarQuiet, /* calcbar:v4 */
  }

  // Read once, at mount: the design under review is a property of the address you opened, and a
  // component that re-read the URL on every change would fight its own `replaceState` below.
  let variant = $state(readVariant().id)
  const View = $derived(VIEWS[variant] ?? VIEWS[DEFAULT_VARIANT])

  function pick(id: string) {
    variant = id
    // Put the choice in the address bar without reloading, so what you are looking at is always a
    // link you can send to someone.
    writeVariantToUrl(id)
  }
</script>

<View {...view} />
<VariantPicker current={variant} onpick={pick} />
