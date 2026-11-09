import { describe, expect, it } from 'vitest'
import { type Drawn, drawnChanges, type Piece, titled, where } from '@/changes.js'
import type { Change } from '@/state.js'

const change = (path: string, line: number, count: number, removed: number = 0): Change => ({
  path,
  line,
  count,
  removed,
  was: [],
  now: [],
})

const stretch = (top: number, bottom: number, line: number): Piece => ({
  top,
  bottom,
  deleted: false,
  changes: [change('guide.adoc', line, 1)],
})

const cut = (top: number, line: number): Piece => ({
  top,
  bottom: top,
  deleted: true,
  changes: [change('guide.adoc', line, 0, 1)],
})

describe('drawnChanges', () => {
  it('merges stretches that touch and keeps those apart', () => {
    const drawn: readonly Drawn[] = drawnChanges([stretch(50, 60, 9), stretch(10, 30, 1), stretch(30, 40, 4)], [])
    expect(drawn).toStrictEqual([
      {
        top: 10,
        bottom: 40,
        deleted: false,
        changes: [change('guide.adoc', 1, 1), change('guide.adoc', 4, 1)],
        key: 'guide.adoc:1:1 guide.adoc:4:1',
      },
      { top: 50, bottom: 60, deleted: false, changes: [change('guide.adoc', 9, 1)], key: 'guide.adoc:9:1' },
    ])
  })

  it('merges cuts closer than a dot and orders them among the stretches', () => {
    const drawn: readonly Drawn[] = drawnChanges(
      [stretch(20, 25, 3)],
      [cut(100, 8), cut(5, 1), cut(109, 9), cut(119, 12)],
    )
    expect(
      drawn.map((mark: Drawn): readonly [number, boolean, string] => [mark.top, mark.deleted, mark.key]),
    ).toStrictEqual([
      [5, true, 'guide.adoc:1:0'],
      [20, false, 'guide.adoc:3:1'],
      [100, true, 'guide.adoc:8:0 guide.adoc:9:0'],
      [119, true, 'guide.adoc:12:0'],
    ])
  })

  it('draws nothing for no runs', () => {
    expect(drawnChanges([], [])).toStrictEqual([])
  })
})

describe('where', () => {
  it('names lines of the document by their numbers', () => {
    expect(where([change('guide.adoc', 4, 1), change('guide.adoc', 7, 3)], 'guide.adoc')).toBe(
      'line 4; lines 7\u{2013}9',
    )
  })

  it('names deleted lines by the line they followed', () => {
    expect(where([change('guide.adoc', 4, 0)], 'guide.adoc')).toBe('after line 4')
  })

  it('names lines of an included file by its path as well', () => {
    expect(where([change('guide.adoc', 2, 1), change('part.adoc', 5, 2)], 'guide.adoc')).toBe(
      'guide.adoc, line 2; part.adoc, lines 5\u{2013}6',
    )
    expect(where([change('guide.adoc', 2, 1)], undefined)).toBe('guide.adoc, line 2')
  })
})

describe('titled', () => {
  it('titles a cut as deleted lines', () => {
    expect(titled(cut(0, 1))).toBe('Deleted')
  })

  it('titles a stretch that removed nothing as added lines', () => {
    expect(titled(stretch(0, 1, 1))).toBe('Added')
  })

  it('titles a stretch that replaced lines as changed lines', () => {
    expect(titled({ ...stretch(0, 1, 1), changes: [change('guide.adoc', 1, 1, 1)] })).toBe('Changed')
  })
})
