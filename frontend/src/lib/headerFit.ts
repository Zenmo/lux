/**
 * The header's logo/Zenmo visibility decision — a pure function so it's testable with plain numbers
 * instead of only by resizing a browser.
 *
 * Priority highest-to-lowest: logos[0..N-1], then Zenmo — each shown only if every higher-priority item
 * is too. More than 2 project logos hides Zenmo unconditionally, to make room for them. `margin` is the
 * anti-flap slack a hidden item needs before it's shown again, so a resize doesn't flicker an item at
 * its exact fit boundary.
 */

export interface HeaderFitState {
  readonly showLogos: readonly boolean[]
  readonly showZenmo: boolean
  readonly headerWrap: boolean
}

export interface HeaderFitInput {
  /** Measured width plus the column gap it would add, per project logo — index 0 = highest priority. */
  readonly logoWidthWithGap: readonly number[]
  /** Measured width plus the column gap it would add, for the Zenmo mark. */
  readonly zenmoWidthWithGap: number
  /** Width already spoken for: padding, plus the never-dropped children and their gaps. */
  readonly bare: number
  /** The row's available width. */
  readonly avail: number
  /** Anti-flap slack: how much extra room a hidden item needs before it reappears. */
  readonly margin: number
}

export function chooseHeaderVisibility(input: HeaderFitInput, current: HeaderFitState): HeaderFitState {
  const { logoWidthWithGap, zenmoWidthWithGap, bare, avail, margin } = input

  let need = bare
  let higherShown = true
  const nextLogos: boolean[] = current.showLogos.slice()
  for (let i = 0; i < logoWidthWithGap.length; i++) {
    const cost = need + logoWidthWithGap[i]
    const fits: boolean = current.showLogos[i] ? cost <= avail : cost + margin <= avail
    const shown: boolean = higherShown && fits
    nextLogos[i] = shown
    if (shown) need = cost
    higherShown = shown
  }

  const zenmoNeed = need + zenmoWidthWithGap
  const zenmoFits = current.showZenmo ? zenmoNeed <= avail : zenmoNeed + margin <= avail
  const nextZenmo = higherShown && zenmoFits && logoWidthWithGap.length <= 2

  const nextWrap = current.headerWrap ? bare + margin > avail : bare > avail

  return { showLogos: nextLogos, showZenmo: nextZenmo, headerWrap: nextWrap }
}
