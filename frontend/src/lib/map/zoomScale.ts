import type { ExpressionSpecification } from "maplibre-gl"

// How line widths and symbol sizes grow with zoom: [zoom, factor]. Shared by the cables and the grid nodes,
// so they keep the same proportion.
const ZOOM_SCALE: [number, number][] = [
    [10, 0.5],
    [14, 0.9],
    [17, 1.5],
]

/** Interpolate linearly between rows and stay flat outside them, as MapLibre does. */
export function zoomScaleAt(zoom: number) {
    if (zoom <= ZOOM_SCALE[0][0]) {
        return ZOOM_SCALE[0][1]
    }
    for (let i = 1; i < ZOOM_SCALE.length; i++) {
        const [zoomBelow, factorBelow] = ZOOM_SCALE[i - 1]
        const [zoomAbove, factorAbove] = ZOOM_SCALE[i]
        if (zoom <= zoomAbove) {
            const share = (zoom - zoomBelow) / (zoomAbove - zoomBelow)
            return factorBelow + share * (factorAbove - factorBelow)
        }
    }
    return ZOOM_SCALE[ZOOM_SCALE.length - 1][1]
}

/** The same curve as a MapLibre expression, times [value]. */
export function zoomScaled(value: unknown) {
    const expression: any[] = ["interpolate", ["linear"], ["zoom"]]
    for (const [zoom, factor] of ZOOM_SCALE) {
        expression.push(zoom, ["*", factor, value])
    }
    return expression as unknown as ExpressionSpecification
}
