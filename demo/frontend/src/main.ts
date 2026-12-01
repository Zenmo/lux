import { mount as svelteMount, unmount as svelteUnmount } from "svelte"
import type { MountParameters, EntrypointModule } from "@zenmo/orchestrator-entrypoint"
import { createUiRoot, setBaseUrl, setFavicon } from "lux-frontend"
import DemoProject from "./DemoProject.svelte"
import css from "./app.css?inline"

// Check that this module can be used from the LUX Orchestrator
import * as entrypoint from "./main";
entrypoint satisfies EntrypointModule;

/**
 * Mount the LUX demo frontend into the target DOM element and connect it to the session base URL.
 * The model fills the element and keeps its styles inside it.
 */
export function mount(parameters: MountParameters) {
    setBaseUrl(parameters.baseUrl)

    const instance = svelteMount(DemoProject, {
        target: createUiRoot(parameters.element, css),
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

const standaloneTarget =
    typeof document !== "undefined"
        ? document.querySelector<HTMLElement>("#app[data-standalone-lux-demo]")
        : null

if (standaloneTarget) {
    setFavicon()
    mount({
        baseUrl: import.meta.env?.VITE_ENGINE_API ?? "http://localhost:8080",
        element: standaloneTarget,
    })
}
