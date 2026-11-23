import type { BuildingLayer, LegendItem } from "lux-frontend"

// Okabe-Ito colours, which stay apart for colourblind viewers.
const READY: LegendItem = {
    label: { nl: "Klaar", en: "Ready" },
    color: "#009E73",
}
const INSULATE_FIRST: LegendItem = {
    label: { nl: "Eerst isoleren", en: "Insulate first" },
    color: "#F0E442",
}
const INSULATE_A_LOT: LegendItem = {
    label: { nl: "Flink isoleren", en: "Insulate a lot" },
    color: "#D55E00",
}

/**
 * Homes grouped by how much insulation they need before a heat pump can heat them, read from the energy
 * label. A home without a label is painted as unknown.
 */
export const heatPumpReadiness: BuildingLayer = {
    id: "heatPumpReadiness",
    label: { nl: "Warmtepompklaar", en: "Heat pump ready" },
    note: {
        nl: "Ingedeeld op energielabel: A t/m C is klaar, D en E eerst isoleren, F en G flink isoleren.",
        en: "Grouped by energy label: A to C is ready, D and E insulate first, F and G insulate a lot.",
    },
    legendItems: () => [READY, INSULATE_FIRST, INSULATE_A_LOT],
    visualize: (building) => {
        switch (building.energyLabel) {
            case "A":
            case "B":
            case "C":
                return { type: "color", color: READY.color }
            case "D":
            case "E":
                return { type: "color", color: INSULATE_FIRST.color }
            case "F":
            case "G":
                return { type: "color", color: INSULATE_A_LOT.color }
            default:
                return null
        }
    },
}
