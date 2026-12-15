// The model runs in a shadow root, so its styles don't leak onto the host page and the page's styles don't leak
// in. Inside a shadow root, `document` can't see the model's elements: use the functions here to find the
// model's top element, its focused element or the element an event really started on.
//
// Only one model can be mounted per page: every function here works on the last one mounted.

let shadowHost: HTMLElement | undefined
let shadowRoot: ShadowRoot | undefined
let positionedContainer: { element: HTMLElement; position: string } | undefined
const pageStyleSheet = new CSSStyleSheet()

/**
 * Add the model's shadow root inside `container` and return it, to mount the app in.
 *
 * The model fills `container`, so give `container` a height or a min-height. `css` is the model's whole
 * stylesheet. Compile the Svelte components with `css: "injected"`, so their styles end up in the shadow root too.
 */
export function createUiRoot(container: HTMLElement, css: string): ShadowRoot {
    removeUiRoot()

    // A shadow root can't be taken off an element again. Put it on an element of our own, so that removeUiRoot
    // leaves `container` the way it was. Position it to fill `container`: `height: 100%` comes out as 0 when
    // `container` only has a min-height.
    shadowHost = document.createElement("div")
    shadowHost.style.cssText = "position: absolute; inset: 0"
    if (getComputedStyle(container).position === "static") {
        positionedContainer = {
            element: container,
            position: container.style.position,
        }
        container.style.position = "relative"
    }
    shadowRoot = shadowHost.attachShadow({ mode: "open" })
    const styleSheet = new CSSStyleSheet()
    styleSheet.replaceSync(css)
    shadowRoot.adoptedStyleSheets = [styleSheet]
    copyPageLevelRules(styleSheet)
    container.append(shadowHost)
    return shadowRoot
}

/** Remove what createUiRoot added. Unmount the app first. */
export function removeUiRoot(): void {
    shadowHost?.remove()
    shadowHost = undefined
    shadowRoot = undefined
    if (positionedContainer) {
        positionedContainer.element.style.position =
            positionedContainer.position
        positionedContainer = undefined
    }
    document.adoptedStyleSheets = document.adoptedStyleSheets.filter(
        (sheet) => sheet !== pageStyleSheet,
    )
}

/**
 * Browsers ignore `@font-face` and `@property` inside a shadow root, and Tailwind needs `@property` for shadows,
 * rings and transforms. Copy those rules to the page. They only name fonts and declare `--tw-*` variables, so
 * they don't change how the page looks.
 */
function copyPageLevelRules(styleSheet: CSSStyleSheet): void {
    // Match on the text: Firefox before 128 has no CSSPropertyRule to check against.
    const pageLevelRules = allRules(styleSheet.cssRules)
        .map((rule) => rule.cssText)
        .filter(
            (text) =>
                text.startsWith("@font-face") || text.startsWith("@property"),
        )
    pageStyleSheet.replaceSync(pageLevelRules.join("\n"))
    document.adoptedStyleSheets = [
        ...document.adoptedStyleSheets,
        pageStyleSheet,
    ]
}

/** The rules of a stylesheet, including the ones nested in `@layer`, `@media` and `@supports`. */
function allRules(rules: CSSRuleList): CSSRule[] {
    return [...rules].flatMap((rule) =>
        rule instanceof CSSGroupingRule ? allRules(rule.cssRules) : [rule],
    )
}

let frameElement: HTMLElement | null = null
let appElement: HTMLElement | null = null

/**
 * The frame App renders around everything: the model's window. Null until App is on the page. Fixed elements,
 * container queries and --lux-window-w/-h go by its size.
 */
function uiFrame(): HTMLElement | null {
    if (!frameElement?.isConnected) {
        frameElement = (shadowRoot ?? document).querySelector<HTMLElement>(
            ".lux-frame",
        )
    }
    return frameElement
}

/**
 * The model's top element, inside the frame. It carries the theme, the language and the app-wide CSS variables.
 * Before App is on the page, the page's own top element.
 */
export function uiRoot(): HTMLElement {
    if (!appElement?.isConnected) {
        appElement = (shadowRoot ?? document).querySelector<HTMLElement>(
            ".lux-app",
        )
    }
    return appElement ?? document.documentElement
}

/** Where to look up the focused element or the element under the pointer. */
export function uiDocument(): Document | ShadowRoot {
    return shadowRoot ?? document
}

/** The element an event started on. A listener on `document` gets the shadow host as `event.target` instead. */
export function eventOrigin(event: Event): EventTarget | null {
    return event.composedPath()[0] ?? event.target
}

/**
 * Svelte action: move the element to the top of the app. Inside `<main>` (z-20) a z-index only counts within
 * `<main>`, so the header (z-30) would cover a dialog and catch its clicks.
 */
export function portal(node: HTMLElement): { destroy: () => void } {
    uiRoot().appendChild(node)
    return { destroy: () => node.remove() }
}

/** The model's window on the screen, in screen px. Without a frame, the browser window. */
export function uiWindowRect(): DOMRect {
    return (
        uiFrame()?.getBoundingClientRect()
        ?? new DOMRect(0, 0, innerWidth, innerHeight)
    )
}

/**
 * Call `onResize` when the model's window changes size. The host page can resize the model without resizing the
 * browser window, so a window `resize` listener isn't enough. Returns a function that stops listening.
 */
export function watchUiWindowSize(onResize: () => void): () => void {
    const frame = uiFrame()
    if (!frame) {
        window.addEventListener("resize", onResize)
        return () => window.removeEventListener("resize", onResize)
    }
    const observer = new ResizeObserver(() => onResize())
    observer.observe(frame)
    return () => observer.disconnect()
}
