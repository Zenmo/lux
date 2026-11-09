import type { ChartSelection, OptionContext } from "lux-frontend"

export const demoChartSelection = ({
    dataset,
}: OptionContext): ChartSelection => {
    switch (dataset) {
        // The neighbourhood has no economic data to chart.
        case "Demo_Woonwijk":
            return { economic: [] }
        case "Demo_Bedrijventerrein":
            return {}
        default:
            return {}
    }
}
