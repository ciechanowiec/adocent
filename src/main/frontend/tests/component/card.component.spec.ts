import { describe, expect, it } from 'vitest'
import { cardShown } from '@/card.js'
import type { Drawn } from '@/changes.js'
import { type Page, pageOf } from '@/page.js'
import type { Change, PictureChange } from '@/state.js'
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

const picture = (was: string | undefined): PictureChange => ({
  path: 'images/plan.png',
  now: '/images/plan.png?update=4',
  was,
  added: was === undefined,
  uses: [{ path: 'guide.adoc', line: 7 }],
})

const figures = (page: Page): readonly string[] =>
  [...page.cardLines.querySelectorAll('.adocent-diff-figure')].map(
    (figure: Element): string =>
      `${figure.querySelector('figcaption')?.textContent ?? ''}|${figure.querySelector('img')?.getAttribute('src') ?? ''}|${figure.className}`,
  )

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

const marked = (page: Page): readonly string[] =>
  [...page.cardLines.querySelectorAll('.adocent-diff-word')].map((word: Element): string => word.textContent)

const drawnAt = (line: number): Drawn => ({
  top: 0,
  bottom: 10,
  deleted: false,
  changes: [run(line, 1, 1, { was: ['alpha beta'], now: ['one two'] })],
  pictures: [],
  key: 'k',
})

describe('cardShown', () => {
  it('shows each changed line as it was and as it is, with the words that differ marked', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [run(4, 1, 1, { was: ['The quick fox'], now: ['The slow fox'] })],
      pictures: [],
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
      pictures: [],
      key: 'k',
    })
    expect(page.cardTitle.textContent).toBe('Changed')
    expect(page.cardWhere.textContent).toBe('lines 2\u{2013}4; line 9 · since the last commit')
    expect(lineTexts(page)).toStrictEqual([
      '−alpha beta|adocent-diff-line adocent-diff-was',
      '+one two|adocent-diff-line adocent-diff-now',
      '+added|adocent-diff-line adocent-diff-now',
      '−3 more lines|adocent-diff-line adocent-diff-more',
      '+1 more line|adocent-diff-line adocent-diff-more',
      '⋯|adocent-diff-line adocent-diff-gap',
      '+new|adocent-diff-line adocent-diff-now',
    ])
    expect(page.cardLines.querySelectorAll('.adocent-diff-word')).toHaveLength(0)
  })

  it('titles deleted lines and added lines', () => {
    expect(
      opened({
        top: 0,
        bottom: 0,
        deleted: true,
        changes: [run(3, 0, 1, { was: ['gone'], now: [] })],
        pictures: [],
        key: 'k',
      }).cardTitle.textContent,
    ).toBe('Deleted')
    expect(
      opened({
        top: 0,
        bottom: 1,
        deleted: false,
        changes: [run(3, 1, 0, { was: [], now: ['new'] })],
        pictures: [],
        key: 'k',
      }).cardTitle.textContent,
    ).toBe('Added')
  })

  it('lays a changed image as it is over the image as it was, with a slider between them', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [],
      pictures: [{ picture: picture('/_adocent/committed/0123'), at: 0 }],
      key: 'k',
    })
    expect(page.cardTitle.textContent).toBe('Changed')
    expect(page.cardWhere.textContent).toBe('plan.png · since the last commit')
    expect(page.cardWhere.getAttribute('title')).toBe('images/plan.png')
    expect(figures(page)).toStrictEqual([])
    expect(
      [...page.cardLines.querySelectorAll(':scope .adocent-onion img')].map(
        (image: Element): string => `${image.getAttribute('alt') ?? ''}|${image.getAttribute('src') ?? ''}`,
      ),
    ).toStrictEqual(['As it was|/_adocent/committed/0123', 'As it is|/images/plan.png?update=4'])
    expect(page.cardLines.querySelectorAll('input[type="range"]')).toHaveLength(1)
  })

  it('shows a changed image only as it is when the image as it was is unreadable', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [],
      pictures: [{ picture: picture('/_adocent/committed/0123'), at: 0 }],
      key: 'k',
    })
    page.cardLines.querySelector(':scope .adocent-onion-was')?.dispatchEvent(new Event('error'))
    expect(figures(page)).toStrictEqual(['As it is|/images/plan.png?update=4|adocent-diff-figure'])
    expect(page.cardLines.querySelectorAll('.adocent-onion, input')).toHaveLength(0)
  })

  it('shows an added image only as it is', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [],
      pictures: [{ picture: picture(undefined), at: 0 }],
      key: 'k',
    })
    expect(page.cardTitle.textContent).toBe('Added')
    expect(figures(page)).toStrictEqual(['As it is|/images/plan.png?update=4|adocent-diff-figure'])
  })

  it('shows changed lines before the images of the same mark', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [run(7, 1, 1, { was: ['image::old.png[]'], now: ['image::plan.png[]'] })],
      pictures: [{ picture: picture('/_adocent/committed/0123'), at: 0 }],
      key: 'k',
    })
    expect(
      [...page.cardLines.children].map((child: Element): string => child.className.split(' ').at(-1) ?? ''),
    ).toStrictEqual(['adocent-diff-was', 'adocent-diff-now', 'adocent-diff-images'])
    expect(page.cardWhere.textContent).toBe('line 7; plan.png · since the last commit')
    expect(page.cardWhere.getAttribute('title')).toBe('line 7; images/plan.png')
  })

  it('shows an image once when a mark holds two places it is shown', () => {
    const shown: PictureChange = picture('/_adocent/committed/0123')
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [],
      pictures: [
        { picture: shown, at: 0 },
        { picture: shown, at: 1 },
      ],
      key: 'k',
    })
    expect(page.cardLines.querySelectorAll('.adocent-diff-images')).toHaveLength(1)
  })

  it('shows each edited line beside its edit when a line was inserted before them', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [
        run(5, 3, 2, {
          was: ['An agent works in the project.', 'An agent uses the board.'],
          now: ['An agent is a tool.', 'An xref agent works in the project.', 'An xref agent uses the board.'],
        }),
      ],
      pictures: [],
      key: 'k',
    })
    expect(lineTexts(page)).toStrictEqual([
      '+An agent is a tool.|adocent-diff-line adocent-diff-now',
      '−An agent works in the project.|adocent-diff-line adocent-diff-was',
      '+An xref agent works in the project.|adocent-diff-line adocent-diff-now',
      '−An agent uses the board.|adocent-diff-line adocent-diff-was',
      '+An xref agent uses the board.|adocent-diff-line adocent-diff-now',
    ])
    expect(marked(page)).toStrictEqual(['xref ', 'xref '])
  })

  it('names an included file by its name and gives its whole path when pointed at', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [{ ...run(2, 1, 0, { was: [], now: ['new'] }), path: 'chapters/part.adoc' }],
      pictures: [],
      key: 'k',
    })
    expect(page.cardWhere.textContent).toBe('part.adoc, line 2 · since the last commit')
    expect(page.cardWhere.getAttribute('title')).toBe('chapters/part.adoc, line 2')
  })

  it('opens at the top of its lines, whichever mark it showed before', () => {
    const page: Page = opened({
      top: 0,
      bottom: 10,
      deleted: false,
      changes: [run(4, 1, 1, { was: ['The quick fox'], now: ['The slow fox'] })],
      pictures: [],
      key: 'k',
    })
    page.cardLines.scrollTo({ top: 50 })
    cardShown(page, drawnAt(4), page.cardCloser, 'guide.adoc')
    expect(page.cardLines.scrollTop).toBe(0)
  })
})
