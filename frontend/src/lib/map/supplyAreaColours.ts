const COLOUR_SLOTS = 8
const METRES_PER_DEGREE = 111320
const OUTLINE_STEP_M = 25
const OUTLINE_REACH_M = 50
const MEMBER_REACH_M = 100

export interface RankedPoint {
    readonly rank: number
    readonly lat: number
    readonly lon: number
}

export interface RankedRing {
    readonly rank: number
    readonly ring: readonly (readonly number[])[]
}

interface PlanePoint {
    readonly rank: number
    readonly x: number
    readonly y: number
}

export function supplyAreaColourSlots(
    ranks: readonly number[],
    rings: readonly RankedRing[],
    members: readonly RankedPoint[],
): Record<number, number> {
    const neighbours = new Map<number, Set<number>>(
        ranks.map((rank) => [rank, new Set<number>()]),
    )
    const lats = [
        ...rings.flatMap((ranked) => ranked.ring.map(([lat]) => lat)),
        ...members.map((member) => member.lat),
    ]
    if (lats.length > 0) {
        const meanLat = lats.reduce((sum, lat) => sum + lat, 0) / lats.length
        const kx = Math.cos((meanLat * Math.PI) / 180) * METRES_PER_DEGREE
        const project = (
            rank: number,
            lat: number,
            lon: number,
        ): PlanePoint => ({
            rank,
            x: lon * kx,
            y: lat * METRES_PER_DEGREE,
        })
        const outlinePoints = rings.flatMap((ranked) =>
            densify(
                ranked.ring.map(([lat, lon]) => project(ranked.rank, lat, lon)),
            ),
        )
        linkNear(outlinePoints, OUTLINE_REACH_M, neighbours)
        linkNear(
            members.map((member) =>
                project(member.rank, member.lat, member.lon),
            ),
            MEMBER_REACH_M,
            neighbours,
        )
        linkContained(rings, neighbours)
    }
    return greedySlots(ranks, neighbours)
}

interface Bounds {
    readonly minLat: number
    readonly maxLat: number
    readonly minLon: number
    readonly maxLon: number
}

function boundsOf(ring: readonly (readonly number[])[]): Bounds {
    const lats = ring.map(([lat]) => lat)
    const lons = ring.map(([, lon]) => lon)
    return {
        minLat: Math.min(...lats),
        maxLat: Math.max(...lats),
        minLon: Math.min(...lons),
        maxLon: Math.max(...lons),
    }
}

function boundsContain(outer: Bounds, inner: Bounds): boolean {
    return (
        outer.minLat <= inner.minLat
        && outer.maxLat >= inner.maxLat
        && outer.minLon <= inner.minLon
        && outer.maxLon >= inner.maxLon
    )
}

function ringContains(
    ring: readonly (readonly number[])[],
    lat: number,
    lon: number,
): boolean {
    let inside = false
    for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
        const [latI, lonI] = ring[i]
        const [latJ, lonJ] = ring[j]
        if (
            latI > lat !== latJ > lat
            && lon < ((lonJ - lonI) * (lat - latI)) / (latJ - latI) + lonI
        ) {
            inside = !inside
        }
    }
    return inside
}

function linkContained(
    rings: readonly RankedRing[],
    neighbours: Map<number, Set<number>>,
): void {
    const bounds = rings.map((ranked) => boundsOf(ranked.ring))
    for (let outer = 0; outer < rings.length; outer++) {
        for (let inner = 0; inner < rings.length; inner++) {
            const outerRank = rings[outer].rank
            const innerRank = rings[inner].rank
            if (outerRank === innerRank) {
                continue
            }
            if (neighbours.get(outerRank)?.has(innerRank)) {
                continue
            }
            if (!boundsContain(bounds[outer], bounds[inner])) {
                continue
            }
            const [lat, lon] = rings[inner].ring[0]
            if (ringContains(rings[outer].ring, lat, lon)) {
                neighbours.get(outerRank)?.add(innerRank)
                neighbours.get(innerRank)?.add(outerRank)
            }
        }
    }
}

function densify(ring: readonly PlanePoint[]): PlanePoint[] {
    const out: PlanePoint[] = []
    for (let i = 0; i < ring.length; i++) {
        const from = ring[i]
        const to = ring[(i + 1) % ring.length]
        const length = Math.hypot(to.x - from.x, to.y - from.y)
        const steps = Math.max(1, Math.ceil(length / OUTLINE_STEP_M))
        for (let step = 0; step < steps; step++) {
            const f = step / steps
            out.push({
                rank: from.rank,
                x: from.x + (to.x - from.x) * f,
                y: from.y + (to.y - from.y) * f,
            })
        }
    }
    return out
}

function linkNear(
    points: readonly PlanePoint[],
    reach: number,
    neighbours: Map<number, Set<number>>,
): void {
    const cells = new Map<string, PlanePoint[]>()
    const cellOf = (value: number) => Math.floor(value / reach)
    for (const point of points) {
        const key = `${cellOf(point.x)},${cellOf(point.y)}`
        const cell = cells.get(key)
        if (cell) {
            cell.push(point)
        } else {
            cells.set(key, [point])
        }
    }
    const reachSquared = reach * reach
    for (const point of points) {
        const cx = cellOf(point.x)
        const cy = cellOf(point.y)
        for (let dx = -1; dx <= 1; dx++) {
            for (let dy = -1; dy <= 1; dy++) {
                for (const other of cells.get(`${cx + dx},${cy + dy}`) ?? []) {
                    if (other.rank === point.rank) {
                        continue
                    }
                    if (neighbours.get(point.rank)?.has(other.rank)) {
                        continue
                    }
                    const ddx = other.x - point.x
                    const ddy = other.y - point.y
                    if (ddx * ddx + ddy * ddy <= reachSquared) {
                        neighbours.get(point.rank)?.add(other.rank)
                        neighbours.get(other.rank)?.add(point.rank)
                    }
                }
            }
        }
    }
}

function greedySlots(
    ranks: readonly number[],
    neighbours: ReadonlyMap<number, ReadonlySet<number>>,
): Record<number, number> {
    const degree = (rank: number) => neighbours.get(rank)?.size ?? 0
    const order = [...ranks].sort((a, b) => degree(b) - degree(a) || a - b)
    const slots: Record<number, number> = {}
    const usage = new Array<number>(COLOUR_SLOTS + 1).fill(0)
    for (const rank of order) {
        const taken = new Set<number>()
        for (const neighbour of neighbours.get(rank) ?? []) {
            const slot = slots[neighbour]
            if (slot) {
                taken.add(slot)
            }
        }
        let best = 0
        for (let slot = 1; slot <= COLOUR_SLOTS; slot++) {
            if (taken.has(slot) && taken.size < COLOUR_SLOTS) {
                continue
            }
            if (best === 0 || usage[slot] < usage[best]) {
                best = slot
            }
        }
        slots[rank] = best
        usage[best]++
    }
    return slots
}
