/** The page's CSS zoom. Divide screen px (getBoundingClientRect, innerWidth) by it to get CSS px. */
export function uiZoom(): number {
    return document.documentElement.currentCSSZoom || 1
}
