<script lang="ts">
    // A host page can show the model full screen, and then the browser's own way out (Esc) is all there is.
    // Shown only while something is full screen, so it never sits on the bar doing nothing.
    import { t } from "../../i18n/labels"

    let isFullscreen = $state(false)
    $effect(() => {
        const update = () => {
            isFullscreen = document.fullscreenElement !== null
        }
        update()
        document.addEventListener("fullscreenchange", update)
        return () => document.removeEventListener("fullscreenchange", update)
    })
</script>

{#if isFullscreen}
    <button
        type="button"
        class="flex h-[29px] cursor-pointer items-center gap-1.5 rounded-sm border border-border px-2.5 font-heading text-sm font-semibold text-muted transition hover:bg-border/40 hover:text-text"
        onclick={() => void document.exitFullscreen()}
        data-testid="exit-fullscreen-button"
    >
        <svg
            class="h-[15px] w-[15px]"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            aria-hidden="true"
        >
            <path d="M9 3v6H3M15 3v6h6M9 21v-6H3M15 21v-6h6" />
        </svg>
        {t("app.exitFullscreen")}
    </button>
{/if}
