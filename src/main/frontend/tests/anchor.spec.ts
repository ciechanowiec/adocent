import { describe, expect, it } from 'vitest'
import { type Anchor, anchorOf } from '@/anchor.js'

interface Block {
  readonly signature: string
}

const entry = (signature: string): Block => ({ signature })

describe('anchorOf', () => {
  it('keeps the block at the top of the screen in place', () => {
    const previous: readonly Block[] = [entry('a'), entry('b'), entry('c')]
    const next: readonly Block[] = [entry('a'), entry('c'), entry('b')]
    const anchor: Anchor<Block> | undefined = anchorOf(previous, next, 1)
    expect(anchor?.entry).toBe(previous[1])
    expect(anchor?.match).toBe(next[2])
  })

  it('falls back to the nearest block above whose text the new rendering still holds', () => {
    const previous: readonly Block[] = [entry('a'), entry('b'), entry('gone')]
    const next: readonly Block[] = [entry('a'), entry('b')]
    expect(anchorOf(previous, next, 2)?.match).toBe(next[1])
  })

  it('matches the same occurrence of a repeated text, or the last one there is', () => {
    const previous: readonly Block[] = [entry('x'), entry('y'), entry('x'), entry('x')]
    const next: readonly Block[] = [entry('x'), entry('x')]
    expect(anchorOf(previous, next, 2)?.match).toBe(next[1])
    expect(anchorOf(previous, next, 3)?.match).toBe(next[1])
    expect(anchorOf(previous, next, 0)?.match).toBe(next[0])
  })

  it('keeps nothing in place without a block at the top or a counterpart above it', () => {
    expect(anchorOf([entry('a')], [entry('a')], -1)).toBeUndefined()
    expect(anchorOf([entry('a')], [entry('b')], 0)).toBeUndefined()
  })
})
