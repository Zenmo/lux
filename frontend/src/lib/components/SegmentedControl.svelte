<script>
  /**
   * THE choice list — one control for every "pick exactly one of these" in the app.
   *
   * Auke, 26 Jul: the header's switchers (Bedrijventerrein|Woonwijk, 2D|3D|3D+, kaart|PDOK|luchtfoto) are
   * the shape he wants everywhere — a connected box of square choices, not a scatter of loose pills and not
   * a chain of ring-and-dot radios. This component IS that shape; both of those older patterns are replaced
   * by it. Anything that is genuinely independent on/off (a checkbox) stays a checkbox and does NOT come here.
   *
   * Selection never rides on hue alone (standing rule — Auke is colourblind). The chosen segment carries
   * FOUR cues at once:
   *   1. a filled background (the one cue that is colour),
   *   2. a much bigger luminance step than its neighbours, so it survives a greyscale print,
   *   3. weight 800 against 600,
   *   4. shape — it lifts out of the strip as a card (shadow + its own border), the white cut-out look
   *      the results tab band already used.
   *
   * API kept backwards-compatible with the header's three uses in App.svelte:
   *   <SegmentedControl options={[{value,label}]} bind:value ariaLabel="…" />
   *
   * Extensions (this file is the primitive; everything else consumes it):
   *   - options[].notBuilt  — the original AnyLogic app offers the choice and this app does not yet.
   *                           The segment STAYS CLICKABLE (picking it opens the option-B panel, Auke 26 Jul)
   *                           and carries the dashed "nog niet gebouwd" chip inside itself.
   *   - options[].disabled  — the engine genuinely cannot serve it: not clickable, label still readable,
   *                           marked with a lock glyph and a hatched fill (never by colour alone). Set
   *                           `notBuilt` as well when it should ALSO carry the chip.
   *   - options[].icon      — an optional small glyph left of the label (shapes copied from the original).
   *   - options[].hideLabel — the glyph stands alone and the label becomes screen-reader-only. Auke asked
   *                           for this on 27 Jul for the area choice ("replace bedrijventerrein and woonwijk
   *                           with a logo showing resp. a factory and a home", text on mouse-over). Pass
   *                           `title` as well: that is where the mouse user reads the word.
   *   - layout="wrap"       — same strip, allowed to run onto a second line (5+ options).
   *   - layout="column"     — vertical variant for long lists; segments go full width, label left-aligned.
   *   - after               — a snippet rendered per option NEXT TO the segment, inside the box. This is
   *                           how the scenario list keeps its ⓘ button reachable per row.
   *   - onselect            — for call sites that own their state and only want the click; when it is
   *                           given, `value` is read-only and never written.
   */

  /**
   * @typedef {object} SegOption
   * @property {any}     value      what `value` is compared against (a string, or a slot index)
   * @property {string}  label
   * @property {boolean} [disabled] the engine cannot serve it — not clickable
   * @property {boolean} [notBuilt] the original has it, this app does not yet — still clickable
   * @property {string}  [icon]     glyph name, see the `glyph` snippet below
   * @property {boolean} [hideLabel] the icon IS the segment: the label moves into a screen-reader-only
   *                                 span and (through `title`) into the tooltip — never thrown away
   * @property {string}  [title]
   * @property {string}  [testid]
   */

  import { t } from '../i18n/labels'

  /**
   * @type {{
   *   options?: SegOption[],
   *   value?: any,
   *   ariaLabel?: string,
   *   as?: 'tabs' | 'radio' | 'multi',
   *   layout?: 'row' | 'wrap' | 'column',
   *   size?: 'md' | 'sm',
   *   controls?: string,
   *   idPrefix?: string,
   *   onselect?: (value: any) => void,
   *   disabled?: boolean,
   *   testid?: string,
   *   describedby?: string,
   *   after?: import('svelte').Snippet<[SegOption]>,
   * }}
   */
  let {
    /** [{ value, label, disabled?, notBuilt?, icon?, title?, testid? }] */
    options = [],
    value = $bindable(),
    ariaLabel = '',
    /**
     * 'tabs'  → role=tablist/tab   (+aria-selected)
     * 'radio' → role=radiogroup/radio (+aria-checked)
     * 'multi' → role=group of toggles (+aria-pressed); `value` is then the ARRAY of chosen values and
     *           `onselect` fires with the one that was hit, for the call site to toggle. Same box, same
     *           cues — used where several answers may be on at once (the neighbourhood picker).
     */
    as = 'tabs',
    /** 'row' (default) · 'wrap' (may run onto a second line) · 'column' (vertical, full-width segments) */
    layout = 'row',
    /** 'md' (default) · 'sm' (dense rows: the overflow group, in-card sub-choices) */
    size = 'md',
    /** id of the panel the segments drive, for role=tabs */
    controls = undefined,
    /** segment ids become `${idPrefix}${value}` — needed where a tabpanel points back with aria-labelledby */
    idPrefix = undefined,
    /** called with the picked value; when given, `value` is treated as read-only */
    onselect = undefined,
    /** the WHOLE strip is inert (e.g. the portal's compare header). Per-option `disabled` is the other case. */
    disabled = false,
    /** data-testid on the container */
    testid = undefined,
    /** id of an element that describes the whole group — e.g. the `gewijzigd` mark on the Scenario heading,
        so entering the choice list reads the state of the group and not only its name (A-47). */
    describedby = undefined,
    /** snippet(option) rendered beside each segment, inside the box (e.g. an ⓘ button) */
    after = undefined,
  } = $props()

  const tabs = $derived(as === 'tabs')
  const multi = $derived(as === 'multi')
  const isOn = (v) => (Array.isArray(value) ? value.includes(v) : value === v)

  function pick(opt) {
    if (opt.disabled) return
    if (onselect) onselect(opt.value)
    else value = opt.value
  }

  /** Roving focus, same keys as lib/tablist.ts but working for role=radio too, so this file stays self-contained. */
  function roving(node) {
    // A multi-select group is NOT a roving set: every toggle stays in the Tab order, as toggles should be.
    if (node.dataset.multi === 'true') return { destroy() {} }
    const items = () => Array.from(node.querySelectorAll('[role="tab"],[role="radio"]'))
    const chosen = (el) => el.getAttribute('aria-selected') === 'true' || el.getAttribute('aria-checked') === 'true'
    function applyTabindex() {
      const list = items()
      let sel = list.findIndex(chosen)
      if (sel < 0) sel = 0
      list.forEach((el, i) => { el.tabIndex = i === sel ? 0 : -1 })
    }
    function onKeydown(e) {
      const list = items()
      const i = list.indexOf(document.activeElement)
      if (i < 0) return
      let ni = i
      switch (e.key) {
        case 'ArrowRight': case 'ArrowDown': ni = (i + 1) % list.length; break
        case 'ArrowLeft': case 'ArrowUp': ni = (i - 1 + list.length) % list.length; break
        case 'Home': ni = 0; break
        case 'End': ni = list.length - 1; break
        default: return
      }
      e.preventDefault()
      list[ni].focus()
      list[ni].click() // automatic activation — the segment's own onclick sets the state
    }
    node.addEventListener('keydown', onKeydown)
    applyTabindex()
    const mo = new MutationObserver(applyTabindex)
    mo.observe(node, { attributes: true, subtree: true, attributeFilter: ['aria-selected', 'aria-checked'] })
    return {
      destroy() { node.removeEventListener('keydown', onKeydown); mo.disconnect() },
    }
  }
