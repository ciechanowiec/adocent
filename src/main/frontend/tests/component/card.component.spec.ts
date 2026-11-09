import { describe, expect, it } from 'vitest'
import { cardShown } from '@/card.js'
import type { Drawn } from '@/changes.js'
import { type Page, pageOf } from '@/page.js'
import type { Change } from '@/state.js'
import { laidOutPage } from './support.js'

const run = (
  line: number,
  count: number,
  removed: number,
  lines: { readonly was: readonly string[]; readonly now: readonly string[] },
): Change => ({
  path: 'guide.adoc',
  line,
  count,
  removed,
  ...lines,
})

const lineTexts = (page: Page): readonly string[] =>
  [...page.cardLines.children].map(
    (line: Element): string =>
      `${line instanceof HTMLElement ? (line.dataset['sign'] ?? '') : ''}${line.textContent}|${line.className}`,
  )

const opened = (drawn: Drawn): Page => {
  laidOutPage()
  const page: Page = pageOf(document)
  const mark: HTMLButtonElement = document.createElement('button')
  document.body.append(mark)
  cardShown(page, drawn, mark, 'guide.adoc')
  return page
}

describe('cardShown', () => {
  it('shows each changed line as it was and as it is, with the words that differ marked', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [run(4, 1, 1, { was: ['The quick fox'], now: ['The slow fox'] })],
      key: 'k',
    })
    expect(page.card.hasAttribute('hidden')).toBe(false)
    expect(page.cardTitle.textContent).toBe('Changed')
    expect(page.cardWhere.textContent).toBe('line 4 · since the last commit')
    expect(lineTexts(page)).toStrictEqual([
      '−The quick fox|adocent-diff-line adocent-diff-was',
      '+The slow fox|adocent-diff-line adocent-diff-now',
    ])
    expect(
      [...page.cardLines.querySelectorAll('.adocent-diff-word')].map((word: Element): string => word.textContent),
    ).toStrictEqual(['quick', 'slow'])
    expect(page.card.style.getPropertyValue('top')).toBe('12px')
  })

  it('shows lines too different to pair whole, the lines left out, and a gap between runs', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [
        run(2, 3, 4, { was: ['alpha beta'], now: ['one two', 'added'] }),
        run(9, 1, 0, { was: [], now: ['new'] }),
      ],
      key: 'k',
    })
    expect(page.cardTitle.textContent).toBe('Changed')
    expect(page.cardWhere.textContent).toBe('lines 2\u{2013}4; line 9 · since the last commit')
    expect(lineTexts(page)).toStrictEqual([
      '−alpha beta|adocent-diff-line adocent-diff-was',
      '3 more lines|adocent-diff-line adocent-diff-more',
      '+one two|adocent-diff-line adocent-diff-now',
      '+added|adocent-diff-line adocent-diff-now',
      '1 more line|adocent-diff-line adocent-diff-more',
      '⋯|adocent-diff-line adocent-diff-gap',
      '+new|adocent-diff-line adocent-diff-now',
    ])
    expect(page.cardLines.querySelectorAll('.adocent-diff-word')).toHaveLength(0)
  })

  it('titles deleted lines and added lines', () => {
    expect(
      opened({ top: 0, bottom: 0, deleted: true, changes: [run(3, 0, 1, { was: ['gone'], now: [] })], key: 'k' })
        .cardTitle.textContent,
    ).toBe('Deleted')
    expect(
      opened({ top: 0, bottom: 1, deleted: false, changes: [run(3, 1, 0, { was: [], now: ['new'] })], key: 'k' })
        .cardTitle.textContent,
    ).toBe('Added')
  })
})
