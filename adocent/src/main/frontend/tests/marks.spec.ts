import { describe, expect, it } from 'vitest'
import { followingAfter, indexed, type Located, markAt, marksWithin } from '@/marks.js'
import type { Change } from '@/state.js'

const located: Located = indexed([
  { path: 'guide.adoc', line: 1 },
  { path: 'part.adoc', line: 3 },
  { path: 'guide.adoc', line: 10 },
  { path: 'guide.adoc', line: 5 },
  { path: 'guide.adoc', line: 5 },
  { path: 'part.adoc', line: 1 },
])

const run = (line: number, now: readonly string[], count: number = now.length): Change => ({
  path: 'guide.adoc',
  line,
  count,
  removed: 0,
  was: [],
  now,
})

// The block holding a run, which marksWithin gives after every block starting within the run.
const holderOf = (change: Change): number | undefined => marksWithin(located, change).at(-1)

describe('indexed', () => {
  it('sorts the marked blocks of each file by line, then by number', () => {
    expect(located.get('guide.adoc')).toStrictEqual([
      { line: 1, index: 0 },
      { line: 5, index: 3 },
      { line: 5, index: 4 },
      { line: 10, index: 2 },
    ])
    expect(located.get('part.adoc')).toStrictEqual([
      { line: 1, index: 5 },
      { line: 3, index: 1 },
    ])
  })

  it('holds nothing for a file the rendering lacks', () => {
    expect([...located.keys()]).toStrictEqual(['guide.adoc', 'part.adoc'])
    expect(indexed([]).size).toBe(0)
  })
})

describe('markAt', () => {
  it('finds the block holding a line', () => {
    expect(markAt(located, 'guide.adoc', 7)).toBe(4)
    expect(markAt(located, 'guide.adoc', 10)).toBe(2)
    expect(markAt(located, 'guide.adoc', 99)).toBe(2)
  })

  it('finds no block for a line before every block or in a file the rendering lacks', () => {
    expect(markAt(located, 'part.adoc', 0)).toBe(-1)
    expect(markAt(located, 'other.adoc', 4)).toBe(-1)
  })
})

describe('followingAfter', () => {
  it('finds the block after the one holding a line', () => {
    expect(followingAfter(located, 'guide.adoc', 1)).toStrictEqual({ line: 5, index: 3 })
    expect(followingAfter(located, 'guide.adoc', 0)).toStrictEqual({ line: 1, index: 0 })
  })

  it('finds nothing after the last block or in a file the rendering lacks', () => {
    expect(followingAfter(located, 'guide.adoc', 10)).toBeUndefined()
    expect(followingAfter(located, 'other.adoc', 0)).toBeUndefined()
  })
})

describe('marksWithin, by the block holding a run', () => {
  it('holds a run by the block of its first line of content', () => {
    expect(holderOf(run(4, ['', 'text']))).toBe(4)
  })

  it('holds a run of leading lines that names a title by the block after it', () => {
    expect(holderOf(run(2, ['', '.Title']))).toBe(3)
    expect(holderOf(run(2, ['[source]']))).toBe(3)
    expect(holderOf(run(2, ['ifdef::x[]']))).toBe(3)
  })

  it('holds a run of blank lines and comments by the block its first line falls in', () => {
    expect(holderOf(run(2, ['', '// note']))).toBe(0)
  })

  it('holds a run naming a title after the last block by the block its first line falls in', () => {
    expect(holderOf(run(12, ['.Title']))).toBe(2)
  })

  it('counts a run beyond the lines it carries as content', () => {
    expect(holderOf(run(6, [''], 3))).toBe(4)
  })
})

describe('marksWithin', () => {
  it('gives every block starting within a run and the block holding it', () => {
    expect(marksWithin(located, run(1, ['a', 'b', 'c', 'd', 'e']))).toStrictEqual([3, 4, 0])
  })

  it('gives the holder alone for a run within one block', () => {
    expect(marksWithin(located, run(6, ['a', 'b']))).toStrictEqual([4])
  })
})
