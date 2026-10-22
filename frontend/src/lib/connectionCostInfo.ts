// The text behind the info icon of each cost part of the connection costs: which amounts and prices the
// year amount follows from. Every number in it is served; this only puts them into a sentence.
import type {
    ConnectionCostBilling,
    ConnectionCostPart,
    ConnectionCosts,
} from "lux-shared"
import { fmt0, fmt1, fmtEur, fmtEurPrice } from "./format.js"
import { tf } from "./i18n/labels.js"
import type { LabelKey } from "./i18n/labels.js"

type Billing = ConnectionCostBilling["name"]
type Part = ConnectionCostPart["name"]

/** The sentence per cost part, for each way a connection or a group is charged. */
const INFO_KEY: Readonly<Record<Billing, Readonly<Record<Part, LabelKey>>>> = {
    SMALL_CONNECTION: {
        PHYSICAL_CONNECTION: "info.connCosts.physical",
        FIXED_CONTRACT: "info.connCosts.small.contract",
        TRANSPORT: "info.connCosts.small.transport",
        MONTHLY_PEAKS: "info.connCosts.small.peaks",
    },
    LARGE_CONNECTION: {
        PHYSICAL_CONNECTION: "info.connCosts.physical",
        FIXED_CONTRACT: "info.connCosts.large.contract",
        TRANSPORT: "info.connCosts.large.transport",
        MONTHLY_PEAKS: "info.connCosts.large.peaks",
    },
    GROUP_CONTRACT: {
        PHYSICAL_CONNECTION: "info.connCosts.group.physical",
        FIXED_CONTRACT: "info.connCosts.group.contract",
        TRANSPORT: "info.connCosts.group.transport",
        MONTHLY_PEAKS: "info.connCosts.group.peaks",
    },
    CUMULATIVE: {
        PHYSICAL_CONNECTION: "info.connCosts.cumulative",
        FIXED_CONTRACT: "info.connCosts.cumulative",
        TRANSPORT: "info.connCosts.cumulative",
        MONTHLY_PEAKS: "info.connCosts.cumulative",
    },
}

/** The amounts and prices one cost part's sentence names. */
function numbersOf(costs: ConnectionCosts, part: Part): Record<string, string> {
    const basis = costs.basis
    switch (part) {
        case "PHYSICAL_CONNECTION":
            return { kW: fmt1(basis.physicalCapacity_kW) }
        case "FIXED_CONTRACT":
            return {
                fixed: fmtEur(basis.contractFixedAmount_eurpyr),
                kW: fmt1(basis.contractedCapacity_kW),
                price: fmtEurPrice(basis.contractPrice_eurpkWpyr, 2),
                part: fmtEur(basis.contractCapacityAmount_eurpyr),
            }
        case "TRANSPORT":
            return {
                kWh: fmt0(basis.offtake_kWh),
                price: fmtEurPrice(basis.transportPrice_eurpkWh, 4),
            }
        case "MONTHLY_PEAKS":
            return {
                kW: fmt1(basis.summedMonthlyPeaks_kW),
                price: fmtEurPrice(basis.peakPrice_eurpkWpmonth, 2),
            }
    }
}

/** What the year amount of one cost part is made of, in words. */
export function connectionCostInfo(costs: ConnectionCosts, part: Part): string {
    const amount = costs.parts.find(
        (candidate) => candidate.part.name === part,
    )?.amount
    return tf(INFO_KEY[costs.billing.name][part], {
        ...numbersOf(costs, part),
        amount: fmtEur(amount?.scenario_eur),
        members: fmt0(costs.basis.memberCount),
    })
}
