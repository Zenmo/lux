// simCalendar.js — THE SIMULATED CALENDAR: playback hour to local Dutch clock time.
//
// THE TIME BASE, and why it is local clock time. The engine computes the whole year in one shot and
// returns NO timestamps: its contract is `timeParameters = {timeStep_h: 0.25, runStartTime_h: 0,
// runEndTime_h: 8760, steps: 35040}`. The calendar lives only in the engine's Java — the project
// config fixes the year at 2025 and the run starts on 1 January — so hour 0 = 1 Jan 2025 00:00 and
// hour h = h × 60 min after it. That wall clock is read as LOCAL Dutch time, because the load and
// PV profiles the engine consumes are local-clock series (and because the original app puts
// "08:15 hr / 04 Jan 2025" above its map, which is the same local clock).
//
// Converting a local wall clock to the UTC instant is the ONLY place daylight saving enters. It is
// done with the EU rule — summer time from the last Sunday of March 01:00 UTC to the last Sunday of
// October 01:00 UTC — computed here rather than pulled from a timezone database. Two switch moments a
// year, both derived, no dependency. The one skipped hour in March and the one repeated hour in October
// resolve to a single choice each, and it is written down here rather than hidden.

const MS_PER_HOUR = 3600000

/** The engine's own calendar: year fixed at 2025, run starts 1 January (not a leap year → 8760 h). */
export const SIM_YEAR = 2025
export const HOURS_IN_YEAR = 8760
/** The engine's time step, in hours — `timeParameters.timeStep_h`. */
export const HOUR_STEP = 0.25

/** 01:00 UTC on the last Sunday of `monthIndex` (0-based) — the EU daylight-saving switch moment. */
function lastSundayUtc(year: number, monthIndex: number) {
    // day 0 of the NEXT month = the last day of this one.
    const date = new Date(Date.UTC(year, monthIndex + 1, 0, 1, 0, 0, 0))
    date.setUTCDate(date.getUTCDate() - date.getUTCDay())
    return date.getTime()
}

/**
 * Dutch clock offset from UTC, in whole hours, for a UTC instant: 2 in summer time, otherwise 1.
 * (Verified against the 2025 dates: summer time 30 Mar – 26 Oct 2025.)
 */
export function offsetHoursAt(utcMs: number, year: number = SIM_YEAR) {
    return utcMs >= lastSundayUtc(year, 2) && utcMs < lastSundayUtc(year, 9)
        ? 2
        : 1
}

/**
 * The simulated moment for a playback hour.
 * @param hour 0…8760 (float; the engine's runStartTime_h…runEndTime_h), wrapped
 */
export function momentOf(hour: number) {
    const wrappedHour =
        ((Number(hour) % HOURS_IN_YEAR) + HOURS_IN_YEAR) % HOURS_IN_YEAR
    // localMs carries the LOCAL wall clock in a UTC-shaped number, so its getUTC* readers below give
    // back exactly the digits the read-out must show. It is NOT an instant; utcMs is.
    const localMs =
        Date.UTC(SIM_YEAR, 0, 1, 0, 0, 0, 0) + wrappedHour * MS_PER_HOUR
    // Guess standard time, then re-test with the guess's own instant.
    let utcMs = localMs - MS_PER_HOUR
    if (offsetHoursAt(utcMs) === 2) {
        utcMs = localMs - 2 * MS_PER_HOUR
    }
    const local = new Date(localMs)
    return {
        hour: wrappedHour,
        step: Math.min(35039, Math.floor(wrappedHour / HOUR_STEP)), // the engine's own index, 0…35039
        utcMs,
        offsetHours: (localMs - utcMs) / MS_PER_HOUR,
        month: local.getUTCMonth(),
        date: local.getUTCDate(),
        hours: local.getUTCHours(),
        minutes: local.getUTCMinutes(),
        dayOfYear: Math.floor(wrappedHour / 24) + 1,
    }
}

// ── The read-out, in the ORIGINAL app's own shape ────────────────────────────────────────────────
// The original puts the simulated clock above its map as two lines, "08:15 hr" over "04 Jan 2025"
// (screenshots-anylogic\chrome_qj2sOwbncI.png, top-left of the map). Same two lines here, same
// English three-letter months the original prints, so nothing has to be re-learned by a viewer who
// knows the original.
const MONTHS = [
    "Jan",
    "Feb",
    "Mar",
    "Apr",
    "May",
    "Jun",
    "Jul",
    "Aug",
    "Sep",
    "Oct",
    "Nov",
    "Dec",
]
const pad2 = (value: number) => String(value).padStart(2, "0")

export function formatMoment(moment: {
    hours: number
    minutes: number
    date: number
    month: number
    year?: number
}) {
    return {
        time: `${pad2(moment.hours)}:${pad2(moment.minutes)} hr`,
        date: `${pad2(moment.date)} ${MONTHS[moment.month]} ${moment.year ?? SIM_YEAR}`,
    }
}
