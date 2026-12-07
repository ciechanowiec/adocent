import { describe, expect, it } from 'vitest'
import { type Drawn, drawnChanges, fileName, type Piece, titled, where } from '@/changes.js'
import type { Change, PictureChange } from '@/state.js'

const change = (path: string, line: number, count: number, removed: number = 0): Change => ({
  path,
  line,
  count,
  removed,
  was: [],
  now: [],
})

const picture = (path: string, isAdded: boolean = false): PictureChange => ({
  path,
  now: `/${path}?update=1`,
  was: isAdded ? undefined : '/_adocent/committed/0123',
  added: isAdded,
  uses: [{ path: 'guide.adoc', line: 3 }],
})

const runs = (...changes: readonly Change[]): Piece => ({ top: 0, bottom: 1, deleted: false, changes, pictures: [] })

const stretch = (top: number, bottom: number, line: number): Piece => ({
  top,
  bottom,
  deleted: false,
  changes: [change('guide.adoc', line, 1)],
  pictures: [],
})

const shown = (top: number, bottom: number, image: PictureChange, at: number = 0): Piece => ({
  top,
  bottom,
  deleted: false,
  changes: [],
  pictures: [{ picture: image, at }],
})

const cut = (top: number, line: number): Piece => ({
  top,
  bottom: top,
  deleted: true,
  changes: [change('guide.adoc', line, 0, 1)],
  pictures: [],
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
        pictures: [],
        key: 'guide.adoc:1:1 guide.adoc:4:1',
      },
      {
        top: 50,
        bottom: 60,
        deleted: false,
        changes: [change('guide.adoc', 9, 1)],
        pictures: [],
        key: 'guide.adoc:9:1',
      },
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

  it('merges a changed image with the changed lines it touches', () => {
    const image: PictureChange = picture('images/plan.png')
    const drawn: readonly Drawn[] = drawnChanges([shown(30, 80, image), stretch(10, 30, 2)], [])
    expect(drawn).toStrictEqual([
      {
        top: 10,
        bottom: 80,
        deleted: false,
        changes: [change('guide.adoc', 2, 1)],
        pictures: [{ picture: image, at: 0 }],
        key: 'guide.adoc:2:1 picture:images/plan.png:0',
      },
    ])
  })

  it('keys each place an image is shown apart from the others', () => {
    const image: PictureChange = picture('images/plan.png')
    expect(
      drawnChanges([shown(200, 260, image, 1), shown(10, 60, image, 0)], []).map((mark: Drawn): string => mark.key),
    ).toStrictEqual(['picture:images/plan.png:0', 'picture:images/plan.png:1'])
  })

  it('draws nothing for no runs', () => {
    expect(drawnChanges([], [])).toStrictEqual([])
  })
})

describe('where', () => {
  it('names lines of the document by their numbers', () => {
    expect(where(runs(change('guide.adoc', 4, 1), change('guide.adoc', 7, 3)), 'guide.adoc')).toBe(
      'line 4; lines 7\u{2013}9',
    )
  })

  it('names deleted lines by the line they followed', () => {
    expect(where(runs(change('guide.adoc', 4, 0)), 'guide.adoc')).toBe('after line 4')
  })

  it('names lines of an included file by its path as well', () => {
    expect(where(runs(change('guide.adoc', 2, 1), change('part.adoc', 5, 2)), 'guide.adoc')).toBe(
      'guide.adoc, line 2; part.adoc, lines 5\u{2013}6',
    )
    expect(where(runs(change('guide.adoc', 2, 1)), undefined)).toBe('guide.adoc, line 2')
  })

  it('names an image by its file once, after the lines', () => {
    const image: PictureChange = picture('images/plan.png')
    const piece: Piece = {
      ...stretch(0, 1, 4),
      pictures: [
        { picture: image, at: 0 },
        { picture: image, at: 1 },
      ],
    }
    expect(where(piece, 'guide.adoc')).toBe('line 4; images/plan.png')
    expect(where(shown(0, 1, image), 'guide.adoc')).toBe('images/plan.png')
  })

  it('writes each path as it is told, and the name of a file as the last part of its path', () => {
    const piece: Piece = { ...runs(change('guide.adoc', 2, 1), change('parts/part.adoc', 5, 2)), pictures: [] }
    const shownImage: Piece = shown(0, 1, picture('images/plans/plan.png'))
    expect(where(piece, 'guide.adoc', fileName)).toBe('guide.adoc, line 2; part.adoc, lines 5\u{2013}6')
    expect(where(shownImage, 'guide.adoc', fileName)).toBe('plan.png')
    expect(fileName('plan.png')).toBe('plan.png')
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

  it('titles an image the last commit lacks as added and one it holds as changed', () => {
    expect(titled(shown(0, 1, picture('images/new.png', true)))).toBe('Added')
    expect(titled(shown(0, 1, picture('images/plan.png')))).toBe('Changed')
    expect(titled({ ...stretch(0, 1, 1), pictures: [{ picture: picture('images/plan.png'), at: 0 }] })).toBe('Changed')
  })
})
