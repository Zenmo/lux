const METRES_PER_DEGREE = 111320

export function ringAreaM2(ring: readonly (readonly number[])[]): number {
    if (ring.length < 3) {
        return 0
    }
    const meanLat = ring.reduce((sum, [, lat]) => sum + lat, 0) / ring.length
    const kx = Math.cos((meanLat * Math.PI) / 180) * METRES_PER_DEGREE
    let twiceArea = 0
    for (let i = 0; i < ring.length; i++) {
        const [lonA, latA] = ring[i]
        const [lonB, latB] = ring[(i + 1) % ring.length]
        twiceArea +=
            lonA * kx * latB * METRES_PER_DEGREE
            - lonB * kx * latA * METRES_PER_DEGREE
    }
    return Math.abs(twiceArea) / 2
}

export function geometryAreaM2(
    geometry: { type: string; coordinates?: any } | null | undefined,
): number {
    if (geometry?.type === "Polygon") {
        return ringAreaM2(geometry.coordinates?.[0] ?? [])
    }
    if (geometry?.type === "MultiPolygon") {
        return (geometry.coordinates ?? []).reduce(
            (sum: number, polygon: number[][][]) =>
                sum + ringAreaM2(polygon[0] ?? []),
            0,
        )
    }
    return 0
}
