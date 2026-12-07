import { type ComponentProps, mount as svelteMount, unmount as svelteUnmount } from "svelte"
import type {
    MountParameters,
    EntrypointModule,
    OrchestratorMountFn,
} from "@zenmo/orchestrator-entrypoint"
import { setBaseUrl } from "lux-frontend"
import DemoProject from "./DemoProject.svelte"
import "./app.css"

// Check that this module can be used from the LUX Orchestrator
import * as entrypoint from "./main";
entrypoint satisfies EntrypointModule;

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
 * Function exposed for the Orchestrator to mount the LUX demo frontend into the target DOM element
 * and connect it to the session base URL.
 */
export const mount: OrchestratorMountFn = (parameters: MountParameters) => {
    setBaseUrl(parameters.baseUrl)

    const instance = startUi(parameters.element, {
        onEndSession: parameters.endSession,
    })

    return {
        unmount: () => {
            void svelteUnmount(instance)
        },
    }
}

/**
 * Common logic for standalone and in-orchestrator run.
 */
function startUi(target: HTMLElement, props: ComponentProps<typeof DemoProject> = {}) {
    ensureStylesheetLoaded()

    return svelteMount(DemoProject, {
        target,
        props,
    })
}

const standaloneTarget =
    typeof document !== "undefined"
        ? document.querySelector<HTMLElement>("#app[data-standalone-lux-demo]")
        : null


if (standaloneTarget) {
    startUi(standaloneTarget)
}
