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
    //   panel. Which SCREENS it can appear on did not change with the move — App.svelte still decides
    //   that, and `showCalcBar` there spells out the same set the button always had.
    //
    //   WHEN, NEW TOO. At rest the module draws nothing at all. It is offered when there is something
    //   to run — an edit the picture on screen has not been simulated with — and it stays through the
    //   run and the 1.6 s that confirm it, then takes itself off the screen. That last part is why the
    //   rule lives HERE and not in `showCalcBar`: "Doorgerekend ✓" outlives the edit that caused it,
    //   so a gate in App would unmount the module before it could say so. Floating over the map, a
    //   button that is only there when it has work is worth more than a button that is always there;
    //   the cost is that a bare re-run with nothing changed is no longer reachable from the screen.
    //
    // This file owns the brain and the dock, and nothing else. The FACE it draws is a separate
    // component with a single job: turn the six props below into pixels — CalcBarPill.svelte, whose
    // own header carries the design argument for the shape that was chosen (PR #164 offered four to
    // compare; the Pill is the one asked for). The split is worth keeping now that the choice is
    // made: it is what makes the words and the four states impossible to fork, because a face is
    // handed CalcBarViewProps and decides nothing.
    // ============================================================================================
    import { uiRoot, watchUiWindowSize } from "../../uiRoot"
    import { client } from "../../client"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import type { CalcState, CalcBarViewProps } from "./types"
    import CalcBarPill from "./CalcBarPill.svelte"

    let {
        dataset,
        busy = false,
        busyNote = undefined,
        saved = false,
        staged = 0,
        inline = false,
        blocked = false,
        onrun,
    }: {
        dataset: string
        /** The engine is running. */ busy?: boolean
        /** What the busy state says, when the engine is busy with something other than a run. */ busyNote?: string
        /** The last scenario save went through. */ saved?: boolean
        /** Edits the picture on screen has not been through a year run with. Zero means nothing to do,
         *  and the module draws nothing at all — see `hasSomethingToSay` below. */ staged?: number
        /**
         * DRAW WITHOUT THE DOCK. The dock below is written for the main screen: fixed under the header,
         * centred on the window, sized to clear the two rails. The Bedrijfsportaal is a screen of its
         * own whose top bar already HAS a centre, so there the module is placed by that bar and this
         * turns the fixed positioning off. The brain, the four states and the face are the same.
         */ inline?: boolean
        blocked?: boolean
        /** Run the engine with the staged inputs. */ onrun: () => void
    } = $props()

    // ---- the four states, moved verbatim out of ResultsPanel ---------------------------------------
    // A run that has just finished says so for 1.6 s and then falls back to rest; without that the
    // only difference between "the run just finished" and "nothing is staged" would be a count
    // quietly vanishing, which is not a change anyone watching the map would notice.
    let calcFlash = $state<LabelKey | null>(null)
    let wasBusy = false
    let wasRun = false
    let flashTimer = 0
    $effect(() => {
        const b = busy
        if (b) {
            wasRun = !busyNote
        } else if (wasBusy) {
            calcFlash = wasRun
                ? "rc.calc.done"
                : saved
                  ? "rc.calc.saved"
                  : "rc.calc.notSaved"
            clearTimeout(flashTimer)
            flashTimer = window.setTimeout(() => (calcFlash = null), 1600)
        }
        wasBusy = b
        return () => clearTimeout(flashTimer)
    })
    const calcState = $derived<CalcState>(
        busy ? "busy" : staged > 0 ? "stale" : calcFlash ? "flash" : "rest",
    )
    let progress = $state<number | null>(null)
    $effect(() => {
        if (!busy || busyNote) {
            return
        }
        const timer = setInterval(async () => {
            progress = (await client.fetchRapidRunProgress(dataset)) ?? progress
        }, 200)
        return () => {
            clearInterval(timer)
            progress = null
        }
    })
    // The note is the honesty of this module: three of its four states say the picture on screen is
    // NOT the current inputs, so a stale result can never look fresh.
    const note = $derived(
        calcState === "busy"
            ? (busyNote ?? t("rc.calc.busy"))
            : calcState === "stale"
              ? tf("rc.calc.stale", { n: staged })
              : calcFlash
                ? t(calcFlash)
                : t("rc.calc.rest"),
    )

    /* The whole contract with a face, in one object: every one of them gets exactly this and nothing
     else, which is what makes them swappable and what keeps the words identical across all of them. */
    const view = $derived<CalcBarViewProps>({
        state: calcState,
        note,
        staged,
        busy,
        progress,
        blocked,
        label: t("rc.calc.run"),
        ariaLabel: t("rc.calc.aria"),
        onrun: () => {
            progress = 0
            onrun()
        },
    })

    /**
     * NOTHING TO RUN, NOTHING ON SCREEN.
     *
     * `rest` is the state whose whole content is "the picture is the last calculated result" — true,
     * and not worth a control floating over the map. The other three all have something to offer or
     * to report, so the module is drawn for exactly those: it arrives when an edit needs simulating,
     * survives the run, confirms it, and goes.
     *
     * Written against `calcState` rather than `staged` on purpose: the flash has already outlived the
     * edit count by the time it is drawn, and busy outlives it too when a run is started from
     * somewhere else (a scenario pick runs the year itself).
     */
    const hasSomethingToSay = $derived(calcState !== "rest")

    /**
     * THE SPACE THIS MODULE TAKES, PUBLISHED. The floating windows over the map start where the rails start
     * (--lux-header-offset), which is exactly where this dock sits — so while it is on screen they have to
     * start below it instead. Its height (plus one gutter) goes onto the app root as --lux-calcbar-clear for as
     * long as the dock is drawn AND docked; the token file adds it to the offset, and taking it away puts
     * every window back level with the rails. Inline (the portal's top bar) and below lg (normal flow, no
     * fixed dock) it takes nothing from the band, so it publishes nothing.
     */
    let dockEl = $state<HTMLDivElement | undefined>(undefined)
    $effect(() => {
        const el = dockEl
        if (!el || inline) {
            return
        }
        const root = uiRoot()
        const publish = (): void => {
            const height =
                getComputedStyle(el).position === "fixed" ? el.offsetHeight : 0
            if (height > 0) {
                root.style.setProperty(
                    "--lux-calcbar-clear",
                    `calc(${height}px + var(--lux-zone-gap))`,
                )
            } else {
                root.style.removeProperty("--lux-calcbar-clear")
            }
        }
        publish()
        const observer = new ResizeObserver(publish)
        observer.observe(el)
        // The dock turns fixed when the model's window crosses lg, which the dock's own size doesn't report.
        const stopWatchingWindow = watchUiWindowSize(publish)
        return () => {
            observer.disconnect()
            stopWatchingWindow()
            root.style.removeProperty("--lux-calcbar-clear")
        }
    })
