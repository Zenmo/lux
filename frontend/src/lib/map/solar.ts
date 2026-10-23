// solar.js — WHERE THE SUN ACTUALLY STANDS. One formula, no library added.
//
// WHY THIS FILE EXISTS. Until this unit the 3D+ view's sun was nailed to one direction
// (roofs.js: `zon.position.set(-0.55, 0.67, 0.5)`), which converts — the model's axes being
// east/north/up — to elevation 30°, azimuth 320.6°: a sun standing high in the NORTH-WEST. At
// 52.5° N the sun is never there. In high summer it only reaches azimuth ~310° at the instant it
// sets, at elevation 0. So the old light was a styling choice wearing a sun's clothes. This file
// replaces it with the real position for a date, an hour and a place.
//
// THE ARITHMETIC is NOAA's "General Solar Position Calculations" (the same equations suncalc
// implements), inlined because no sun library is installed in this repo and position-only is ~60
// lines. Stated honestly:
//   · good to well under a tenth of a degree for this century — far below what a screen shows;
//   · atmospheric REFRACTION is not modelled. Refraction lifts the sun ~0.57° near the horizon, so
//     `elevation === 0` here means the geometric centre of the sun on the horizon, not the visual
//     sunrise, which happens a few minutes earlier. Everything that switches on "the sun is up"
//     therefore uses HORIZON_DEG = -0.833°, the standard visual-sunrise altitude, instead of 0.
//   · no observer height, no parallax, no terrain: this is a light direction, not an almanac.
//
// THE TIME BASE, and why it is local clock time. The engine computes the whole year in one shot and
// returns NO timestamps: its contract is `timeParameters = {timeStep_h: 0.25, runStartTime_h: 0,
// runEndTime_h: 8760, steps: 35040}`. The calendar lives only in the engine's Java — the project
// config fixes the year at 2025 and the run starts on 1 January — so hour 0 = 1 Jan 2025 00:00 and
// hour h = h × 60 min after it. That wall clock is read as LOCAL Dutch time, because the load and
// PV profiles the engine consumes are local-clock series (and because the original app puts
// "08:15 hr / 04 Jan 2025" above its map, which is the same local clock).
//
// Converting a local wall clock to the UTC instant the astronomy needs is the ONLY place daylight
// saving enters. It is done with the EU rule — summer time from the last Sunday of March 01:00 UTC
// to the last Sunday of October 01:00 UTC — computed here rather than pulled from a timezone
// database. Two switch moments a year, both derived, no dependency. The one skipped hour in March
// and the one repeated hour in October resolve to a single choice each; at the scale of a sun
// direction that is invisible, and it is written down here rather than hidden.

const D2R = Math.PI / 180
const R2D = 180 / Math.PI
const MS_PER_HOUR = 3600000

/** The engine's own calendar: year fixed at 2025, run starts 1 January (not a leap year → 8760 h). */
export const SIM_YEAR = 2025
export const HOURS_IN_YEAR = 8760
/** The engine's time step, in hours — `timeParameters.timeStep_h`. */
export const HOUR_STEP = 0.25
/** Visual sunrise/sunset altitude: the sun's centre 0.833° below the geometric horizon. */
export const HORIZON_DEG = -0.833

const clamp = (value: number, min: number, max: number) =>
    value < min ? min : value > max ? max : value
const mod360 = (value: number) => ((value % 360) + 360) % 360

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

/**
 * Solar position for a UTC instant and a place. Azimuth is measured FROM NORTH, CLOCKWISE — the
 * same convention MapLibre's `setLight` uses with `anchor: "map"`, and the same one the roof model's
 * east/north/up axes need, so no mirroring happens on the way out. Returns degrees (and minutes).
 */
export function sunPosition(utcMs: number, lat: number, lon: number) {
    const jd = utcMs / 86400000 + 2440587.5 // Unix ms → Julian day
    const T = (jd - 2451545) / 36525 // Julian centuries since J2000.0
    const L0 = mod360(280.46646 + T * (36000.76983 + T * 0.0003032)) // geometric mean longitude
    const M = 357.52911 + T * (35999.05029 - 0.0001537 * T) // geometric mean anomaly
    const e = 0.016708634 - T * (0.000042037 + 0.0000001267 * T) // orbit eccentricity
    const C =
        Math.sin(M * D2R) * (1.914602 - T * (0.004817 + 0.000014 * T)) // equation of the centre
        + Math.sin(2 * M * D2R) * (0.019993 - 0.000101 * T)
        + Math.sin(3 * M * D2R) * 0.000289
    const omega = 125.04 - 1934.136 * T // lunar nutation term
    const lambda = L0 + C - 0.00569 - 0.00478 * Math.sin(omega * D2R) // apparent longitude
    const eps0 =
        23
        + (26 + (21.448 - T * (46.815 + T * (0.00059 - T * 0.001813))) / 60)
            / 60
    const eps = eps0 + 0.00256 * Math.cos(omega * D2R) // obliquity, corrected
    const declination =
        Math.asin(Math.sin(eps * D2R) * Math.sin(lambda * D2R)) * R2D
    const y = Math.tan((eps / 2) * D2R) ** 2
    // Equation of time, in minutes: the difference between clock noon and the sun's own noon.
    const eqTimeMin =
        4
        * R2D
        * (y * Math.sin(2 * L0 * D2R)
            - 2 * e * Math.sin(M * D2R)
            + 4 * e * y * Math.sin(M * D2R) * Math.cos(2 * L0 * D2R)
            - 0.5 * y * y * Math.sin(4 * L0 * D2R)
            - 1.25 * e * e * Math.sin(2 * M * D2R))
    // True solar time at this longitude, in minutes; the timezone term is zero because we feed UTC.
    const minutesUtc = (utcMs / 60000) % 1440
    const tst = minutesUtc + eqTimeMin + 4 * lon
    let ha = tst / 4 - 180 // hour angle: 0° at the sun's own noon
    ha = mod360(ha + 180) - 180 // → [-180, 180)
    const latR = lat * D2R,
        decR = declination * D2R,
        haR = ha * D2R
    const cosZ =
        Math.sin(latR) * Math.sin(decR)
        + Math.cos(latR) * Math.cos(decR) * Math.cos(haR)
    const elevation = 90 - Math.acos(clamp(cosZ, -1, 1)) * R2D
    const azimuth = mod360(
        Math.atan2(
            Math.sin(haR),
            Math.cos(haR) * Math.sin(latR) - Math.tan(decR) * Math.cos(latR),
        )
            * R2D
            + 180,
    )
    return { elevation, azimuth, declination, eqTimeMin }
}

/** Everything the map needs for one playback hour: the calendar fields plus the sun's direction. */
export function sunAtHour(hour: number, lat: number, lon: number) {
    const moment = momentOf(hour)
    return { ...moment, ...sunPosition(moment.utcMs, lat, lon) }
}

/** True when the sun's centre is above the visual horizon. */
export const isDaylight = (elevation: number) => elevation > HORIZON_DEG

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

// Eight compass points in words. This is the colour-free carrier for the sun's direction: the map
// shows where the light comes from, this says it, and the degrees below say it exactly.
const COMPASS = [
    "noord",
    "noordoost",
    "oost",
    "zuidoost",
    "zuid",
    "zuidwest",
    "west",
    "noordwest",
]
export const compassOf = (azimuth: number) =>
    COMPASS[Math.round(mod360(azimuth) / 45) % 8]
