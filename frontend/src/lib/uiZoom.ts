import { uiRoot } from "./uiRoot"

/** The app's CSS zoom. Divide screen px (getBoundingClientRect, innerWidth) by it to get CSS px. */
export function uiZoom(): number {
    return uiRoot().currentCSSZoom || 1
}

const POINTER_EVENTS = ["mousedown", "mouseup", "mousemove", "mouseover", "mouseout", "click", "dblclick", "contextmenu", "wheel", "pointerdown", "pointerup", "pointermove", "pointerover", "pointerout"]

export function unzoomPointerEvents(container: HTMLElement): () => void {
    const unzoom = (event: Event) => {
        const zoom = uiZoom()
        const target = event.target
        if (zoom === 1 || !(event instanceof MouseEvent) || !(target instanceof Element)) {
            return
        }
        const rect = target.getBoundingClientRect()
        Object.defineProperty(event, "offsetX", { value: (event.clientX - rect.left) / zoom })
        Object.defineProperty(event, "offsetY", { value: (event.clientY - rect.top) / zoom })
    }
    for (const type of POINTER_EVENTS) {
        container.addEventListener(type, unzoom, true)
    }
    return () => {
        for (const type of POINTER_EVENTS) {
            container.removeEventListener(type, unzoom, true)
        }
    }
}
