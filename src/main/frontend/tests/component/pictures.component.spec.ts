import { describe, expect, it } from 'vitest'
import { indexed, type Located } from '@/marks.js'
import { placesOf } from '@/pictures.js'
import type { PictureChange } from '@/state.js'
import { bodyOf } from './support.js'

const located: Located = indexed([
  { path: 'guide.adoc', line: 1 },
  { path: 'guide.adoc', line: 3 },
  { path: 'guide.adoc', line: 6 },
])

const picture = (now: string, uses: PictureChange['uses'] = [{ path: 'guide.adoc', line: 3 }]): PictureChange => ({
  path: 'images/plan.png',
  now,
  was: '/_adocent/committed/0123',
  added: false,
  uses,
})

const named = (places: readonly Element[]): readonly string[] =>
  places.map((place: Element): string => place.getAttribute('alt') ?? place.className)

describe('placesOf', () => {
  it('finds every image loaded from the file and no other image', () => {
    const doc: Document = bodyOf(
      '<div class="imageblock adocent-mark-0"><img src="images/plan.png" alt="First"></div>' +
        '<div class="paragraph adocent-mark-1"><p>See <img src="images/other.png" alt="Other"> and ' +
        '<img src="./images/plan.png" alt="Inline"></p></div>',
    )
    expect(named(placesOf(doc, located, picture('/images/plan.png?update=2')))).toStrictEqual(['First', 'Inline'])
  })

  it('reads two spellings of one file name as the same file', () => {
    const doc: Document = bodyOf(
      '<img src="images/plan%20(v2).png" alt="Encoded"><img src="images/plan (v2).png" alt="Plain">',
    )
    expect(named(placesOf(doc, located, picture('/images/plan%20%28v2%29.png?update=3')))).toStrictEqual([
      'Encoded',
      'Plain',
    ])
  })

  it('finds the blocks of the macros, each once, when no image loads the file', () => {
    const doc: Document = bodyOf(
      '<div class="imageblock adocent-mark-1"><svg></svg></div><div class="imageblock adocent-mark-2"><svg></svg></div>',
    )
    const uses: PictureChange['uses'] = [
      { path: 'guide.adoc', line: 3 },
      { path: 'guide.adoc', line: 4 },
      { path: 'guide.adoc', line: 6 },
    ]
    expect(named(placesOf(doc, located, picture('/images/plan.png?update=1', uses)))).toStrictEqual([
      'imageblock adocent-mark-1',
      'imageblock adocent-mark-2',
    ])
  })

  it('finds no place for an image no image loads and no block holds', () => {
    const doc: Document = bodyOf('<img src="images/%E0%A4%A.png" alt="Malformed">')
    const outside: PictureChange['uses'] = [{ path: 'other.adoc', line: 3 }]
    expect(placesOf(doc, located, picture('/images/plan.png?update=1', outside))).toStrictEqual([])
    expect(placesOf(doc, located, picture('/images/%E0%A4%A.png', outside))).toStrictEqual([])
  })
})
