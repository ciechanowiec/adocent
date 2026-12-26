// The card showing what the runs and images of a mark were and are, opened beside the mark.

import { type Drawn, fileName, type ShownPicture, titled, where } from './changes.js'
import { wordScroll } from './geometry.js'
import { AS_IT_IS, onionSkin } from './onion.js'
import type { Page } from './page.js'
import { pairedLines, type Shown } from './pairs.js'
import type { Change } from './state.js'
import type { Part } from './words.js'

const CARD_GAP_PX: number = 12

const CARD_EDGE_PX: number = 16

const CARD_MARGIN_PX: number = 12

const pixels = (value: number): string => `${String(value)}px`

// The parts of a line, when given, mark the words that differ from its paired line. They stay in one
// element, so the line keeps a single cell beside its sign.
const diffLine = (doc: Document, kind: string, sign: string, content: string | readonly Part[]): HTMLDivElement => {
  const line: HTMLDivElement = doc.createElement('div')
  line.setAttribute('class', `adocent-diff-line ${kind}`)
  // Written as an attribute, which the stylesheet reads, rather than assigned through the dataset.
  line.setAttributeNS(null, 'data-sign', sign)
  if (typeof content === 'string') {
    line.replaceChildren(content)
    return line
  }
  const body: HTMLSpanElement = doc.createElement('span')
  body.append(
    ...content.map((part: Part): Node => {
      if (!part.changed) {
        return doc.createTextNode(part.text)
      }
      const word: HTMLSpanElement = doc.createElement('span')
      word.setAttribute('class', 'adocent-diff-word')
      word.replaceChildren(part.text)
      return word
    }),
  )
  line.append(body)
  return line
}

// The lines a run holds beyond those sent, counted for its side, which the sign names.
const omitted = (doc: Document, sign: string, amount: number): readonly HTMLDivElement[] =>
  amount > 0 ? [diffLine(doc, 'adocent-diff-more', sign, `${String(amount)} more line${amount === 1 ? '' : 's'}`)] : []

// The lines of a run, each line as it was above the line now in its place when the two read as one
// edited line, and every other line alone where it falls.
const runLines = (doc: Document, change: Change): readonly HTMLDivElement[] => [
  ...pairedLines(change.was, change.now).map(
    (line: Shown): HTMLDivElement =>
      line.isNow
        ? diffLine(doc, 'adocent-diff-now', '+', line.parts ?? line.text)
        : diffLine(doc, 'adocent-diff-was', '−', line.parts ?? line.text),
  ),
  ...omitted(doc, '−', change.removed - change.was.length),
  ...omitted(doc, '+', change.count - change.now.length),
]

// Opens the lines of the card at their top, or at the first word marked in them when it doesn't show there.
const firstWordShown = (lines: HTMLElement): void => {
  lines.scrollTo({ top: 0 })
  const word: Element | null = lines.querySelector(':scope .adocent-diff-word')
  const top: number | undefined =
    word === null
      ? undefined
      : wordScroll(lines.getBoundingClientRect(), word.getBoundingClientRect(), lines.clientHeight)
  if (top !== undefined) {
    lines.scrollTo({ top })
  }
}

// An image that stands alone, above the words saying which it is.
const figure = (doc: Document, address: string): HTMLElement => {
  const element: HTMLElement = doc.createElement('figure')
  element.setAttribute('class', 'adocent-diff-figure')
  const image: HTMLImageElement = doc.createElement('img')
  image.setAttribute('src', address)
  image.setAttribute('alt', AS_IT_IS)
  const label: HTMLElement = doc.createElement('figcaption')
  label.replaceChildren(AS_IT_IS)
  element.append(image, label)
  return element
}

// An image as it was lies under the image as it is. An image the last commit lacks, or whose bytes as it
// was aren't at hand or show no image, stands only as it is.
const pictureCompared = (doc: Document, shown: ShownPicture): HTMLDivElement => {
  const element: HTMLDivElement = doc.createElement('div')
  element.setAttribute('class', 'adocent-diff-images')
  const { was, now }: ShownPicture['picture'] = shown.picture
  const alone = (): void => {
    element.replaceChildren(figure(doc, now))
  }
  if (was === undefined) {
    alone()
  } else {
    element.append(...onionSkin(doc, { was, now }, alone))
  }
  return element
}

/**
 * Opens the card beside a mark, showing what its runs and images were and are.
 * @param page the elements of the page.
 * @param drawn the mark.
 * @param element the element of the mark, beside which the card opens.
 * @param main the path of the document itself.
 */
export const cardShown = (page: Page, drawn: Drawn, element: HTMLButtonElement, main: string | undefined): void => {
  const doc: Document = page.card.ownerDocument
  page.cardTitle.replaceChildren(titled(drawn))
  // The card names a file by its name alone, and gives its whole path when pointed at.
  page.cardWhere.replaceChildren(`${where(drawn, main, fileName)} · since the last commit`)
  page.cardWhere.setAttribute('title', where(drawn, main))
  page.cardLines.replaceChildren(
    ...drawn.changes.flatMap((change: Change, index: number): readonly HTMLDivElement[] => [
      ...(index > 0 ? [diffLine(doc, 'adocent-diff-gap', '⋯', '')] : []),
      ...runLines(doc, change),
    ]),
    ...drawn.pictures
      .filter(
        (shown: ShownPicture, at: number, all: readonly ShownPicture[]): boolean =>
          all.findIndex((other: ShownPicture): boolean => other.picture.path === shown.picture.path) === at,
      )
      .map((shown: ShownPicture): HTMLDivElement => pictureCompared(doc, shown)),
  )
  page.card.toggleAttribute('hidden', false)
  const box: DOMRect = element.getBoundingClientRect()
  const view: Window | null = element.ownerDocument.defaultView
  const width: number = view?.innerWidth ?? 0
  const height: number = view?.innerHeight ?? 0
  const rightmost: number = width - page.card.offsetWidth - CARD_EDGE_PX
  page.card.style.setProperty('left', pixels(Math.min(box.right + CARD_GAP_PX, rightmost)))
  const highest: number = height - page.card.offsetHeight - CARD_MARGIN_PX
  const top: number = Math.max(Math.min(box.top, highest), CARD_MARGIN_PX)
  page.card.style.setProperty('top', pixels(top))
  firstWordShown(page.cardLines)
}
