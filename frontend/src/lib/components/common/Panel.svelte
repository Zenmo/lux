<script lang="ts">
    // Styleguide-first: .lux-panel (surface + border + radius-lg + shadow-1). Layout via Tailwind utilities.
    // `info` and `actions` are optional snippets (Svelte 5) rendered in the header.
    import type { Snippet } from "svelte"
    let {
        title = "",
        pad = true,
        info,
        children,
        actions,
    }: {
        title?: string
        pad?: boolean
        info?: Snippet
        children?: Snippet
        actions?: Snippet
    } = $props()
</script>

<section class="lux-panel">
    {#if title || actions}
        <div class="lux-panel-head">
            <div class="flex items-center gap-2">
                <h3 class="lux-panel-title">{title}</h3>
                {#if info}{@render info()}{/if}
            </div>
            {#if actions}<div class="flex items-center gap-2">
                    {@render actions()}
                </div>{/if}
        </div>
    {/if}
    <div class={pad ? "p-4" : ""}>{@render children?.()}</div>
</section>
