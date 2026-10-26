// The debug handles this app hangs on `window`, so a console can read state that a screenshot cannot
// (WebGL freezes in a screenshot — see the reasoning in map/sunClock.svelte.ts and map/roofs.ts).
// Typed loosely on purpose: they are debug handles, not API. `__zeroRoofs` carries the shape roofs.ts
// writes so those writes are checked; the MapView handles are only ever assigned.
declare global {
    interface Window {
        __zeroSunClock: any
        __zeroRoofs: {
            dataset?: string
            panden?: number
            estimated?: number
            triangles?: number
            fanFallbacks?: number
            colored?: number
            fallback?: string
        }
        __zeroMap: any
        __zeroOverlay: any
        __zeroSun: any
    }
}

export {}
