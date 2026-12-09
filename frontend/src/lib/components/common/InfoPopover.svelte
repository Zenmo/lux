<script lang="ts">
    // ⓘ button + a popover (what / when to use it / how to read it). Position: fixed, with
    // JS-computed coordinates, so the popover is never clipped by the results panel's overflow-scroll.
    // The popover moves to the top of the app: inside a container query box (the key figures) `fixed`
    // would place it relative to that box instead of the model's window.
    // Accessible: button carries aria-expanded, popover is role="dialog"; closes on Escape, outside
    // click, and scroll/resize.
    //
    // Focus ring: relies on lux-tokens.css's default focus ring (2px, meets WCAG 1.4.11's 3:1 non-text
    // contrast minimum) rather than a per-component override — a prior `ring-accent/50` override
    // measured below that minimum.
    import {
        eventOrigin,
        portal,
        uiDocument,
        uiWindowRect,
        watchUiWindowSize,
    } from "../../uiRoot"
    import { tick } from "svelte"
    import { uiZoom } from "../../uiZoom.js"
    import type { InfoText } from "../../chartInfo.js"
    import type { LabelKey } from "../../i18n/labels.js"
    import { LABELS, t, tf } from "../../i18n/labels.js"

    let { title = "", info }: { title?: string; info: InfoText } = $props()

    // Two kinds of caller land here, handing in two different things:
    //   ResultsPanel  → a ROW NAME from the string table (`info.<chart>.what`), looked up with `t()`.
    //   ControlPanel, CompanyPanel → text they already resolved: the engine's own help text, or — when
    //                   the engine serves none — the "not built yet" placeholder.
    // `say()` looks a string up only when it IS a row name, and prints anything else as-is; calling
    // `t()` unconditionally on both kinds would crash on a name `t()` doesn't recognize.
    const isKey = (text: string): text is LabelKey =>
        Object.prototype.hasOwnProperty.call(LABELS, text)
    const say = (text: string): string => (isKey(text) ? t(text) : text)

    const whatText = $derived(info.what ? say(info.what) : "")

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
        // Screen px to CSS px, from the corner of the model's window: the popover is fixed inside it.
        const zoom = uiZoom()
        const screen = button.getBoundingClientRect()
        const frame = uiWindowRect()
        const rect = {
            top: (screen.top - frame.top) / zoom,
            right: (screen.right - frame.left) / zoom,
            bottom: (screen.bottom - frame.top) / zoom,
        }
        const viewW = frame.width / zoom,
            viewH = frame.height / zoom
        const width = popover.offsetWidth,
            height = popover.offsetHeight
        const margin = 8
        left = Math.min(
            Math.max(margin, rect.right - width),
            viewW - width - margin,
        )
        if (rect.bottom + height + margin <= viewH) {
            top = rect.bottom + 6
        } else if (rect.top - height - margin >= 0) {
            top = rect.top - height - 6
        } else {
            top = Math.max(margin, viewH - height - margin)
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
            const target = eventOrigin(e) as Node
            if (button?.contains(target) || popover?.contains(target)) {
                return
            }
            close(false)
        }
        // Scrolls inside the model stop at its shadow root, so listen there as well as on the page.
        const modelDocument = uiDocument()
        modelDocument.addEventListener("scroll", reposition, true)
        window.addEventListener("scroll", reposition, true)
        const stopWatchingWindow = watchUiWindowSize(reposition)
        window.addEventListener("keydown", onKey, true)
        document.addEventListener("pointerdown", onPointer, true)
        return () => {
            modelDocument.removeEventListener("scroll", reposition, true)
            window.removeEventListener("scroll", reposition, true)
            stopWatchingWindow()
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
    class="grid h-6 w-6 shrink-0 place-items-center cursor-pointer rounded-full text-faint transition hover:border-accent hover:text-accent {open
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
        use:portal
        role="dialog"
        aria-label={tf("info.dialog.explain", { title })}
        tabindex="-1"
        style="top:{top}px; left:{left}px"
        class="lux-scroll fixed z-50 max-h-[calc(0.7*var(--lux-window-h))] w-[300px] max-w-[calc(var(--lux-window-w)-16px)] overflow-y-auto rounded-lg border border-border-strong bg-overlay p-4 text-left shadow-lg"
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
        {#if info.terms?.length}
            <dl class="mt-3 space-y-2 text-xs">
                {#each info.terms as entry (entry.term)}
                    <div>
                        <dt class="font-semibold text-text">{say(entry.term)}</dt>
                        <dd class="text-muted">{say(entry.text)}</dd>
                    </div>
                {/each}
            </dl>
        {/if}
        {#if info.steps?.length}
            <ol class="mt-2 list-decimal space-y-1 pl-5 text-xs text-text">
                {#each info.steps as step, i (i)}<li>{say(step)}</li>{/each}
            </ol>
        {/if}
        {#if info.note}<p class="mt-3 text-xs text-muted">{say(info.note)}</p>{/if}
        {#if info.purpose}
            <div class="mt-3">
                <div
                    class="mb-1 text-xs font-semibold uppercase tracking-wide text-accent"
                >
                    {t("info.section.purpose")}
                </div>
                <p class="text-xs text-muted">{say(info.purpose)}</p>
            </div>
        {/if}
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
    </div>
{/if}
