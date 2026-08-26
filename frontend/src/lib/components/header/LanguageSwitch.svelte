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
  // LATER THE SAME DAY (Auke, 27 Jul) — THREE IDENTICAL SQUARES.
  //   · "KEY" as a word was three letters wide and read as a fourth language. It is now the single
  //     character #, on a button with exactly the theme toggle's geometry (29x29, padding 0, centred).
  //     The sentence that says what it does moved into the tooltip and the aria-label, in full.
  //   · The language toggle got the same 29x29 box (it was min-width 34 px). So language, # and the
  //     sun/moon are now three identical rectangles side by side, with equal air between them —
  //     App.svelte wraps the pair and the theme toggle in one gap-1 row for that.
  //
  // WHY NOT COLOUR. The lead developer is colourblind, so no state here is carried by colour alone:
  //   · the language toggle carries its state as TEXT — the button literally reads NL or EN;
  //   · the # toggle carries THREE cues at once: `aria-pressed` for the screen reader, font-weight 800
  //     against 700 for the eye, and the accent fill with --lux-on-accent ink for contrast. The fill is
  //     the only one of the three that is colour, so switching it off would still leave the state
  //     readable — which is the test.
  //
  // The switch is deliberately NOT translated: "NL", "EN" and "#" read the same in both languages, and a
  // language control that renames itself is the classic way to strand a user who cannot read the current
  // language. That matters doubly for #: in key-display mode every OTHER label on screen is a dotted row
  // name, so the switch is the one control that still says what it does. Its tooltips are bilingual for the
  // same reason, and they are literals on purpose — a tooltip pulled from the word list would turn into a
  // row name exactly when you need it most. Auke dictated the Dutch off-state sentence verbatim.
  import { langState, setLanguage, type Lang } from '../../i18n/lang.svelte'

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
  <!-- The # toggle. Same box as the theme toggle and the language toggle; the explanation lives in the
       tooltip and the aria-label, which are LITERALS (see the header comment: in key mode the word list
       would hand back a row name here). Off-state Dutch sentence is Auke's own wording. -->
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
</div>

<style>
  /* ONE SQUARE, THREE TIMES (Auke, 27 Jul): the language toggle, the # toggle and the theme toggle are the
     same 29x29 box. The numbers are ThemeToggle's `.nd-theme-toggle--icon` numbers, repeated here rather
     than shared, because that class also zeroes the icon gap — these two hold text, not an svg.
     NL and EN are both two capitals, and tabular-nums plus the fixed width keep the header from shifting
     a single pixel when you switch. */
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

  /* Pressed = THREE cues, only one of which is colour (standing rule: the lead developer is colourblind):
     `aria-pressed="true"` for the screen reader, weight 800 against 700 for the eye, and the accent fill
     with --lux-on-accent ink — the pair lux-tokens.css measured at 4.86:1 — as the third. Drop the colour
     and the state is still readable, which is the point. */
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
