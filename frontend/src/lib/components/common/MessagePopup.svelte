<script lang="ts">
    // The pop-up for a warning or an error. A grey cover lies over the whole window and catches every click.
    // In the middle sits one box with an (i) icon, the message and a single button, which is the only way to
    // close it.
    import { t, tf } from "../../i18n/labels"
    import { messagePopup } from "../../messagePopup.svelte"

    // The cover hangs from the page itself, so it lies above everything, the header included.
    function portal(node: HTMLElement) {
        document.body.appendChild(node)
        return { destroy: () => node.remove() }
    }

    // Focus the button once the cover has moved under the page itself: moving an element takes its focus away.
    function focusOnMount(node: HTMLElement) {
        queueMicrotask(() => node.focus())
    }

    const text = $derived.by(() => {
        const message = messagePopup.current
        if (!message) {
            return ""
        }
        return message.vars ? tf(message.key, message.vars) : t(message.key)
    })
</script>

{#if messagePopup.current}
    <div class="msg-cover" role="presentation" use:portal>
        <div
            class="msg-box"
            role="alertdialog"
            aria-modal="true"
            aria-label={t("message.label")}
            aria-describedby="msg-text"
            data-testid="message-popup"
        >
            <svg class="msg-icon" viewBox="0 0 20 20" aria-hidden="true">
                <circle
                    cx="10"
                    cy="10"
                    r="8.6"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.5"
                />
                <circle cx="10" cy="6" r="1.15" fill="currentColor" />
                <path
                    d="M10 9.2v5.6"
                    stroke="currentColor"
                    stroke-width="1.8"
                    stroke-linecap="round"
                />
            </svg>
            <p class="msg-text" id="msg-text">{text}</p>
            <div class="msg-actions">
                <button
                    type="button"
                    class="lux-btn lux-btn--sm lux-btn--primary"
                    data-testid="message-popup-ok"
                    use:focusOnMount
                    onclick={messagePopup.close}
                >
                    {t("message.confirm")}
                </button>
            </div>
        </div>
    </div>
{/if}

<style>
    .msg-cover {
        position: fixed;
        inset: 0;
        z-index: var(--lux-z-drawer);
        display: grid;
        place-items: center;
        padding: var(--lux-space-4);
        background: color-mix(in srgb, var(--lux-bg) 45%, transparent);
    }
    .msg-box {
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: var(--lux-space-3);
        width: min(400px, 100%);
        padding: var(--lux-space-4);
        border: 1px solid
            color-mix(
                in srgb,
                var(--lux-warning-dialog-fg) 25%,
                var(--lux-warning-dialog-bg)
            );
        border-radius: var(--lux-radius-md);
        background: var(--lux-warning-dialog-bg);
        box-shadow: var(--lux-shadow-3);
        color: var(--lux-warning-dialog-fg);
    }
    .msg-icon {
        width: 22px;
        height: 22px;
        flex: none;
    }
    .msg-text {
        margin: 0;
        font-size: var(--lux-text-sm);
        line-height: 1.45;
        text-align: center;
        white-space: pre-line;
    }
    .msg-actions {
        align-self: stretch;
        display: flex;
        justify-content: flex-end;
    }
</style>
