import { describe, expect, it } from 'vitest'
import {
  type Extent,
  gapAt,
  lineMiddle,
  onRuler,
  overlaidSizes,
  shownBand,
  spanOver,
  topmost,
  wordScroll,
} from '@/geometry.js'

const box = (top: number, bottom: number): Extent => ({ top, bottom, height: bottom - top })

const NONE: Extent = { top: 40, bottom: 40, height: 0 }

describe('spanOver', () => {
  it('covers every visible box', () => {
    expect(spanOver([box(30, 50), undefined, NONE, box(10, 20)])).toStrictEqual({ top: 10, bottom: 50 })
  })

  it('covers nothing when no box shows anything', () => {
    expect(spanOver([NONE, undefined])).toBeUndefined()
    expect(spanOver([])).toBeUndefined()
  })
})

describe('onRuler', () => {
  it('scales a point of the document to the height of the screen', () => {
    expect(onRuler(500, 800, 4000)).toBe(100)
    expect(onRuler(0, 800, 4000)).toBe(0)
    expect(onRuler(4000, 800, 4000)).toBe(800)
  })
})

describe('shownBand', () => {
  it('covers the part of the document on the screen, on the scale of the ruler', () => {
    expect(shownBand(2000, 800, 8000, 3)).toStrictEqual({ top: 200, bottom: 280 })
  })

  it('keeps the band of a long document at its least length', () => {
    expect(shownBand(400_000, 800, 800_000, 3)).toStrictEqual({ top: 400, bottom: 403 })
  })

  it('keeps the band whole on the ruler at the end of a long document', () => {
    expect(shownBand(799_200, 800, 800_000, 3)).toStrictEqual({ top: 797, bottom: 800 })
  })

  it('covers the whole ruler for a document no taller than the screen', () => {
    expect(shownBand(0, 800, 600, 3)).toStrictEqual({ top: 0, bottom: 800 })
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

describe('wordScroll', () => {
  it('scrolls a word below the lines shown a third of the way down', () => {
    expect(wordScroll({ top: 100, bottom: 400 }, { top: 900, bottom: 920 }, 300)).toBe(700)
  })

  it('scrolls a word that the bottom of the lines cuts', () => {
    expect(wordScroll({ top: 100, bottom: 400 }, { top: 390, bottom: 410 }, 300)).toBe(190)
  })

  it('leaves the lines at their top when the word shows there whole', () => {
    expect(wordScroll({ top: 100, bottom: 400 }, { top: 120, bottom: 140 }, 300)).toBeUndefined()
    expect(wordScroll({ top: 100, bottom: 400 }, { top: 380, bottom: 400 }, 300)).toBeUndefined()
  })
})

describe('overlaidSizes', () => {
  it('gives two images of one size the whole area', () => {
    expect(overlaidSizes({ width: 400, height: 200 }, { width: 400, height: 200 })).toStrictEqual({
      ratio: 2,
      was: 1,
      now: 1,
    })
  })

  it('keeps one scale for images of different sizes, in an area holding both', () => {
    expect(overlaidSizes({ width: 200, height: 400 }, { width: 800, height: 100 })).toStrictEqual({
      ratio: 2,
      was: 0.25,
      now: 1,
    })
  })

  it('gives nothing while a size is not known', () => {
    expect(overlaidSizes({ width: 0, height: 0 }, { width: 800, height: 100 })).toBeUndefined()
    expect(overlaidSizes({ width: 800, height: 100 }, { width: 10, height: 0 })).toBeUndefined()
  })
})
