import { describe, expect, it } from 'vitest'
import { comparedText, lastPassing, occurrences, ranked } from '@/order.js'

describe('comparedText', () => {
  it('orders texts by their code units', () => {
    expect(comparedText('a', 'b')).toBe(-1)
    expect(comparedText('b', 'a')).toBe(1)
    expect(comparedText('B', 'a')).toBe(-1)
    expect(comparedText('same', 'same')).toBe(0)
  })
})

describe('lastPassing', () => {
  it('finds the last position of a passing prefix', () => {
    expect(lastPassing([1, 3, 5, 7, 9], (value: number): boolean => value <= 5)).toBe(2)
  })

  it('finds the last position when every value passes', () => {
    expect(lastPassing([1, 2, 3, 4], (): boolean => true)).toBe(3)
  })

  it('gives -1 when no value passes or the list is empty', () => {
    expect(lastPassing([1, 2, 3, 4], (): boolean => false)).toBe(-1)
    expect(lastPassing([], (): boolean => true)).toBe(-1)
  })
})

describe('occurrences', () => {
  it('counts a text in a sorted list', () => {
    const sorted: readonly string[] = ['a', 'b', 'b', 'b', 'c']
    expect(occurrences(sorted, 'b')).toBe(3)
    expect(occurrences(sorted, 'a')).toBe(1)
    expect(occurrences(sorted, 'c')).toBe(1)
  })

  it('counts nothing for a text the list lacks', () => {
    expect(occurrences(['a', 'c'], 'b')).toBe(0)
    expect(occurrences([], 'b')).toBe(0)
  })
})

describe('ranked', () => {
  it('numbers each text by the times it occurred before it', () => {
    expect(ranked(['x', 'y', 'x', 'x', 'y', 'z'])).toStrictEqual([0, 0, 1, 2, 1, 0])
  })

  it('numbers nothing in an empty list', () => {
    expect(ranked([])).toStrictEqual([])
  })
})
