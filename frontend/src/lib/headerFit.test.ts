import { describe, expect, it } from 'vitest'
import { chooseHeaderVisibility, type HeaderFitState } from './headerFit'

const ALL_SHOWN = (n: number): HeaderFitState => ({
  showLogos: Array(n).fill(true),
  showZenmo: true,
  headerWrap: false,
})

describe('chooseHeaderVisibility', () => {
  it('shows everything when there is plenty of room', () => {
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [100], zenmoWidthWithGap: 100, bare: 500, avail: 1000, margin: 24 },
      ALL_SHOWN(1),
    )
    expect(next).toEqual({ showLogos: [true], showZenmo: true, headerWrap: false })
  })

  it('drops Zenmo before the project logo when space is tight', () => {
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [100], zenmoWidthWithGap: 100, bare: 500, avail: 650, margin: 24 },
      ALL_SHOWN(1),
    )
    expect(next.showLogos).toEqual([true])
    expect(next.showZenmo).toBe(false)
  })

  it('drops project logos last-index-first once Zenmo is already gone', () => {
    const current: HeaderFitState = { showLogos: [true, true], showZenmo: false, headerWrap: false }
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [100, 100], zenmoWidthWithGap: 100, bare: 500, avail: 650, margin: 24 },
      current,
    )
    expect(next.showLogos).toEqual([true, false])
    expect(next.showZenmo).toBe(false)
  })

  it('hides Zenmo unconditionally once there are more than 2 project logos, even with room to spare', () => {
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [50, 50, 50], zenmoWidthWithGap: 50, bare: 100, avail: 10000, margin: 24 },
      ALL_SHOWN(3),
    )
    expect(next.showLogos).toEqual([true, true, true])
    expect(next.showZenmo).toBe(false)
  })

  it('keeps a hidden item hidden until there is margin slack, not just at the bare fit threshold', () => {
    const hidden: HeaderFitState = { showLogos: [true], showZenmo: false, headerWrap: false }
    // avail: 700 is exactly bare + logoWidthWithGap + zenmoWidthWithGap — fits bare, not with margin on top.
    const stillHidden = chooseHeaderVisibility(
      { logoWidthWithGap: [100], zenmoWidthWithGap: 100, bare: 500, avail: 700, margin: 24 },
      hidden,
    )
    expect(stillHidden.showZenmo).toBe(false)

    const shownAgain = chooseHeaderVisibility(
      { logoWidthWithGap: [100], zenmoWidthWithGap: 100, bare: 500, avail: 724, margin: 24 },
      hidden,
    )
    expect(shownAgain.showZenmo).toBe(true)
  })

  it('falls back to wrapping only once nothing fits with every logo and Zenmo gone', () => {
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [100], zenmoWidthWithGap: 100, bare: 500, avail: 400, margin: 24 },
      ALL_SHOWN(1),
    )
    expect(next.showLogos).toEqual([false])
    expect(next.showZenmo).toBe(false)
    expect(next.headerWrap).toBe(true)
  })

  it('handles zero project logos — Zenmo alone decides', () => {
    const next = chooseHeaderVisibility(
      { logoWidthWithGap: [], zenmoWidthWithGap: 100, bare: 500, avail: 650, margin: 24 },
      ALL_SHOWN(0),
    )
    expect(next).toEqual({ showLogos: [], showZenmo: true, headerWrap: false })
  })
})