</script>

<!-- The dock, and the one face it draws. -->
{#if hasSomethingToSay}
    <div
        class="calcbar"
        class:calcbar--inline={inline}
        data-testid="calcbar"
        bind:this={dockEl}
    >
        <CalcBarPill {...view} />
    </div>
{/if}

<style>
    /* ---- where the module sits ---------------------------------------------------------------------
     Below lg the header is `sticky` and everything on the page is in normal flow, so the module is
     simply the first block under it — which is already "top centre, under the menu bar".
     From lg up the header is `fixed` and <main> clears it with padding-top: --lux-header-gap, so the
     module has to be fixed too, at exactly that gap: the top of the working canvas, centred on the
     screen, floating over the map between the two rails.

     WIDTH. The two rails start at the same y as this module, so a fixed 440 px block centred on a
     1280 px screen would sit on top of the right one. Centred on the screen, the binding constraint
     is the WIDER clearance of the two: the module may grow to --lux-window-w - 2 x --lux-dock-right-clear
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
        width: min(440px, calc(0.92 * var(--lux-window-w)));
        margin: var(--lux-space-3) auto;
    }
    @container lux-window (min-width: 1024px) {
        .calcbar {
            position: fixed;
            top: var(--lux-header-gap);
            left: 50%;
            transform: translateX(-50%);
            /* Above the map and the two rails, below the header (z-30) and the floating alerts (z-40),
         which have to be able to cover it. */
            z-index: 25;
            width: clamp(
                260px,
                calc(var(--lux-window-w) - 2 * var(--lux-dock-right-clear)),
                440px
            );
            margin: 0;
        }
    }
    /* A face that sizes itself (the pill, the quiet chip) must not be stretched to the dock's full
     width; one that fills a row (the slab, the split pair) already asks for 100 %. */
    .calcbar :global(> *) {
        max-width: 100%;
    }

    /* INLINE — no dock at all: the module is placed by whatever drew it (the portal's top bar), and
     takes only the width its face asks for. Repeated inside the media query because that is where
     the dock's `position: fixed` lives. */
    .calcbar--inline {
        width: auto;
        margin: 0;
    }
    @container lux-window (min-width: 1024px) {
        .calcbar--inline {
            position: static;
            transform: none;
            width: auto;
            margin: 0;
        }
    }
</style>
