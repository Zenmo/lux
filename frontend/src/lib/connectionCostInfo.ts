// The text behind the info icon of each cost part of the connection costs: which amounts and prices the
// year amount follows from. Every number in it is served; this only puts them into a sentence.
import type {
    ConnectionCostBilling,
    ConnectionCostPart,
    ConnectionCosts,
} from "lux-shared"
import type { InfoText } from "./chartInfo.js"
import { fmt0, fmt1, fmtEur, fmtEurPrice } from "./format.js"
import { t, tf } from "./i18n/labels.js"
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
    return partSentence(costs, part, INFO_KEY[costs.billing.name][part])
}

function partSentence(costs: ConnectionCosts, part: Part, key: LabelKey): string {
    const amount = costs.parts.find(
        (candidate) => candidate.part.name === part,
    )?.amount
    return tf(key, {
        ...numbersOf(costs, part),
        amount: fmtEur(amount?.scenario_eur),
        members: fmt0(costs.basis.memberCount),
    })
}

export function groupContractInfo(costs: ConnectionCosts): InfoText {
    const gto_eur = costs.total.scenario_eur
    const small_eur = costs.smallConnections_eur
    return {
        what: tf("info.connCosts.group.steps.intro", {
            members: fmt0(costs.basis.memberCount),
        }),
        steps: [
            t("info.connCosts.group.steps.tariff"),
            partSentence(costs, "PHYSICAL_CONNECTION", "info.connCosts.group.steps.physical"),
            tf("info.connCosts.group.steps.capacity", {
                kW: fmt1(costs.basis.contractedCapacity_kW),
            }),
            partSentence(costs, "FIXED_CONTRACT", "info.connCosts.group.steps.contract"),
            partSentence(costs, "TRANSPORT", "info.connCosts.group.steps.transport"),
            partSentence(costs, "MONTHLY_PEAKS", "info.connCosts.group.steps.peaks"),
            tf("info.connCosts.group.steps.total", { amount: fmtEur(gto_eur) }),
        ],
        note:
            costs.smallConnectionCount != null && small_eur != null
                ? tf("info.connCosts.group.steps.small", {
                      n: fmt0(costs.smallConnectionCount),
                      amount: fmtEur(small_eur),
                      total: fmtEur((gto_eur ?? 0) + small_eur),
                  })
                : undefined,
    }
}
