<script lang="ts">
    // The demo's own glyph for its own Warmte tab — a radiator, where the library's heat icon is a flame.
    // A project's icon is a component on the same terms as the library's: it takes `size` in px, draws in
    // `currentColor` so the tab can recolour it when it is picked, and is aria-hidden because the button's
    // word already says what it is.
    let { size = 19 }: { size?: number } = $props()
</script>

<svg
    viewBox="0 0 24 24"
    width={size}
    height={size}
    fill="currentColor"
    aria-hidden="true"
>
    <path
        d="M5 4.75a1 1 0 0 1 2 0v10.5a1 1 0 0 1-2 0ZM8.75 4.75a1 1 0 0 1 2 0v10.5a1 1 0 0 1-2 0ZM12.5 4.75a1 1 0 0 1 2 0v10.5a1 1 0 0 1-2 0ZM16.25 4.75a1 1 0 0 1 2 0v10.5a1 1 0 0 1-2 0Z"
    />
    <path
        d="M3.5 17.5h16a1 1 0 0 1 0 2h-16a1 1 0 0 1 0-2ZM6.25 20.25a1 1 0 0 1 2 0v1.5a1 1 0 0 1-2 0ZM15 20.25a1 1 0 0 1 2 0v1.5a1 1 0 0 1-2 0Z"
    />
</svg>
