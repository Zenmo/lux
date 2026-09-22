<script lang="ts">
    // ⓘ button + a 3-level popover (what / how to read it / provenance). Position: fixed, with
    // JS-computed coordinates, so the popover is never clipped by the results panel's overflow-scroll.
    // Accessible: button carries aria-expanded, popover is role="dialog"; closes on Escape, outside
    // click, and scroll/resize.
    //
    // Focus ring: relies on lux-tokens.css's default focus ring (2px, meets WCAG 1.4.11's 3:1 non-text
    // contrast minimum) rather than a per-component override — a prior `ring-accent/50` override
    // measured below that minimum.
    import { tick } from "svelte"
    import type { InfoText } from "../../chartInfo.js"
    import { CONTROL_INFO } from "../../chartInfo.js"
    import type { LabelKey } from "../../i18n/labels.js"
    import { LABELS, t, tf } from "../../i18n/labels.js"
    import { LANGS } from "../../i18n/lang.svelte"

    let { title = "", info }: { title?: string; info: InfoText } = $props()

    // Two kinds of caller land here, handing in two different things:
    //   ResultsPanel  → a ROW NAME from the string table (`info.<chart>.what`), looked up with `t()`.
    //   ControlPanel  → text it already resolved: the engine's own help text for that slider, or — when
    //                   the engine serves none — the "not built yet" placeholder.
    // `say()` looks a string up only when it IS a row name, and prints anything else as-is; calling
    // `t()` unconditionally on both kinds would crash on a name `t()` doesn't recognize.
    const isKey = (text: string): text is LabelKey =>
        Object.prototype.hasOwnProperty.call(LABELS, text)
    const say = (text: string): string => (isKey(text) ? t(text) : text)

    // The engine serves no help text for some sliders, or for any scenario; ControlPanel then hands in
    // the placeholder row, and its real explanation comes from `CONTROL_INFO` (lib/chartInfo.ts)
    // instead. THE ENGINE STILL WINS: the table row is only substituted when the text handed in IS that
    // placeholder, so a served `infoTexts` entry is never overruled.
    const PLACEHOLDER_ROWS = [
        "controls.info.scenario",
        "controls.info.slider",
    ] as const
    const isPlaceholder = (text: string, name: string): boolean =>
        PLACEHOLDER_ROWS.some((row) =>
            LANGS.some((lang) => text === tf(row, { name }, lang)),
        )

    const whatText = $derived.by(() => {
        const shown = info.what ? say(info.what) : ""
        const own = CONTROL_INFO[title]
        return own && shown && isPlaceholder(shown, title) ? t(own) : shown
    })

    let open = $state(false)
    let button = $state<HTMLButtonElement | undefined>(undefined)
    let popover = $state<HTMLDivElement | undefined>(undefined)
    let top = $state(0)
    let left = $state(0)

    async function toggle() {
        open = !open
        if (open) {
            await tick()
            position()
            popover?.focus()
        }
    }
    function position() {
        if (!button || !popover) {
            return
        }
        const rect = button.getBoundingClientRect()
        const width = popover.offsetWidth,
            height = popover.offsetHeight
        const margin = 8
        left = Math.min(
            Math.max(margin, rect.right - width),
            window.innerWidth - width - margin,
        )
        if (rect.bottom + height + margin <= window.innerHeight) {
            top = rect.bottom + 6
        } else if (rect.top - height - margin >= 0) {
            top = rect.top - height - 6
        } else {
            top = Math.max(margin, window.innerHeight - height - margin)
        }
    }
    function close(refocus = true) {
        open = false
        if (refocus) {
            button?.focus()
        }
    }

    $effect(() => {
        if (!open) {
            return
        }
        const reposition = () => position()
        const onKey = (e: KeyboardEvent) => {
            if (e.key === "Escape") {
                e.stopPropagation()
                close()
            }
        }
        const onPointer = (e: PointerEvent) => {
            const target = e.target as Node
            if (button?.contains(target) || popover?.contains(target)) {
                return
            }
            close(false)
        }
        window.addEventListener("scroll", reposition, true)
        window.addEventListener("resize", reposition)
        window.addEventListener("keydown", onKey, true)
        document.addEventListener("pointerdown", onPointer, true)
        return () => {
            window.removeEventListener("scroll", reposition, true)
            window.removeEventListener("resize", reposition)
            window.removeEventListener("keydown", onKey, true)
            document.removeEventListener("pointerdown", onPointer, true)
        }
    })
</script>

<button
    bind:this={button}
    type="button"
    onclick={toggle}
    aria-expanded={open}
    aria-label={tf("info.button.explain", { title })}
    class="grid h-6 w-6 shrink-0 place-items-center cursor-pointer rounded-full border border-border text-faint transition hover:border-accent hover:text-accent {open
        ? 'border-accent text-accent'
        : ''}"
>
    <svg
        viewBox="0 0 24 24"
        height="16px"
        width="16px"
        fill="currentColor"
        aria-hidden="true"
    >
        <path
            d="M11,7h2v2h-2V7z M11,11h2v6h-2V11z M12,2C6.48,2,2,6.48,2,12s4.48,10,10,10s10-4.48,10-10S17.52,2,12,2z M12,20 c-4.41,0-8-3.59-8-8s3.59-8,8-8s8,3.59,8,8S16.41,20,12,20z"
        />
    </svg>
</button>

{#if open}
    <div
        bind:this={popover}
        role="dialog"
        aria-label={tf("info.dialog.explain", { title })}
        tabindex="-1"
        style="top:{top}px; left:{left}px"
        class="lux-scroll fixed z-50 max-h-[70vh] w-[300px] max-w-[calc(100vw-16px)] overflow-y-auto rounded-lg border border-border-strong bg-overlay p-4 shadow-lg"
    >
        <div class="mb-2 flex items-start justify-between gap-2">
            <h4 class="font-heading text-sm font-semibold text-text">
                {title}
            </h4>
            <button
                type="button"
                onclick={() => close()}
                aria-label={t("common.close")}
                class="-mr-1 -mt-1 grid h-6 w-6 place-items-center rounded text-faint hover:text-text"
            >
                <svg
                    viewBox="0 0 24 24"
                    width="14"
                    height="14"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    aria-hidden="true"
                >
                    <path d="M6 6l12 12M18 6L6 18" />
                </svg>
            </button>
        </div>
        {#if whatText}<p class="text-sm text-text">{whatText}</p>{/if}
        {#if info.read}
            <div class="mt-3">
                <div
                    class="mb-1 text-xs font-semibold uppercase tracking-wide text-accent"
                >
                    {t("info.section.read")}
                </div>
                <p class="text-xs text-muted">{say(info.read)}</p>
            </div>
        {/if}
        {#if info.source}
            <div class="mt-3 border-t border-border pt-2">
                <div
                    class="mb-1 text-xs font-semibold uppercase tracking-wide text-faint"
                >
                    {t("info.section.source")}
                </div>
                <p class="text-xs text-faint">{say(info.source)}</p>
            </div>
        {/if}
    </div>
{/if}
