const S =
    'fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"'

const PATHS: Readonly<Record<string, string>> = {
    bolt: '<path fill="currentColor" stroke="none" d="M13.6 2 5 13.6h5.2L9.4 22l8.9-11.7h-5.4L13.6 2Z"/>',
    euro: '<circle cx="12" cy="12" r="8.8"/><path d="M16.2 8.2a4.9 4.9 0 1 0 0 7.6"/><path d="M6.6 11h6.6M6.6 13.4h6.6"/>',
    leaf: '<path d="M20.6 3.4C11.8 3.4 6 8.8 6 17.2c8.8 0 14.4-5.4 14.6-13.8Z"/><path d="M5.2 20.8c.8-4.8 3.4-8.2 7.4-10.6"/>',

    profiles:
        '<path fill="currentColor" stroke="none" fill-opacity="0.35" d="M2.8 19.2c3.2 0 4-8.4 9.2-8.4s6 8.4 9.2 8.4v1.4H2.8Z"/><path d="M2.8 13.4q2.3-5 4.6 0t4.6 0 4.6-3.2 4.6 2"/>',
    totals: '<path d="M3 20.6h18"/><rect x="4.6" y="11" width="3.8" height="7.8" rx="0.8" fill="currentColor" stroke="none"/><rect x="10.1" y="5.4" width="3.8" height="13.4" rx="0.8" fill="currentColor" stroke="none"/><rect x="15.6" y="14.2" width="3.8" height="4.6" rx="0.8" fill="currentColor" stroke="none"/>',
    grid: '<path d="M6.4 21 10.4 4.6M17.6 21 13.6 4.6M10.4 4.6h3.2"/><path d="M5 9h14M4 14h16"/><path d="m8.6 14 6.8 7M15.4 14l-6.8 7"/>',
    flows: '<rect x="2.6" y="5" width="2.6" height="14" rx="0.9" fill="currentColor" stroke="none"/><path d="M5.8 8.4c5.6 0 6.2-3 11.4-3M5.8 15.6c5.6 0 6.2 3 11.4 3"/><path d="m15.2 3.4 2.6 2-2.6 2M15.2 14.6l2.6 2-2.6 2"/><rect x="19.4" y="3.6" width="2.2" height="4.4" rx="0.8" fill="currentColor" stroke="none"/><rect x="19.4" y="14.8" width="2.2" height="4.4" rx="0.8" fill="currentColor" stroke="none"/>',
    storage:
        '<rect x="2.6" y="6.8" width="16.4" height="10.4" rx="2.2"/><rect x="19.9" y="10" width="1.9" height="4" rx="0.8" fill="currentColor" stroke="none"/><rect x="5" y="9.2" width="3" height="5.6" rx="0.7" fill="currentColor" stroke="none"/><rect x="9.4" y="9.2" width="3" height="5.6" rx="0.7" fill="currentColor" stroke="none"/>',
    balance:
        '<path d="M12 4.4v14.2M8.4 20h7.2M4.6 8.2h14.8"/><path d="M2.4 9.6q2.4 4 4.8 0M16.8 9.6q2.4 4 4.8 0"/><path d="M4.8 8.2v1.4M19.2 8.2v1.4"/>',
    devices:
        '<rect x="4" y="2.8" width="16" height="18.4" rx="2.4"/><path d="M4 8.2h16"/><circle cx="7.6" cy="5.5" r="0.95" fill="currentColor" stroke="none"/><circle cx="10.8" cy="5.5" r="0.95" fill="currentColor" stroke="none"/><circle cx="12" cy="14.8" r="4"/>',
    simultaneity:
        '<circle cx="8.8" cy="12" r="6"/><circle cx="15.2" cy="12" r="6"/><path fill="currentColor" fill-opacity="0.34" stroke="none" d="M12 6.9a6 6 0 0 0 0 10.2 6 6 0 0 0 0-10.2Z"/>',
    gta: '<path d="M3.2 4.8h17.6"/><path d="M7 4.8v4M12 4.8v4M17 4.8v4"/><circle cx="7" cy="12.4" r="2.4"/><circle cx="12" cy="12.4" r="2.4"/><circle cx="17" cy="12.4" r="2.4"/><path d="M7 14.8v4.4M12 14.8v4.4M17 14.8v4.4"/>',
    capex: '<path d="M2.8 9.4 12 4.2l9.2 5.2"/><path d="M5.8 11.4v6.4M10 11.4v6.4M14 11.4v6.4M18.2 11.4v6.4"/><path d="M3.4 20.2h17.2"/>',
    connection:
        '<path d="M9 2.8v5.2M15 2.8v5.2"/><path d="M5.8 8h12.4v2.6a6.2 6.2 0 0 1-12.4 0V8Z"/><path d="M12 16.8v4.4"/>',
    energycost:
        '<path d="M11.6 2.8H3.2v8.4l9.6 9.6 8.4-8.4-9.6-9.6Z"/><circle cx="6.9" cy="6.9" r="1.35" fill="currentColor" stroke="none"/>',
    totalcost:
        '<ellipse cx="12" cy="6.2" rx="7.6" ry="2.8"/><path d="M4.4 6.2v5.4c0 1.55 3.4 2.8 7.6 2.8s7.6-1.25 7.6-2.8V6.2"/><path d="M4.4 11.6v5.4c0 1.55 3.4 2.8 7.6 2.8s7.6-1.25 7.6-2.8v-5.4"/>',
    co2: '<circle cx="12" cy="12" r="3.8"/><circle cx="4.2" cy="12" r="2.3"/><circle cx="19.8" cy="12" r="2.3"/><path d="M6.5 12h1.7M15.8 12h1.7"/>',

    play: '<circle cx="12" cy="12" r="8.8"/><path fill="currentColor" stroke="none" d="m10 7.9 6 4.1-6 4.1V7.9Z"/>',
    // A framed panel with a tab strip and a profile line — the only glyph here for a container view rather than a quantity.
    fullsim:
        '<rect x="2.8" y="3.8" width="18.4" height="16.4" rx="2"/><path d="M2.8 9.2h18.4"/><rect x="5.2" y="5.6" width="5" height="2" rx="0.8" fill="currentColor" stroke="none"/><path d="M5.6 16.8q2.4-4.6 4.8 0t4.8-3.4"/>',
    imexp: '<path d="M3.4 8.4h14.2"/><path d="m13.8 4.6 3.8 3.8-3.8 3.8"/><path d="M20.6 15.6H6.4"/><path d="m10.2 11.8-3.8 3.8 3.8 3.8"/>',
    consprod:
        '<path d="M7.6 20.4V4.6"/><path d="m3.8 8.4 3.8-3.8 3.8 3.8"/><path d="M16.4 3.6v15.8"/><path d="m12.6 15.6 3.8 3.8 3.8-3.8"/>',
    selfcons:
        '<path d="M20 12a8 8 0 1 1-3.2-6.4"/><path d="M20.4 4.4v5h-5"/><circle cx="12" cy="12" r="2.4" fill="currentColor" stroke="none"/>',
    duration:
        '<path d="M3.6 3.4v17h17"/><path d="M4.4 5.2c5 .8 5.6 11.4 15.8 13"/>',
    heatmap:
        '<rect x="3.4" y="3.4" width="7.2" height="7.2" rx="1.6"/><rect x="13.4" y="3.4" width="7.2" height="7.2" rx="1.6"/><rect x="3.4" y="13.4" width="7.2" height="7.2" rx="1.6"/><rect x="13.4" y="13.4" width="7.2" height="7.2" rx="1.6"/>',
    "cal-month":
        '<rect x="3.4" y="4.6" width="17.2" height="16" rx="2"/><path d="M3.4 9.2h17.2M8 2.6v4M16 2.6v4"/><rect x="6" y="12" width="12" height="4.6" rx="1" fill="currentColor" stroke="none"/>',
    pie: '<circle cx="12" cy="12" r="8.6"/><path d="M12 12V3.4"/><path d="m12 12 6.4 5.8"/>',

    "bolt-circle":
        '<circle cx="12" cy="12" r="8.8"/><path fill="currentColor" stroke="none" d="M13 6 8.8 12.9h2.9l-.6 5.1 4.3-6.6h-3L13 6Z"/>',
    flame: '<path d="M12 2.4c2.4 3.2.8 5.2 2.8 7.4 1.4 1.6 2.6 3.2 2.6 5.4a5.4 5.4 0 0 1-10.8 0c0-2.6 1.6-4.4 2.6-6.2C10.4 6.9 10.8 4.8 12 2.4Z"/><path d="M12 20.6a2.9 2.9 0 0 0 2.9-2.9c0-1.8-1.6-2.6-2.5-4.4-.9 1.6-3.3 2.4-3.3 4.4a2.9 2.9 0 0 0 2.9 2.9Z"/>',
    merge: '<path d="M2.8 5.4c5.8 0 5.8 6.6 11 6.6M2.8 12h11M2.8 18.6c5.8 0 5.8-6.6 11-6.6"/><path d="M13.8 12h7.4"/><path d="m18.4 9.4 2.8 2.6-2.8 2.6"/>',
    radiator:
        '<rect x="3.2" y="6.4" width="17.6" height="11.2" rx="2"/><path d="M7 6.4v11.2M11 6.4v11.2M15 6.4v11.2"/><path d="M3.2 20.4v-2.8M20.8 20.4v-2.8"/>',
    fuel: '<rect x="4" y="4.4" width="10" height="16" rx="1.8"/><path d="M6.6 7.4h4.8v4H6.6z"/><path d="M14 9h2.6a2 2 0 0 1 2 2v5.2a1.5 1.5 0 0 0 3 0V8.4L18.4 5.2"/>',
    hydrogen:
        '<circle cx="12" cy="12" r="8.8"/><path d="M8.6 8v8M15.4 8v8M8.6 12h6.8"/>',
    iron: '<circle cx="8" cy="6" r="1.3" fill="currentColor" stroke="none"/><circle cx="14.5" cy="8" r="1.3" fill="currentColor" stroke="none"/><circle cx="10.5" cy="11.5" r="1.3" fill="currentColor" stroke="none"/><path d="M4 20.4c2.6-2.8 13.4-2.8 16 0"/><path d="M6.4 17.8c2-1.6 9.2-1.6 11.2 0"/>',

    "cal-year":
        '<rect x="3.4" y="4.6" width="17.2" height="16" rx="2"/><path d="M3.4 9.2h17.2M8 2.6v4M16 2.6v4"/><g fill="currentColor" stroke="none"><circle cx="7.6" cy="12.6" r="1"/><circle cx="12" cy="12.6" r="1"/><circle cx="16.4" cy="12.6" r="1"/><circle cx="7.6" cy="16.4" r="1"/><circle cx="12" cy="16.4" r="1"/><circle cx="16.4" cy="16.4" r="1"/></g>',
    "cal-week":
        '<rect x="3.4" y="5.4" width="17.2" height="15.2" rx="2"/><path d="M3.4 10.2h17.2M8 3.2v4M16 3.2v4"/>'
        + '<rect x="6" y="12.2" width="3.4" height="3" rx="0.7"/><rect x="10.3" y="12.2" width="3.4" height="3" rx="0.7"/><rect x="14.6" y="12.2" width="3.4" height="3" rx="0.7"/>'
        + '<rect x="6" y="16.4" width="3.4" height="3" rx="0.7"/><rect x="10.3" y="16.4" width="3.4" height="3" rx="0.7"/>',
    "cal-day":
        '<rect x="3.4" y="5.4" width="17.2" height="15.2" rx="2"/><path d="M3.4 10.2h17.2M8 3.2v4M16 3.2v4"/>'
        + '<rect x="7.8" y="12.6" width="8.4" height="5.4" rx="1.1" fill="currentColor" stroke="none"/>',
    sun: '<circle cx="12" cy="12" r="4.2"/><path d="M12 2.4v2.2M12 19.4v2.2M2.4 12h2.2M19.4 12h2.2M5.2 5.2l1.6 1.6M17.2 17.2l1.6 1.6M18.8 5.2l-1.6 1.6M6.8 17.2l-1.6 1.6"/>',
    snow: '<g fill="currentColor" stroke="none"><circle cx="8.9" cy="11.1" r="3.4"/><circle cx="12.5" cy="8.7" r="4.3"/><circle cx="16.2" cy="11.4" r="3.1"/><rect x="8.9" y="11.1" width="7.3" height="3.4"/></g><path d="M8.2 17.2 L7 20.4M12.4 17.2 L11.2 20.4M16.6 17.2 L15.4 20.4"/>',
    "sun-arc":
        '<path d="M2.4 19.6h19.2"/><path d="M5.6 19.6a6.4 6.4 0 0 1 12.8 0"/><circle cx="12" cy="13.2" r="2.7" fill="currentColor" stroke="none"/>',
    moon: '<path d="M20.2 14.8A8.6 8.6 0 0 1 9.2 3.8a8.6 8.6 0 1 0 11 11Z"/>',
    weekend:
        '<rect x="3.4" y="5.4" width="17.2" height="15.2" rx="2"/><path d="M3.4 10.2h17.2"/><path d="M8 3.4v4"/><path d="M16 3.4v4"/><path d="M13.6 13.2h4.6v4.6h-4.6z"/>',
    weekdays:
        '<rect x="3.4" y="5.4" width="17.2" height="15.2" rx="2"/><path d="M3.4 10.2h17.2"/><path d="M8 3.4v4"/><path d="M16 3.4v4"/><path d="M5.8 13.2h9.4v4.6H5.8z" fill="currentColor" stroke="none"/>',
    "peak-week-high":
        '<path d="M3.4 20.6h17.2"/><g fill="currentColor" stroke="none"><rect x="4" y="15" width="1.9" height="4.2"/><rect x="7" y="13" width="1.9" height="6.2"/><rect x="10" y="9.6" width="1.9" height="9.6"/><rect x="13" y="12.4" width="1.9" height="6.8"/><rect x="16" y="14.4" width="1.9" height="4.8"/></g><path d="m8.4 6.4 2.6-2.8 2.6 2.8"/>',
    "peak-week-low":
        '<path d="M3.4 20.6h17.2"/><g fill="currentColor" stroke="none"><rect x="4" y="11.6" width="1.9" height="7.6"/><rect x="7" y="13.4" width="1.9" height="5.8"/><rect x="10" y="16.6" width="1.9" height="2.6"/><rect x="13" y="13" width="1.9" height="6.2"/><rect x="16" y="11" width="1.9" height="8.2"/></g><path d="m8.4 6.2 2.6 2.8 2.6-2.8"/>',
    "peak-day-high":
        '<path d="M3.4 20.6h17.2"/><rect x="10.4" y="9.6" width="3.2" height="9.6" fill="currentColor" stroke="none"/>'
        + '<path d="m9.4 6.4 2.6-2.8 2.6 2.8"/>',
    "peak-day-low":
        '<path d="M3.4 20.6h17.2"/><rect x="10.4" y="13.6" width="3.2" height="5.6" fill="currentColor" stroke="none"/>'
        + '<path d="m9.4 3.8 2.6 2.8 2.6-2.8"/>',
    daynight:
        '<path d="M2.6 19.6h18.8"/><path d="M5 19.6a5.4 5.4 0 0 1 10.8 0"/><path d="M20.6 13.4a4.4 4.4 0 0 1-5.6-5.6 4.4 4.4 0 1 0 5.6 5.6Z"/>',

    read: '<path d="M6.4 3.4v13.2l3.2-3.1 2.1 4.9 2.6-1.1-2-4.7h4.4Z"/><path d="M20.2 3.6v16.8"/>',
    zoom: '<circle cx="10.6" cy="10.6" r="6.4"/><path d="m15.4 15.4 5.4 5.4"/><path d="M7.6 10.6h6"/><path d="M10.6 7.6v6"/>',
    pan: '<path d="M3.4 12h17.2"/><path d="m7.2 8.2-3.8 3.8 3.8 3.8"/><path d="m16.8 8.2 3.8 3.8-3.8 3.8"/>',
    // Shared y-axis: two mismatched bars between one floor and one ceiling — the ceiling is the point.
    ylock: '<path d="M3.4 5.2h17.2M3.4 20.6h17.2"/><rect x="6.2" y="10.4" width="4.8" height="10.2" rx="0.8" fill="currentColor" stroke="none"/><rect x="13" y="14.8" width="4.8" height="5.8" rx="0.8" fill="currentColor" stroke="none"/>',
    // Quarter-hour values: a clock at a quarter past.
    clock: '<circle cx="12" cy="12" r="8.8"/><path d="M12 6.6V12h4.6"/>',
    search: '<circle cx="10.6" cy="10.6" r="6.4"/><path d="m15.4 15.4 5.4 5.4"/>',
    chevron: '<path d="m6.4 9.4 5.6 5.6 5.6-5.6"/>',
    check: '<path d="m4.6 12.4 5 5.2 9.8-11"/>',
    close: '<path d="m6.2 6.2 11.6 11.6M17.8 6.2 6.2 17.8"/>',

    // ---- the chart board (issue #197) -------------------------------------------------------------------------
    // A card's own five verbs. Every one is an icon-only button, so every one also carries a word in its
    // `aria-label` and its tooltip — these glyphs are the shorthand, never the whole message.
    plus: '<path d="M12 5v14M5 12h14"/>',
    // Move: a chevron against a wall, so it reads as "to the left end of this row" and not as "back".
    "move-left": '<path d="m13.5 6.5-5 5.5 5 5.5"/><path d="M18.5 4.4v15.2"/>',
    "move-right": '<path d="m10.5 6.5 5 5.5-5 5.5"/><path d="M5.5 4.4v15.2"/>',
    // Width: one frame full, or two frames side by side — the picture of what the button does to the card.
    wide: '<rect x="3.2" y="6" width="17.6" height="12" rx="1.8"/><path d="M8.6 12h6.8"/><path d="m11 9.6-2.4 2.4 2.4 2.4M13 9.6l2.4 2.4-2.4 2.4"/>',
    narrow: '<rect x="3.2" y="6" width="7.8" height="12" rx="1.8"/><rect x="13" y="6" width="7.8" height="12" rx="1.8"/>',
    // Six dots: the one glyph everything draggable in every toolkit wears.
    grip: '<g fill="currentColor" stroke="none"><circle cx="9" cy="6" r="1.5"/><circle cx="15" cy="6" r="1.5"/><circle cx="9" cy="12" r="1.5"/><circle cx="15" cy="12" r="1.5"/><circle cx="9" cy="18" r="1.5"/><circle cx="15" cy="18" r="1.5"/></g>',
    export: '<path d="M12 3.4v11.2"/><path d="m7.8 7.6 4.2-4.2 4.2 4.2"/><path d="M4.6 14.2v4.2a2 2 0 0 0 2 2h10.8a2 2 0 0 0 2-2v-4.2"/>',
    // A grid of cells with an arrow leaving it — told apart from the plain `export` arrow by shape.
    sheet: '<rect x="3.2" y="4" width="12.8" height="16" rx="1.8"/><path d="M3.2 9.2h12.8M3.2 14.4h12.8M9.6 4v16"/><path d="M18 11.2v8.6"/><path d="m15.2 17 2.8 2.8 2.8-2.8"/>',
}

export function icon(name: string, size = 20): string {
    const inner = PATHS[name]
    if (!inner) {
        return `<svg viewBox="0 0 24 24" width="${size}" height="${size}" aria-hidden="true" focusable="false"><rect x="3" y="3" width="18" height="18" rx="3" fill="none" stroke="currentColor" stroke-width="1.6"/><path d="M8 8l8 8M16 8l-8 8" stroke="currentColor" stroke-width="1.6"/></svg>`
    }
    return `<svg class="rc-ic" viewBox="0 0 24 24" width="${size}" height="${size}" ${S} aria-hidden="true" focusable="false">${inner}</svg>`
}
