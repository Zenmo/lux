// Theme state, reactive across modules. App puts it on its top element as data-theme="dark|light".
// DESIGN.md §0.2: every screen works in both.

export const themeState = $state<{ current: "dark" | "light" }>({
    current: "light",
})

const KEY = "lux-theme"

export function initTheme() {
    let initial: "dark" | "light" = "light"
    try {
        const saved = localStorage.getItem(KEY)
        if (saved === "dark" || saved === "light") {
            initial = saved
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
    try {
        localStorage.setItem(KEY, t)
    } catch {
        /* ignore */
    }
}
