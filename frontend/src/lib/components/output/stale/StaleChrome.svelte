<script lang="ts">
    // THE OUTDATED-RESULTS MODULE (issue #213) — the only place where the results column meets the
    // design that says its charts are out of date.
    //
    // It knows THAT the picture is outdated, and it does not work that out itself: `count` is App's
    // `unrun`, the set of edits the picture on screen has not been through a year run with, emptied
    // only by a COMPLETED run. The Calculate bar under the header reads the same number, which is the
    // point — the two modules say two things about one fact and can never disagree:
    //
    //   the Calculate bar (#160) → about the INPUT:  "there is something to simulate"   (at the button)
    //   this module      (#213)  → about the PICTURE: "what you are reading is older"   (on the charts)
    //
    // The screen-reader message lives here rather than in the face, because the face carries its signal
    // in a pale layer and a border, and that is nothing to a screen reader.
    import type { Snippet } from "svelte"
    import StaleVeilBadge from "./StaleVeilBadge.svelte"
    import { t } from "../../../i18n/labels"

    let {
        count = 0,
        busy = false,
        children,
    }: {
        /** App's `unrun`: edits this picture has not been through a year run with. */ count?: number
        /** The engine is running. Nothing is announced during a run — the picture is being replaced. */ busy?: boolean
        children?: Snippet
    } = $props()

    const stale = $derived(count > 0 && !busy)
</script>

<!-- `data-stale` is the hook the face hangs its rules on, and it says in a screenshot or a DOM dump
     whether the design is speaking. -->
<div class="stale-host" data-stale={stale ? "yes" : "no"}>
    {#if stale}
        <p class="sr-only" role="status" aria-live="polite">
            {t("rc.stale.status")}
        </p>
        <StaleVeilBadge {count} />
    {/if}
    {@render children?.()}
</div>

<style>
    /* The wrapper may not move the column: `.rc` is a flex column and `.rc-result` was its child. Same
     direction, no space of its own, but `position: relative` — the overlays hang off that. */
    .stale-host {
        position: relative;
        display: flex;
        flex-direction: column;
        min-width: 0;
    }
</style>
