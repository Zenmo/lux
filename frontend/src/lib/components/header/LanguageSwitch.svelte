<script lang="ts">
  // The NL/EN language switch, in the header so it's reachable from every screen — and in the
  // Bedrijfsportaal's own top bar, which is a screen that covers the header.
  import { langState, setLanguage, type Lang } from '../../i18n/lang.svelte'

  /**
   * Draw the `#` toggle beside the language one. It shows the application's own names for the screen
   * elements instead of their words — a way of reading the app, not a language — so a bar that is only
   * meant to carry the language choice leaves it out.
   */
  let { showKey = true }: { showKey?: boolean } = $props()

  /** The two real languages. `key` is a display mode, not a language — see lib/i18n/lang.svelte.ts. */
  type Base = 'nl' | 'en'
  const isBase = (v: unknown): v is Base => v === 'nl' || v === 'en'

  /** Where KEY returns to. Own storage row, so lang.svelte.ts keeps owning `lux-lang` alone. */
  const PREV_KEY = 'lux-lang-prev'
  function readPrev(): Base {
    try { const s = localStorage.getItem(PREV_KEY); if (isBase(s)) return s } catch { /* ignore */ }
    return 'nl'
  }
  let remembered = $state<Base>(readPrev())
  function remember(l: Base) {
    remembered = l
    try { localStorage.setItem(PREV_KEY, l) } catch { /* ignore */ }
  }

  /** The language you are in — or, in KEY mode, the one you will drop back into. */
  const base = $derived<Base>(isBase(langState.current) ? langState.current : remembered)
  const other = $derived<Base>(base === 'nl' ? 'en' : 'nl')
  const keyOn = $derived(langState.current === 'key')

  const ENDONYM: Record<Base, string> = { nl: 'Nederlands', en: 'English' }

  /** One click = the other language. Leaves KEY mode, because you asked to read words again. */
  function switchLanguage() {
    remember(other)
    setLanguage(other as Lang)
  }
  /** KEY as a real toggle: on = remember where you were, off = go back there. */
  function toggleKey() {
    if (keyOn) { setLanguage(remembered as Lang); return }
    remember(base)
    setLanguage('key')
  }
</script>

<div class="flex items-center gap-2" role="group" aria-label="Taal / Language" data-testid="lang-switch">
  <!-- Shares the theme toggle's class, so the two can't drift apart visually. The label IS the state,
       so aria-label spells out both halves: where you are, and where the click goes. -->
  <button type="button" class="nd-theme-toggle lang-toggle cursor-pointer transition hover:bg-border/40 rounded-sm border" onclick={switchLanguage}
          data-testid="lang-toggle" data-lang={base}
          title={`${ENDONYM[base]} → ${ENDONYM[other]}`}
          aria-label={`Taal / Language: ${ENDONYM[base]}. ${other.toUpperCase()} — ${ENDONYM[other]}`}>
    {base.toUpperCase()}
  </button>
  <!-- The # toggle. Same box as the theme and language toggles; tooltip/aria-label are literal
       strings, not table lookups (see the header comment). -->
  {#if showKey}
  <button type="button" class="nd-theme-toggle key-toggle" onclick={toggleKey}
          data-testid="key-toggle" aria-pressed={keyOn}
          class:key-toggle--on={keyOn}
          title={keyOn
            ? `Terug naar ${ENDONYM[remembered]} / back to ${ENDONYM[remembered]}`
            : base === 'nl'
              ? 'Laat de applicatienamen van de schermelementen zien'
              : 'Show the application names of the screen elements'}
          aria-label={keyOn
            ? `Terug naar ${ENDONYM[remembered]} / back to ${ENDONYM[remembered]}`
            : base === 'nl'
              ? 'Laat de applicatienamen van de schermelementen zien'
              : 'Show the application names of the screen elements'}>
    #
  </button>
  {/if}
</div>

<style>
  /* ONE SQUARE, THREE TIMES: the language toggle, the # toggle and the theme toggle share one 29x29
     box. NL and EN are both two capitals; tabular-nums plus the fixed width keep the header from
     shifting when the language switches. */
  .lang-toggle,
  .key-toggle {
    width: 29px;
    height: 29px;
    padding: 0;
    justify-content: center;
    gap: 0;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
  }
  .lang-toggle { letter-spacing: 0.04em; }
  /* One character, so no tracking: a trailing letter-space would push the # off-centre in its square. */
  .key-toggle { letter-spacing: 0; font-size: var(--lux-text-sm); }

  .key-toggle--on {
    background: var(--lux-accent-fill);
    border-color: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    font-weight: 800;
  }
  .key-toggle--on:hover {
    background: var(--lux-accent-fill-hover);
    border-color: var(--lux-accent-fill-hover);
    color: var(--lux-on-accent);
  }
</style>