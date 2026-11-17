import { mount as svelteMount, unmount as svelteUnmount } from "svelte"
import { setBaseUrl } from "lux-frontend"
import DemoProject from "./DemoProject.svelte"
import "./app.css"

/**
 * Parameters passed by the Orchestrator browser library when mounting the simulation model frontend
 * into a host page.
 *
 * TODO: publish this as an npm package.
 */
export interface MountParameters {
    /**
     * Base URL of the running model session (for example,
     * `https://orchestrator.lux.energy/session/<sessionId>/proxy`).
     * All engine API requests and static asset fetches should be done relative to this URL.
     */
    baseUrl: string
    /**
     * Target DOM element in the host page where the simulation user interface is put.
     */
    element: HTMLElement
    /**
     * Callback to terminate the running session in the Orchestrator and clean up the container.
     * Can be called when the user exits the model.
     */
    endSession?: () => void | Promise<void>
}

/**
 * Inject the model's compiled stylesheet into `document.head` when dynamically imported.
 *
 * Note: Because `style.css` includes Tailwind's global reset (`@layer base` rules on `html`, `body`,
 * `*`) and utility classes, appending it to `document.head` affects the host page's styles as well
 * (and `initTheme()` sets `data-theme` on `document.documentElement`).
 *
 * Mounting inside a ShadowRoot would isolate the CSS reset and selectors from the host document,
 * although `@font-face` declarations still need to be registered on the outer document and
 * document-level lookups (`document.documentElement`, `document.querySelector("header")`) in the
 * model frontend would need to be adapted to query the shadow root instead.
 */
function ensureStylesheetLoaded(): void {
    if (typeof document === "undefined") {
        return
    }
    const stylesheetUrl = new URL("./style.css", import.meta.url).href
    const existingLink = Array.from(
        document.head.querySelectorAll<HTMLLinkElement>('link[rel="stylesheet"]'),
    ).find((linkElement) => linkElement.href === stylesheetUrl)

    if (!existingLink) {
        const linkElement = document.createElement("link")
        linkElement.rel = "stylesheet"
        linkElement.href = stylesheetUrl
        document.head.appendChild(linkElement)
    }
}

/**
 * Mount the LUX demo frontend into the target DOM element and connect it to the session base URL.
 */
export function mount(parameters: MountParameters) {
    ensureStylesheetLoaded()
    setBaseUrl(parameters.baseUrl)

    const instance = svelteMount(DemoProject, {
        target: parameters.element,
        props: {
            onEndSession: parameters.endSession,
        },
    })

    return {
        unmount: () => {
            void svelteUnmount(instance)
        },
    }
}

export default mount

const standaloneTarget =
    typeof document !== "undefined"
        ? document.querySelector<HTMLElement>("#app[data-standalone-lux-demo]")
        : null

if (standaloneTarget) {
    mount({
        baseUrl: import.meta.env?.VITE_ENGINE_API ?? "http://localhost:8080",
        element: standaloneTarget,
    })
}
