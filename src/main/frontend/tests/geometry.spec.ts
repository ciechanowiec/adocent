import { describe, expect, it } from 'vitest'
import { type Extent, gapAt, isVisible, lineMiddle, spanOver, topmost } from '@/geometry.js'

const box = (top: number, bottom: number): Extent => ({ top, bottom, height: bottom - top })

const NONE: Extent = { top: 40, bottom: 40, height: 0 }

describe('isVisible', () => {
  it('tells a box with a height from one without', () => {
    expect(isVisible(box(0, 1))).toBe(true)
    expect(isVisible(NONE)).toBe(false)
    expect(isVisible(undefined)).toBe(false)
  })
})

describe('spanOver', () => {
  it('covers every visible box', () => {
    expect(spanOver([box(30, 50), undefined, NONE, box(10, 20)])).toStrictEqual({ top: 10, bottom: 50 })
  })

  it('covers nothing when no box shows anything', () => {
    expect(spanOver([NONE, undefined])).toBeUndefined()
    expect(spanOver([])).toBeUndefined()
  })
})

describe('gapAt', () => {
  it('cuts in the middle of the gap above the following block', () => {
    expect(gapAt(box(100, 120), box(60, 80), undefined)).toBe(90)
  })

  it('cuts a little above a following block that touches the one above it', () => {
    expect(gapAt(box(100, 120), box(60, 104), undefined)).toBe(94)
  })

  it('cuts a little above a following block with nothing above it', () => {
    expect(gapAt(box(100, 120), undefined, undefined)).toBe(94)
  })

  it('cuts below the ended block when nothing visible follows', () => {
    expect(gapAt(NONE, undefined, box(10, 30))).toBe(36)
    expect(gapAt(undefined, undefined, box(10, 30))).toBe(36)
  })

  it('cuts nowhere when no block shows anything', () => {
    expect(gapAt(undefined, undefined, NONE)).toBeUndefined()
    expect(gapAt(undefined, undefined, undefined)).toBeUndefined()
  })
})

describe('lineMiddle', () => {
  it('takes the middle of the first line of text', () => {
    expect(lineMiddle(box(10, 30), box(0, 100))).toBe(20)
  })

  it('takes the middle of a short block without a measured line', () => {
    expect(lineMiddle(undefined, box(50, 58))).toBe(54)
  })

  it('takes no more than a dot below the top of a tall block without a measured line', () => {
    expect(lineMiddle(undefined, box(50, 150))).toBe(60)
  })
})

describe('topmost', () => {
  it('finds the deepest block crossing the top of the screen', () => {
    expect(topmost([box(-100, 300), box(-20, 40), box(60, 90)])).toBe(1)
  })

  it('finds the first block below the top when none crosses it', () => {
    expect(topmost([box(-100, -50), NONE, box(20, 40)])).toBe(2)
  })

  it('passes over boxes without a height', () => {
    expect(topmost([box(-10, 40), { top: 0, bottom: 0, height: 0 }])).toBe(0)
  })

  it('finds no block when every block lies above the screen', () => {
    expect(topmost([box(-100, -50)])).toBe(-1)
    expect(topmost([])).toBe(-1)
  })

  it('counts a block reaching exactly to the top line as above the screen', () => {
    expect(topmost([box(-10, 1), box(5, 9)])).toBe(1)
  })
})
