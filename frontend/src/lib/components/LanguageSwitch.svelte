<script lang="ts">
  // A-16: the NL/EN language switch. It sits in the app header, so it is reachable from every screen
  // (results, filter, company, energy hub, map) without a route of its own.
  //
  // 27 JULY (Auke) — TWO CONTROLS INSTEAD OF THREE BUTTONS.
  //   · The language is now ONE toggle in the shape of the theme toggle: it shows the language you are
  //     IN ("NL" or "EN") and one click takes you to the other one. No check mark, no third button that
  //     is permanently dark. Same reason as the theme toggle: the header has to carry two logos, three
  //     choice lists and six buttons, and three language buttons were 158 px of that.
  //   · KEY keeps its own small toggle next to it, and it is now a REAL toggle: pressing it a second
  //     time returns you to the language you came from. That language is remembered (in localStorage,
  //     next to the language itself), so a reload while in KEY still knows the way back.
  //
  // WHY NOT COLOUR. The lead developer is colourblind, so no state here is carried by colour alone:
  //   · the language toggle carries its state as TEXT — the button literally reads NL or EN;
  //   · the KEY toggle keeps CustomButton's three non-colour cues (check mark, ring, bold type) plus
  //     `aria-pressed`, so "KEY is on" is readable as shape and as text.
  //
  // The switch is deliberately NOT translated: "NL", "EN" and "KEY" read the same in both languages, and a
  // language control that renames itself is the classic way to strand a user who cannot read the current
  // language. That matters doubly for KEY: in key-display mode every OTHER label on screen is a dotted row
  // name, so the switch is the one control that still says what it does. Its tooltips are bilingual for the
  // same reason, and they are literals on purpose — a tooltip pulled from the word list would turn into a
  // row name exactly when you need it most.
  import CustomButton from './CustomButton.svelte'
  import { langState, setLanguage, type Lang } from '../i18n/lang.svelte'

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

<div class="flex items-center gap-1" role="group" aria-label="Taal / Language" data-testid="lang-switch">
  <!-- Shaped like the theme toggle (same global .nd-theme-toggle class, so the two can never drift apart).
       The label IS the state, so aria-label spells out both halves: where you are, and where the click goes. -->
  <button type="button" class="nd-theme-toggle lang-toggle" onclick={switchLanguage}
          data-testid="lang-toggle" data-lang={base}
          title={`${ENDONYM[base]} → ${ENDONYM[other]}`}
          aria-label={`Taal / Language: ${ENDONYM[base]}. ${other.toUpperCase()} — ${ENDONYM[other]}`}>
    {base.toUpperCase()}
  </button>
  <CustomButton
    label="KEY"
    selected={keyOn}
    title={keyOn
      ? `Terug naar ${ENDONYM[remembered]} / back to ${ENDONYM[remembered]}`
      : 'Toon van elke tekst de rijnaam / show each text as its row name'}
    onclick={toggleKey}
  />
</div>

<style>
  /* Same box as the theme toggle, only wide enough for two capitals and with the digits-and-capitals
     spacing that keeps NL and EN the same width (so the header does not shift a pixel on a switch). */
  .lang-toggle {
    min-width: 34px;
    justify-content: center;
    font-weight: 700;
    letter-spacing: 0.04em;
    font-variant-numeric: tabular-nums;
  }
</style>
