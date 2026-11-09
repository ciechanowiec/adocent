// The card showing what the runs of a mark were and are, opened beside the mark.

import { type Drawn, titled, where } from './changes.js'
import type { Page } from './page.js'
import type { Change } from './state.js'
import { type Part, type Worded, worded } from './words.js'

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

const omitted = (doc: Document, amount: number): readonly HTMLDivElement[] =>
  amount > 0 ? [diffLine(doc, 'adocent-diff-more', '', `${String(amount)} more line${amount === 1 ? '' : 's'}`)] : []

// The lines of a run pair up in order, each line as it was with the line now in its place.
const runLines = (doc: Document, change: Change): readonly HTMLDivElement[] => {
  const paired: readonly (Worded | undefined)[] = change.was.map((line: string, at: number): Worded | undefined => {
    const now: string | undefined = change.now[at]
    return now === undefined ? undefined : worded(line, now)
  })
  return [
    ...change.was.map(
      (line: string, at: number): HTMLDivElement => diffLine(doc, 'adocent-diff-was', '−', paired[at]?.was ?? line),
    ),
    ...omitted(doc, change.removed - change.was.length),
    ...change.now.map(
      (line: string, at: number): HTMLDivElement => diffLine(doc, 'adocent-diff-now', '+', paired[at]?.now ?? line),
    ),
    ...omitted(doc, change.count - change.now.length),
  ]
}

/**
 * Opens the card beside a mark, showing what its runs were and are.
 * @param page the elements of the page.
 * @param drawn the mark.
 * @param element the element of the mark, beside which the card opens.
 * @param main the path of the document itself.
 */
export const cardShown = (page: Page, drawn: Drawn, element: HTMLButtonElement, main: string | undefined): void => {
  const doc: Document = page.card.ownerDocument
  page.cardTitle.replaceChildren(titled(drawn))
  page.cardWhere.replaceChildren(`${where(drawn.changes, main)} · since the last commit`)
  page.cardLines.replaceChildren(
    ...drawn.changes.flatMap((change: Change, index: number): readonly HTMLDivElement[] => [
      ...(index > 0 ? [diffLine(doc, 'adocent-diff-gap', '⋯', '')] : []),
      ...runLines(doc, change),
    ]),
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
}
