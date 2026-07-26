<script>
  import { themeState, toggleTheme } from '../theme.svelte.js'
  import { t } from '../i18n/labels'
</script>

<button class="nd-theme-toggle" onclick={toggleTheme}
        aria-label={t(themeState.current === 'dark' ? 'theme.toLight' : 'theme.toDark')}>
  {#if themeState.current === 'dark'}
    <!-- moon -->
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />
    </svg>
    Donker
  {:else}
    <!-- sun -->
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
    </svg>
    Licht
  {/if}
</button>
