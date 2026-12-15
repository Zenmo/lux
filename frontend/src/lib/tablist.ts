import { uiDocument } from "./uiRoot"

// Svelte action: WAI-ARIA keyboard support for a role="tablist" element. Attach with `use:rovingTabs`.
// - Roving tabindex: only the selected tab (aria-selected="true") is in the Tab order (tabindex 0); the rest -1.
// - Arrow Left/Right/Up/Down cycle focus between tabs; Home/End jump to first/last (automatic activation:
//   the moved-to tab is clicked, so the component's own onclick updates the selection).
// - Enter/Space already activate a <button> natively.
// Works for any tablist whose tabs are <button role="tab"> with an aria-selected attribute (the components here).

export function rovingTabs(node: HTMLElement) {
    const tabs = (): HTMLElement[] =>
        Array.from(node.querySelectorAll<HTMLElement>('[role="tab"]'))

    function applyTabindex() {
        const tabElements = tabs()
        let selectedIndex = tabElements.findIndex(
            (tab) => tab.getAttribute("aria-selected") === "true",
        )
        if (selectedIndex < 0) {
            selectedIndex = 0
        }
        tabElements.forEach((tab, index) => {
            tab.tabIndex = index === selectedIndex ? 0 : -1
        })
    }

    function onKeydown(e: KeyboardEvent) {
        const tabElements = tabs()
        const activeIndex = tabElements.indexOf(
            uiDocument().activeElement as HTMLElement,
        )
        if (activeIndex < 0) {
            return
        }
        let nextIndex = activeIndex
        switch (e.key) {
            case "ArrowRight":
            case "ArrowDown":
                nextIndex = (activeIndex + 1) % tabElements.length
                break
            case "ArrowLeft":
            case "ArrowUp":
                nextIndex =
                    (activeIndex - 1 + tabElements.length) % tabElements.length
                break
            case "Home":
                nextIndex = 0
                break
            case "End":
                nextIndex = tabElements.length - 1
                break
            default:
                return
        }
        e.preventDefault()
        tabElements[nextIndex].focus()
        tabElements[nextIndex].click() // automatic activation — let the component's onclick set the state
    }

    node.addEventListener("keydown", onKeydown)
    applyTabindex()
    // Re-apply the roving tabindex whenever a selection flips (after a click/keyboard activation).
    const observer = new MutationObserver(applyTabindex)
    observer.observe(node, {
        attributes: true,
        subtree: true,
        attributeFilter: ["aria-selected"],
    })

    return {
        destroy() {
            node.removeEventListener("keydown", onKeydown)
            observer.disconnect()
        },
    }
}
