// Theme state (LUX: data-theme="dark|light" on the app root). DESIGN.md §0.2: every screen works in both.
// Reactive across modules via an exported $state object.
import { uiRoot } from "./uiRoot"

export const themeState = $state<{ current: "dark" | "light" }>({
    current: "dark",
})

const KEY = "lux-theme"

export function initTheme() {
    let initial: "dark" | "light" = "dark"
    try {
        const saved = localStorage.getItem(KEY)
        if (saved === "dark" || saved === "light") {
            initial = saved
        } else if (
            window.matchMedia?.("(prefers-color-scheme: light)").matches
        ) {
            initial = "light"
        }
    } catch {
        /* ignore */
    }
    apply(initial)
}

export function toggleTheme() {
    apply(themeState.current === "dark" ? "light" : "dark")
}

function apply(t: "dark" | "light") {
    themeState.current = t
    uiRoot().setAttribute("data-theme", t)
    try {
        localStorage.setItem(KEY, t)
    } catch {
        /* ignore */
    }
}
