<script lang="ts">
    // LiveClock — the "Speel het jaar" control: play/pause, the playback speed and the time/date read-out,
    // always in the header.
    //
    // Colour never carries meaning here: play/pause reads as the ICON SHAPE (triangle vs. two bars) plus
    // `aria-pressed`, the speed as words ("15 min/s"), never as tint.
    import {
        liveClock,
        togglePlay,
        slower,
        faster,
        canSlower,
        canFaster,
        formatSpeed,
    } from "./liveClock.svelte.js"
    import { formatMoment, momentOf, HOURS_IN_YEAR } from "./simCalendar.js"
    import { t, tf } from "../i18n/labels"

    const read = $derived.by(() => {
        if (liveClock.timeStamp) {
            const zonedDateTime =
                liveClock.timeStamp.toZonedDateTimeISO("Europe/Amsterdam")
            return formatMoment({
                hours: zonedDateTime.hour,
                minutes: zonedDateTime.minute,
                date: zonedDateTime.day,
                month: zonedDateTime.month - 1,
                year: zonedDateTime.year,
            })
        }
        return formatMoment({
            ...momentOf(liveClock.hour),
            year: liveClock.year,
        })
    })
    const step = $derived(Math.round(liveClock.hour / liveClock.stepH))
    const steps = $derived(Math.round(HOURS_IN_YEAR / liveClock.stepH))
    const dayNumber = $derived(
        liveClock.timeStamp
            ? liveClock.timeStamp.toZonedDateTimeISO("Europe/Amsterdam").dayOfYear
            : Math.floor(liveClock.hour / 24) + 1,
    )
    const speedText = $derived(formatSpeed(liveClock.speed))

    const playTitle = $derived(
        liveClock.playing
            ? tf("live.pause", { speed: speedText })
            : tf("live.play", { speed: speedText }),
    )
</script>

<div
    class="liveclk"
    data-testid="live-clock"
    data-playing={liveClock.playing}
>
    <button
        type="button"
        class="liveclk__play"
        onclick={togglePlay}
        aria-pressed={liveClock.playing}
        data-testid="live-clock-play"
        title={playTitle}
        aria-label={t(liveClock.playing ? "live.pauseAria" : "live.playAria")}
    >
        {#if liveClock.playing}
            <!-- two bars = pause; the SHAPE says it, not colour -->
            <svg
                viewBox="0 0 24 24"
                width="14"
                height="14"
                fill="currentColor"
                aria-hidden="true"
            >
                <rect x="6" y="5" width="4" height="14" rx="1" />
                <rect x="14" y="5" width="4" height="14" rx="1" />
            </svg>
        {:else}
            <svg
                viewBox="0 0 24 24"
                width="14"
                height="14"
                fill="currentColor"
                aria-hidden="true"
            >
                <path d="M8 5.5v13l11-6.5z" />
            </svg>
        {/if}
    </button>

    <div
        class="liveclk__read"
        title={tf("live.moment", {
            day: dayNumber,
            step,
            steps,
            minutes: liveClock.stepH * 60,
        })}
    >
        <span class="liveclk__time" data-testid="live-clock-time">
            {read.time}
        </span>
        <span class="liveclk__date">{read.date}</span>
    </div>

    <!-- Slower / the speed in words / faster. The ends of the list disable their own button, so a click
     that would do nothing is never offered. -->
    <div
        class="liveclk__speed"
        role="group"
        aria-label={t("live.speed.title")}
    >
        <button
            type="button"
            class="liveclk__step"
            onclick={slower}
            disabled={!canSlower()}
            data-testid="live-clock-slower"
            title={t("live.slower")}
            aria-label={t("live.slower")}
        >
            <svg
                viewBox="0 0 24 24"
                width="12"
                height="12"
                fill="none"
                stroke="currentColor"
                stroke-width="2.5"
                stroke-linecap="round"
                aria-hidden="true"
            >
                <path d="M6 12h12" />
            </svg>
        </button>
        <span
            class="liveclk__rate"
            data-testid="live-clock-speed"
            title={t("live.speed.title")}
        >
            {speedText}
        </span>
        <button
            type="button"
            class="liveclk__step"
            onclick={faster}
            disabled={!canFaster()}
            data-testid="live-clock-faster"
            title={t("live.faster")}
            aria-label={t("live.faster")}
        >
            <svg
                viewBox="0 0 24 24"
                width="12"
                height="12"
                fill="none"
                stroke="currentColor"
                stroke-width="2.5"
                stroke-linecap="round"
                aria-hidden="true"
            >
                <path d="M6 12h12M12 6v12" />
            </svg>
        </button>
    </div>
</div>

<style>
    /* Sits in the header's flex row, so no position/background/blur of its own — stays compact: one
     button, two lines of text and the speed stepper, the height of a header button. */
    .liveclk {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        padding-left: var(--lux-space-1);
        color: var(--lux-text);
    }

    /* Dark teal circle with a white glyph, matching the filter button and the zoom pill. */
    .liveclk__play {
        flex: none;
        display: grid;
        place-items: center;
        width: 28px;
        height: 28px;
        border: 1px solid var(--lux-brand-teal);
        border-radius: var(--lux-radius-full);
        background: var(--lux-brand-teal);
        color: #ffffff;
        cursor: pointer;
        transition: background var(--lux-transition);
    }
    .liveclk__play:hover {
        background: var(--lux-accent-fill-hover);
    }
    .liveclk__play:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }

    /* Time large, date small beneath it. */
    .liveclk__read {
        display: flex;
        flex-direction: column;
        line-height: 1.15;
    }
    .liveclk__time {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }
    .liveclk__date {
        font-size: var(--lux-text-xs);
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-muted);
        white-space: nowrap;
    }

    .liveclk__speed {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1);
        margin-left: var(--lux-space-1);
    }
    .liveclk__step {
        flex: none;
        display: grid;
        place-items: center;
        width: 20px;
        height: 20px;
        border: 1px solid var(--lux-border-strong);
        border-radius: var(--lux-radius-full);
        background: transparent;
        color: var(--lux-text-muted);
        cursor: pointer;
        transition:
            color var(--lux-transition),
            border-color var(--lux-transition);
    }
    .liveclk__step:hover:not(:disabled) {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    .liveclk__step:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    .liveclk__step:disabled {
        opacity: 0.4;
        cursor: default;
    }
    /* Fixed width, so stepping from "1 dag/s" to "3,75 min/s" never shifts the header around it. */
    .liveclk__rate {
        min-width: 9.5ch;
        text-align: center;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }
</style>
