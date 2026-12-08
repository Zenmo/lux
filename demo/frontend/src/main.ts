import { type ComponentProps, mount as svelteMount, unmount as svelteUnmount } from "svelte"
import type {
    MountParameters,
    EntrypointModule,
    OrchestratorMountFn,
} from "@zenmo/orchestrator-entrypoint"
import { createUiRoot, removeUiRoot, setBaseUrl, setFavicon } from "lux-frontend"
import DemoProject from "./DemoProject.svelte"
import css from "./app.css?inline"

// Check that this module can be used from the LUX Orchestrator
import * as entrypoint from "./main";
entrypoint satisfies EntrypointModule;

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
            removeUiRoot()
        },
    }
}

/**
 * Common logic for standalone and in-orchestrator run.
 * The model fills the element and keeps its styles inside it.
 */
function startUi(target: HTMLElement, props: ComponentProps<typeof DemoProject> = {}) {
    return svelteMount(DemoProject, {
        target: createUiRoot(target, css),
        props,
    })
}

const standaloneTarget =
    typeof document !== "undefined"
        ? document.querySelector<HTMLElement>("#app[data-standalone-lux-demo]")
        : null

if (standaloneTarget) {
    setFavicon()
    startUi(standaloneTarget)
}
