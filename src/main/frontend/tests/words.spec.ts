import { describe, expect, it } from 'vitest'
import { bridged, type Part, type Worded, worded } from '@/words.js'

describe('worded', () => {
  it('marks the word that differs between two lines and keeps the rest', () => {
    const result: Worded | undefined = worded('The quick fox jumps', 'The slow fox jumps')
    expect(result).toStrictEqual({
      was: [
        { text: 'The ', changed: false },
        { text: 'quick', changed: true },
        { text: ' fox jumps', changed: false },
      ],
      now: [
        { text: 'The ', changed: false },
        { text: 'slow', changed: true },
        { text: ' fox jumps', changed: false },
      ],
    })
  })

  it('marks words that only one line holds', () => {
    const result: Worded | undefined = worded('Keep this line', 'Keep all of this line')
    expect(result?.was).toStrictEqual([{ text: 'Keep this line', changed: false }])
    expect(result?.now).toStrictEqual([
      { text: 'Keep ', changed: false },
      { text: 'all of ', changed: true },
      { text: 'this line', changed: false },
    ])
  })

  it('marks words removed at the end of a line', () => {
    const result: Worded | undefined = worded('Keep this line whole', 'Keep this line')
    expect(result?.was).toStrictEqual([
      { text: 'Keep this line', changed: false },
      { text: ' whole', changed: true },
    ])
    expect(result?.now).toStrictEqual([{ text: 'Keep this line', changed: false }])
  })

  it('splits words, spacing and punctuation of any script', () => {
    const result: Worded | undefined = worded('Zażółć gęślą, jaźń.', 'Zażółć gęślą; jaźń.')
    expect(result?.now).toStrictEqual([
      { text: 'Zażółć gęślą', changed: false },
      { text: ';', changed: true },
      { text: ' jaźń.', changed: false },
    ])
  })

  it('gives nothing for lines that keep too little in common', () => {
    expect(worded('alpha beta gamma', 'one two three')).toBeUndefined()
  })

  it('gives nothing when either line is empty', () => {
    expect(worded('', 'text')).toBeUndefined()
    expect(worded('text', '')).toBeUndefined()
  })

  it('gives nothing for lines too long to compare at once', () => {
    const long: string = 'word '.repeat(300)
    expect(worded(long, `${long}more`)).toBeUndefined()
  })

  it('compares lines just short enough to compare at once', () => {
    const line: string = Array.from({ length: 500 }, () => 'a').join('')
    expect(worded(line, line)).toStrictEqual({
      was: [{ text: line, changed: false }],
      now: [{ text: line, changed: false }],
    })
  })
})

describe('bridged', () => {
  it('joins two differing parts across the spacing between them', () => {
    const parts: readonly Part[] = [
      { text: 'a', changed: true },
      { text: ' ', changed: false },
      { text: 'b', changed: true },
      { text: ' rest', changed: false },
    ]
    expect(bridged(parts)).toStrictEqual([
      { text: 'a b', changed: true },
      { text: ' rest', changed: false },
    ])
  })

  it('keeps spacing that a kept part follows', () => {
    const parts: readonly Part[] = [
      { text: 'a', changed: true },
      { text: ' ', changed: false },
      { text: 'b', changed: false },
    ]
    expect(bridged(parts)).toStrictEqual(parts)
  })

  it('keeps spacing at the end of a line', () => {
    const parts: readonly Part[] = [
      { text: 'a', changed: true },
      { text: ' ', changed: false },
    ]
    expect(bridged(parts)).toStrictEqual(parts)
  })

  it('keeps a kept word between two differing parts', () => {
    const parts: readonly Part[] = [
      { text: 'a', changed: true },
      { text: 'kept', changed: false },
      { text: 'b', changed: true },
    ]
    expect(bridged(parts)).toStrictEqual(parts)
  })

  it('gives nothing for no parts', () => {
    expect(bridged([])).toStrictEqual([])
  })
})
