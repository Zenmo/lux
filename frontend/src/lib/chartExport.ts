// Exporting what a chart card shows: its data as a CSV file, or a picture of it as a PNG file.

import * as echarts from "echarts"
import { cssVar } from "./format"
import { t } from "./i18n/labels"
import { uiZoom } from "./uiZoom"

type Cell = string | number | null | undefined

export function csvNum(value: number, decimals = 6): string {
    if (value == null || !isFinite(value)) {
        return ""
    }
    return String(Math.round(value * 10 ** decimals) / 10 ** decimals)
}
function csvCell(value: Cell): string {
    if (value == null) {
        return ""
    }
    if (typeof value === "number") {
        return csvNum(value)
    }
    return /[",\r\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value
}
export function csvText(rows: readonly (readonly Cell[])[]): string {
    return rows.map((row) => row.map(csvCell).join(",")).join("\r\n")
}

function saveUrl(url: string, name: string): void {
    const anchor = document.createElement("a")
    anchor.href = url
    anchor.download = name
    document.body.appendChild(anchor)
    anchor.click()
    anchor.remove()
}
export function downloadBlob(blob: Blob, name: string): void {
    const url = URL.createObjectURL(blob)
    saveUrl(url, name)
    URL.revokeObjectURL(url)
}
export function downloadCsv(text: string, name: string): void {
    const BOM = String.fromCharCode(0xfeff)
    const url = URL.createObjectURL(
        new Blob([BOM + text], { type: "text/csv;charset=utf-8" }),
    )
    saveUrl(url, name)
    URL.revokeObjectURL(url)
}
export function downloadPng(dataUrl: string, name: string): void {
    saveUrl(dataUrl, name)
}

/** A file name stem: letters, digits, dots and dashes only. */
export function fileStem(text: string): string {
    return text.replace(/[^\w.-]+/g, "-").replace(/^-+|-+$/g, "")
}

/** The charts drawn in a card, top to bottom. The time bar is a control, not a chart, so it is left out. */
export function chartsIn(card: HTMLElement): echarts.ECharts[] {
    return [...card.querySelectorAll<HTMLElement>("[_echarts_instance_]")]
        .filter((element) => !element.closest(".tb"))
        .map((element) => echarts.getInstanceByDom(element))
        .filter((chart): chart is echarts.ECharts => !!chart)
}

// ---- data -------------------------------------------------------------------------------------------------------

/** The values one chart draws, as rows: a header first, then one row per point on the x axis. */
function tableOf(chart: echarts.ECharts): Cell[][] | null {
    const option = chart.getOption() as any
    const off: Record<string, boolean> = option.legend?.[0]?.selected ?? {}
    // A sankey or a pie is one series that may have no name; any other series needs one to head its column.
    const series = ((option.series ?? []) as any[]).filter(
        (one) =>
            (one.type === "sankey"
                || one.type === "pie"
                || (one.name && !String(one.name).startsWith("__")))
            && off[one.name] !== false
            && ((one.data?.length ?? 0) > 0 || (one.links?.length ?? 0) > 0),
    )
    if (series.length === 0) {
        return null
    }
    const first = series[0]
    if (first.type === "sankey") {
        return [
            [t("export.col.from"), t("export.col.to"), t("export.col.value")],
            ...(first.links as any[]).map((link) => [
                link.source,
                link.target,
                link.value,
            ]),
        ]
    }
    if (first.type === "pie") {
        return [
            [t("export.col.name"), t("export.col.value")],
            ...(first.data as any[]).map((slice) => [slice.name, slice.value]),
        ]
    }
    const xAxis = option.xAxis?.[0] ?? {}
    const yAxis = option.yAxis?.[0] ?? {}
    const categoryAxis =
        xAxis.type === "category"
            ? xAxis
            : yAxis.type === "category"
              ? yAxis
              : null
    const categories: string[] | null = categoryAxis
        ? ((categoryAxis.data ?? []) as any[]).map((category) =>
              String(
                  category && typeof category === "object"
                      ? category.value
                      : category,
              ),
          )
        : null
    const horizontal = categoryAxis != null && categoryAxis === yAxis
    const keys: Array<string | number> = []
    const rowOf = new Map<string | number, Cell[]>()
    series.forEach((one, column) => {
        ;((one.data ?? []) as any[]).forEach((point, index) => {
            const raw =
                point && typeof point === "object" && !Array.isArray(point)
                    ? point.value
                    : point
            let key: string | number = categories ? categories[index] : index
            let value: unknown = raw
            if (Array.isArray(raw)) {
                key = horizontal ? raw[1] : raw[0]
                value = horizontal ? raw[0] : raw[1]
                if (categories && typeof key === "number") {
                    key = categories[key] ?? key
                }
            }
            let row = rowOf.get(key)
            if (!row) {
                row = new Array<Cell>(series.length).fill(null)
                rowOf.set(key, row)
                keys.push(key)
            }
            row[column] = value == null ? null : Number(value)
        })
    })
    if (!categories) {
        keys.sort((a, b) => Number(a) - Number(b))
    }
    const keyName = categoryAxis?.name ?? xAxis.name ?? ""
    return [
        [keyName, ...series.map((one) => String(one.name))],
        ...keys.map((key) => [key, ...(rowOf.get(key) ?? [])]),
    ]
}

/** One CSV text for every chart in a card. With more than one chart, each table starts with its title. */
export function chartsCsv(card: HTMLElement): string | null {
    const sections: Cell[][] = []
    for (const chart of chartsIn(card)) {
        const table = tableOf(chart)
        if (!table) {
            continue
        }
        if (sections.length) {
            sections.push([])
        }
        const title = chart.getDom().getAttribute("aria-label")
        sections.push(...(title ? [[title], ...table] : table))
    }
    return sections.length ? csvText(sections) : null
}

// ---- photo ------------------------------------------------------------------------------------------------------

interface LegendItem {
    name: string
    value: string
    color: string
    line: boolean
}
interface Block {
    heading: string | null
    chart: echarts.ECharts
    legend: LegendItem[]
}

function legendItems(legend: Element | null): LegendItem[] {
    if (!legend) {
        return []
    }
    return [...legend.querySelectorAll(".rc-lrow:not(.rc-lrow--off)")].map(
        (row) => {
            const mark = row.querySelector<HTMLElement>(".rc-mark")
            const style = mark ? getComputedStyle(mark) : null
            const line =
                !!mark
                && (mark.classList.contains("rc-mark--line")
                    || mark.classList.contains("rc-mark--dash"))
            return {
                name: row.querySelector(".rc-lname")?.textContent?.trim() ?? "",
                value: row.querySelector(".rc-lval")?.textContent?.trim() ?? "",
                color: (line ? style?.color : style?.backgroundColor) || "#888",
                line,
            }
        },
    )
}

/** Each chart of a card, with the heading above it and the legend below it. */
function blocksOf(card: HTMLElement): Block[] {
    return chartsIn(card).map((chart) => {
        const dom = chart.getDom()
        const block = dom.closest(".rc-panelblock")
        // A chart outside a panel block keeps its legend right after its own wrapper.
        const next = dom.parentElement?.nextElementSibling ?? null
        return {
            heading:
                block?.querySelector(".rc-panel__h")?.textContent?.trim()
                || null,
            chart,
            legend: legendItems(
                block
                    ? block.querySelector(".rc-legend")
                    : next?.classList.contains("rc-legend")
                      ? next
                      : null,
            ),
        }
    })
}

function loadImage(source: string): Promise<HTMLImageElement> {
    return new Promise((resolve, reject) => {
        const image = new Image()
        image.onload = () => resolve(image)
        image.onerror = reject
        image.src = source
    })
}

const PAD = 16
const GAP = 12
const LEGEND_ROW = 18

/** A picture of the card: its title and sub-line, then every chart with its heading and legend. */
export async function cardPhoto(
    card: HTMLElement,
    title: string,
    subtitle: string,
): Promise<string | null> {
    const blocks = blocksOf(card)
    if (blocks.length === 0) {
        return null
    }
    // 2x the zoomed screen.
    const ratio = 2 * uiZoom()
    const width = Math.max(...blocks.map((block) => block.chart.getWidth()))
    const legendHeight = (block: Block): number =>
        block.legend.length
            ? 6 + Math.ceil(block.legend.length / 2) * LEGEND_ROW
            : 0
    let height = PAD + 22 + (subtitle ? 18 : 0)
    for (const block of blocks) {
        height +=
            GAP
            + (block.heading ? 18 : 0)
            + block.chart.getHeight()
            + legendHeight(block)
    }
    height += PAD
    const canvas = document.createElement("canvas")
    canvas.width = Math.round((width + 2 * PAD) * ratio)
    canvas.height = Math.round(height * ratio)
    const context = canvas.getContext("2d")
    if (!context) {
        return null
    }
    const font = getComputedStyle(card).fontFamily
    const background = cssVar("--lux-surface") || "#ffffff"
    context.scale(ratio, ratio)
    context.fillStyle = background
    context.fillRect(0, 0, width + 2 * PAD, height)
    context.textBaseline = "top"
    let y = PAD
    context.fillStyle = cssVar("--lux-text")
    context.font = `700 16px ${font}`
    context.fillText(title, PAD, y)
    y += 22
    if (subtitle) {
        context.fillStyle = cssVar("--lux-text-muted")
        context.font = `12px ${font}`
        context.fillText(subtitle, PAD, y)
        y += 18
    }
    for (const block of blocks) {
        y += GAP
        if (block.heading) {
            context.fillStyle = cssVar("--lux-text-faint")
            context.font = `700 11px ${font}`
            context.fillText(block.heading.toUpperCase(), PAD, y)
            y += 18
        }
        const image = await loadImage(
            block.chart.getDataURL({
                type: "png",
                pixelRatio: ratio,
                backgroundColor: background,
            }),
        )
        context.drawImage(
            image,
            PAD,
            y,
            block.chart.getWidth(),
            block.chart.getHeight(),
        )
        y += block.chart.getHeight()
        if (block.legend.length) {
            y += 6
            context.font = `11px ${font}`
            block.legend.forEach((item, index) => {
                const x = PAD + (index % 2) * (width / 2)
                const rowY = y + Math.floor(index / 2) * LEGEND_ROW
                context.fillStyle = item.color
                if (item.line) {
                    context.fillRect(x, rowY + 6, 10, 2)
                } else {
                    context.fillRect(x, rowY + 2, 10, 10)
                }
                context.fillStyle = cssVar("--lux-text")
                context.fillText(
                    item.value ? `${item.name}  ${item.value}` : item.name,
                    x + 16,
                    rowY + 1,
                )
            })
            y += Math.ceil(block.legend.length / 2) * LEGEND_ROW
        }
    }
    return canvas.toDataURL("image/png")
}
