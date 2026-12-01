// The model runs in a shadow root on an element of the host page, so its styles stay in and the host's stay
// out. From inside, `document` only sees that host element: code that needs the model's top element, its
// focused element or the real target of an event asks this module instead.

let appElement: HTMLElement | undefined
const documentSheet = new CSSStyleSheet()

/**
 * Put a shadow root with `css` on `host` and return the element to mount the app into.
 *
 * The app takes the size of `host`, so the host must give it a width and a height. Svelte components must be
 * compiled with `css: "injected"`, so their styles land in the shadow root as well.
 */
export function createUiRoot(host: HTMLElement, css: string): HTMLElement {
    const shadowRoot = host.shadowRoot ?? host.attachShadow({ mode: "open" })
    const sheet = new CSSStyleSheet()
    sheet.replaceSync(css)
    shadowRoot.adoptedStyleSheets = [sheet]
    addDocumentRules(sheet)

    // The frame is the size container that the container queries and --lux-window-w/-h measure. The app
    // inside it carries the UI zoom, which a container can't do for its own queries.
    const frame = document.createElement("div")
    frame.className = "lux-frame"
    appElement = document.createElement("div")
    appElement.className = "lux-app"
    frame.append(appElement)
    shadowRoot.replaceChildren(frame)
    return appElement
}

/**
 * Browsers ignore `@font-face` and `@property` inside a shadow root, and Tailwind needs `@property` for shadows,
 * rings and transforms. Copy those rules to the host document: they only name fonts and register `--tw-*`
 * variables, they don't style anything there.
 */
function addDocumentRules(sheet: CSSStyleSheet): void {
    const documentRules = flattenRules(sheet.cssRules)
        .filter(
            (rule) =>
                rule instanceof CSSFontFaceRule
                || rule instanceof CSSPropertyRule,
        )
        .map((rule) => rule.cssText)
    documentSheet.replaceSync(documentRules.join("\n"))
    if (!document.adoptedStyleSheets.includes(documentSheet)) {
        document.adoptedStyleSheets = [
            ...document.adoptedStyleSheets,
            documentSheet,
        ]
    }
}

function flattenRules(rules: CSSRuleList): CSSRule[] {
    return [...rules].flatMap((rule) =>
        rule instanceof CSSGroupingRule ? flattenRules(rule.cssRules) : [rule],
    )
}

/** The element that carries the theme, the language and the app-wide CSS variables. */
export function uiRoot(): HTMLElement {
    return appElement ?? document.documentElement
}

/** Where to ask for the focused element or the element under the pointer. */
export function uiDocument(): Document | ShadowRoot {
    return (appElement?.getRootNode() as ShadowRoot | undefined) ?? document
}

/** The element an event started on. A listener on `document` gets the host element as `event.target`. */
export function eventOrigin(event: Event): EventTarget | null {
    return event.composedPath()[0] ?? event.target
}

/**
 * Svelte action: move the element to the top of the app. Inside `<main>`, a stacking context at z-20, a
 * z-index only counts within it, so the header (z-30) would draw over a dialog and keep taking clicks.
 */
export function portal(node: HTMLElement): { destroy: () => void } {
    uiRoot().appendChild(node)
    return { destroy: () => node.remove() }
}

/** The model's window on the screen: the frame in the host element, in screen px. */
export function uiWindowRect(): DOMRect {
    return (
        appElement?.parentElement?.getBoundingClientRect()
        ?? new DOMRect(0, 0, innerWidth, innerHeight)
    )
}
