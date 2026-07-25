<script lang="ts">
  // A-16: the NL/EN language switch. It sits in the app header, so it is reachable from every screen
  // (results, filter, company, energy hub, map) without a route of its own.
  //
  // Built on the existing CustomButton primitive rather than a new pattern, for one reason that matters here:
  // CustomButton's selected state is NEVER COLOR ALONE (its own §2). The active language gets a check mark,
  // a 2px ring and bold type on top of the accent fill; the inactive one keeps the plain outline and muted
  // type. The lead developer is colourblind, so this is the rule, not a nicety (WCAG 1.4.1, PR #17 precedent).
  //
  // The switch is deliberately NOT translated: "NL", "EN" and "KEY" read the same in both languages, and a
  // language control that renames itself is the classic way to strand a user who cannot read the current
  // language. That matters doubly for the third position: in key-display mode every OTHER label on screen is a
  // dotted row name, so the switch is the one control that still says what it does.
  import CustomButton from './CustomButton.svelte'
  import { LANGS, langState, setLanguage, type Lang } from '../i18n/lang.svelte'

  /**
   * Endonyms — each language names itself, so the tooltip is readable whichever language is active.
   * `key` is the third position (A-19-C): not a language but a display mode that shows every text's row name
   * in the word list. Its button reads the literal word KEY — `code.toUpperCase()` already renders it — so the
   * position is told apart by TEXT, never by colour. Its tooltip is bilingual for the same reason as above.
   */
  const NAMES: Record<Lang, string> = {
    nl: 'Nederlands',
    en: 'English',
    key: 'Toon van elke tekst de rijnaam / show each text as its row name',
  }
</script>

<div class="flex items-center gap-1" role="group" aria-label="Taal / Language" data-testid="lang-switch">
  {#each LANGS as code (code)}
    <CustomButton
      label={code.toUpperCase()}
      title={NAMES[code]}
      selected={langState.current === code}
      onclick={() => setLanguage(code)}
    />
  {/each}
</div>
