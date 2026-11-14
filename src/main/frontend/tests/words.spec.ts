import { describe, expect, it } from 'vitest'
import { type Worded, worded } from '@/words.js'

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

describe('worded, across the spacing between differing words', () => {
  it('joins two differing words across the spacing between them into one mark', () => {
    const result: Worded | undefined = worded('Keep the quick brown fox here', 'Keep the slow red fox here')
    expect(result?.was).toStrictEqual([
      { text: 'Keep the ', changed: false },
      { text: 'quick brown', changed: true },
      { text: ' fox here', changed: false },
    ])
    expect(result?.now).toStrictEqual([
      { text: 'Keep the ', changed: false },
      { text: 'slow red', changed: true },
      { text: ' fox here', changed: false },
    ])
  })

  it('keeps the spacing at the end of a line apart from the differing word before it', () => {
    expect(worded('Keep this line old ', 'Keep this line new ')?.now).toStrictEqual([
      { text: 'Keep this line ', changed: false },
      { text: 'new', changed: true },
      { text: ' ', changed: false },
    ])
  })

  it('keeps a kept word between two differing words apart from both', () => {
    expect(worded('Set alpha to beta now', 'Set gamma to delta now')?.now).toStrictEqual([
      { text: 'Set ', changed: false },
      { text: 'gamma', changed: true },
      { text: ' to ', changed: false },
      { text: 'delta', changed: true },
      { text: ' now', changed: false },
    ])
  })
})
