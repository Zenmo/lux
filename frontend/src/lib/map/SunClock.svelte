<script lang="ts">
    // SunClock — the "Speel het jaar" control: play/pause, the playback speed and the time/date read-out,
    // always in the header.
    //
    // TWO RENDERINGS, ONE COMPONENT:
    //   · `variant="map"` (default): renders nothing. It only publishes the sun MapView lights the map with
    //     into the shared map-chrome state, so the header can carry its day phase.
    //   · `variant="bar"`: the header element. The moment it shows is the clock's own hour, not the map's
    //     sun, so the read-out is there with or without a map and with the shadows on or off.
    //
    // Colour never carries meaning here: play/pause reads as the ICON SHAPE (triangle vs. two bars) plus
    // `aria-pressed`, the speed as words ("15 min/s"), never as tint.
    import {
        sunClock,
        togglePlay,
        slower,
        faster,
        canSlower,
        canFaster,
        formatSpeed,
        shadowsVisible,
    } from "./sunClock.svelte.js"
    import { publishSun, mapChrome, type SunInfo } from "./mapChrome.svelte.js"
    import { formatMoment, momentOf, HOURS_IN_YEAR } from "./solar.js"
    import { t, tf } from "../i18n/labels"

    // `sun` is sunAtHour()'s result: the moment (hour/step/calendar) plus elevation/azimuth.
    // `phase` is sunLight.js's phase word. Both are only set by the map (variant="map").
    let {
        sun = null,
        phase = "",
        variant = "map",
    }: {
        sun?: SunInfo | null
        phase?: string
        variant?: "map" | "bar"
    } = $props()

    // variant="map": pass-through into the shared state, nothing else.
    $effect(() => {
        if (variant === "map") {
            publishSun(sun, phase)
        }
    })

    const read = $derived.by(() => {
        if (sunClock.timeStamp) {
            const zonedDateTime =
                sunClock.timeStamp.toZonedDateTimeISO("Europe/Amsterdam")
            return formatMoment({
                hours: zonedDateTime.hour,
                minutes: zonedDateTime.minute,
                date: zonedDateTime.day,
                month: zonedDateTime.month - 1,
                year: zonedDateTime.year,
            })
        }
        return formatMoment({
            ...momentOf(sunClock.hour),
            year: sunClock.year,
        })
    })
    const step = $derived(Math.round(sunClock.hour / sunClock.stepH))
    const steps = $derived(Math.round(HOURS_IN_YEAR / sunClock.stepH))
    const dayNumber = $derived(
        sunClock.timeStamp
            ? sunClock.timeStamp.toZonedDateTimeISO("Europe/Amsterdam").dayOfYear
            : Math.floor(sunClock.hour / 24) + 1,
    )
    const speedText = $derived(formatSpeed(sunClock.speed))

    // The instrument notice travels in the tooltip: when a map layer is active, sunLight.js holds the
    // light neutral, and the app must still say so while the shadows are showing.
    const playTitle = $derived(
        (sunClock.playing
            ? tf("sun.pause", { speed: speedText })
            : tf("sun.play", { speed: speedText }))
            + (shadowsVisible() && sunClock.neutral
                ? ` — ${t("sun.neutral")}`
                : ""),
    )
</script>

{#if variant === "bar"}
    <div
        class="sunclk"
        data-testid="sun-clock"
        data-playing={sunClock.playing}
        data-phase={mapChrome.phase}
        data-neutral={shadowsVisible() && sunClock.neutral ? "true" : "false"}
    >
        <button
            type="button"
            class="sunclk__play"
            onclick={togglePlay}
            aria-pressed={sunClock.playing}
            data-testid="sun-clock-play"
            title={playTitle}
            aria-label={t(sunClock.playing ? "sun.pauseAria" : "sun.playAria")}
        >
            {#if sunClock.playing}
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
            class="sunclk__read"
            title={tf("sun.moment", {
                day: dayNumber,
                step,
                steps,
                minutes: sunClock.stepH * 60,
            })}
        >
            <span class="sunclk__time" data-testid="sun-clock-time">
                {read.time}
            </span>
            <span class="sunclk__date">{read.date}</span>
        </div>

        <!-- Slower / the speed in words / faster. The ends of the list disable their own button, so a click
         that would do nothing is never offered. -->
        <div
            class="sunclk__speed"
            role="group"
            aria-label={t("sun.speed.title")}
        >
            <button
                type="button"
                class="sunclk__step"
                onclick={slower}
                disabled={!canSlower()}
                data-testid="sun-clock-slower"
                title={t("sun.slower")}
                aria-label={t("sun.slower")}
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
                class="sunclk__rate"
                data-testid="sun-clock-speed"
                title={t("sun.speed.title")}
            >
                {speedText}
            </span>
            <button
                type="button"
                class="sunclk__step"
                onclick={faster}
                disabled={!canFaster()}
                data-testid="sun-clock-faster"
                title={t("sun.faster")}
                aria-label={t("sun.faster")}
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
{/if}

<style>
    /* Sits in the header's flex row, so no position/background/blur of its own — stays compact: one
     button, two lines of text and the speed stepper, the height of a header button. */
    .sunclk {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        padding-left: var(--lux-space-1);
        color: var(--lux-text);
    }

    /* Dark teal circle with a white glyph, matching the filter button and the zoom pill. */
    .sunclk__play {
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
    .sunclk__play:hover {
        background: var(--lux-accent-fill-hover);
    }
    .sunclk__play:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }

    /* Time large, date small beneath it. */
    .sunclk__read {
        display: flex;
        flex-direction: column;
        line-height: 1.15;
    }
    .sunclk__time {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-xs);
        font-weight: 700;
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }
    .sunclk__date {
        font-size: var(--lux-text-xs);
        font-variant-numeric: tabular-nums;
        color: var(--lux-text-muted);
        white-space: nowrap;
    }

    .sunclk__speed {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1);
        margin-left: var(--lux-space-1);
    }
    .sunclk__step {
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
    .sunclk__step:hover:not(:disabled) {
        color: var(--lux-accent);
        border-color: var(--lux-accent-border);
    }
    .sunclk__step:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: 2px;
    }
    .sunclk__step:disabled {
        opacity: 0.4;
        cursor: default;
    }
    /* Fixed width, so stepping from "1 dag/s" to "3,75 min/s" never shifts the header around it. */
    .sunclk__rate {
        min-width: 9.5ch;
        text-align: center;
        font-size: var(--lux-text-xs);
        font-weight: 600;
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }
</style>