</script>

<!-- The glyph set. Deliberately SHORT: the original AnyLogic app puts no icons on its radios or its sub-tab
     pills (measured across the main screen and the portal, screenshots-anylogic\), so shipping a pile of
     shapes "in case" would add icons the original does not have. The set grows one shape at a time, and
     only when someone asked for that shape:
       · lock    — not the original's; this app's own honesty mark for a choice the engine refuses,
                   already in use before this component owned it;
       · factory — the business park, asked for by Auke on 27 Jul ("a logo showing a factory");
       · home    — the residential area, same ask ("and a home").
     All three share one drawing language: 24x24 box, no fill, currentColor stroke at 2, so they inherit
     the segment's ink and change with the chosen/unchosen state without a rule of their own. -->
{#snippet glyph(name)}
  {#if name === 'lock'}
    <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
  {:else if name === 'factory'}
    <!-- Chimney on the left, sawtooth shed roof to the right of it, standing on the ground line. -->
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M2 21h20"/><path d="M5 21V6h3v6"/><path d="M8 21V12l5 3v-3l5 3v6"/></svg>
  {:else if name === 'home'}
    <!-- Roof, two walls, a door — the plainest house that still reads as one at 14 px. -->
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/><path d="M10 21v-6h4v6"/></svg>
  {/if}
{/snippet}

<div
  class="seg seg--{layout} seg--{size}"
  class:seg--off={disabled}
  role={multi ? 'group' : tabs ? 'tablist' : 'radiogroup'}
  aria-label={ariaLabel}
  aria-describedby={describedby}
  data-testid={testid}
  data-multi={multi ? 'true' : undefined}
  use:roving>
  {#each options as opt (opt.value)}
    {@const on = isOn(opt.value)}
    {@const item = after ? 'seg__row' : ''}
    <div class={item || undefined} role="presentation">
      <button
        type="button"
        role={multi ? undefined : tabs ? 'tab' : 'radio'}
        id={idPrefix ? `${idPrefix}${opt.value}` : undefined}
        aria-selected={tabs && !multi ? on : undefined}
        aria-checked={!tabs && !multi ? on : undefined}
        aria-pressed={multi ? on : undefined}
        aria-controls={tabs && !multi ? controls : undefined}
        disabled={opt.disabled || disabled || undefined}
        title={opt.title}
        data-testid={opt.testid}
        data-value={opt.value}
        class="seg__btn"
        class:is-active={on}
        class:seg__btn--off={opt.disabled}
        onclick={() => pick(opt)}>
        {#if opt.disabled}<span class="seg__glyph" aria-hidden="true">{@render glyph('lock')}</span>
        {:else if opt.icon}<span class="seg__glyph" aria-hidden="true">{@render glyph(opt.icon)}</span>{/if}
        <!-- hideLabel: the word leaves the strip but not the button — it stays here for the screen reader
             and it is on the button as `title` for the mouse. Never a naked icon. -->
        {#if opt.hideLabel}<span class="sr-only">{opt.label}</span>
        {:else}<span class="seg__label">{opt.label}</span>{/if}
        {#if opt.notBuilt}<span class="seg__todo">{t('seg.notBuilt')}</span>{/if}
      </button>
      {#if after}{@render after(opt)}{/if}
    </div>
  {/each}
</div>

<style>
  /* Geometry. These are the .lux-seg values of lux-components.css (§5 of the styleguide), moved in here
     ON PURPOSE: the global `.lux-seg button {…}` rule would also hit the ⓘ button a call site passes
     through the `after` snippet, which is not a segment. Owning the box locally keeps that from leaking.
     The header's three strips are unchanged by the move — every value below is the value they already had,
     apart from the card shadow the chosen segment now carries (that is the point of the exercise). */
  .seg {
    display: inline-flex;
    align-items: center;
    vertical-align: middle;
    padding: 3px;
    gap: 2px;
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    flex-wrap: nowrap;
  }
  .seg--wrap { flex-wrap: wrap; }
  .seg--column { display: flex; flex-direction: column; align-items: stretch; width: 100%; }
  .seg--column > :global(*) { width: 100%; }

  /* A per-option row exists only when a call site passes the `after` snippet (the scenario list's ⓘ). */
  .seg__row { display: flex; align-items: center; gap: var(--lux-space-1); }
  .seg__row .seg__btn { flex: 1 1 auto; min-width: 0; }

  .seg__btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: var(--lux-space-1_5);
    font: 600 var(--lux-text-sm)/1.15 var(--lux-font-body);
    padding: 6px 12px;
    border: 0;
    border-radius: 4px;
    background: transparent;
    color: var(--lux-text-muted);
    cursor: pointer;
    text-align: center;
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .seg--sm .seg__btn { font-size: var(--lux-text-xs); padding: 4px 9px; }
  .seg--column .seg__btn { justify-content: flex-start; text-align: left; }
  .seg__label { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .seg--wrap .seg__label, .seg--column .seg__label { white-space: normal; }
  .seg__glyph { flex: none; display: inline-flex; }

  .seg__btn:hover:not(.is-active):not(:disabled) { background: var(--lux-surface); color: var(--lux-text); }
  .seg__btn:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }

  /* The chosen segment: fill + luminance step + weight 800 + a card lifted out of the strip.
     Four cues, one of which is colour — never colour alone. */
  .seg__btn.is-active {
    background: var(--lux-accent-fill);
    color: var(--lux-on-accent);
    font-weight: 800;
    box-shadow: 0 1px 2px rgba(0, 0, 0, 0.28);
  }

  /* The whole strip inert (the portal's compare header): dimmed and not clickable, but NOT re-marked
     per option — the panel body says in words what it is. */
  .seg--off { opacity: 0.75; }
  .seg--off .seg__btn { cursor: not-allowed; }

  /* An option the engine cannot serve: readable, not clickable, and it says why in words + a lock. */
  .seg__btn--off {
    cursor: not-allowed;
    color: var(--lux-text-faint);
    background: repeating-linear-gradient(
      -45deg, transparent, transparent 4px, var(--lux-border) 4px, var(--lux-border) 5px);
  }

  /* Option B (Auke, 26 Jul): a choice the original has and this app has not yet says so ON the segment,
     in words. Dashed outline + the sentence carry it; colour carries nothing here. */
  .seg__todo {
    flex: none;
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.1;
    color: currentColor;
    opacity: 0.85;
    border: 1px dashed currentColor;
    border-radius: var(--lux-radius-sm);
    padding: 1px 5px;
  }
</style>
