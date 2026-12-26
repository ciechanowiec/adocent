// Every mark beside the text stands on one rail left of the text column: a stretch of it for lines added
// or changed since the last commit and for each image whose file changed, a short cut across it where lines were deleted, and a dot on it for
// the findings of a block, level with the block's first line. The ruler by the scrollbar shows every
// change over the height of the whole document, with a band for the part of it on the screen.

import { MARK_SELECTOR } from './blocks.js'
import { type Drawn, drawnChanges, type Piece } from './changes.js'
import { DOT_PX, gapAt, lineMiddle, onRuler, type Span, shownBand, spanOver } from './geometry.js'
import { followingAfter, type Located, markAt, marksWithin } from './marks.js'
import { classOf } from './nodes.js'
import { canvasOf } from './overlay.js'
import { placesOf } from './pictures.js'
import type { Change, Finding, PictureChange } from './state.js'

/** What the dots of one rendering are drawn from. */
export interface Pinning {
  readonly findings: readonly Finding[]
  readonly located: Located
  readonly stale: boolean
  readonly active: number | undefined
}

/** The findings of one block, pinned on it as one dot. */
// A finding placed beside the mark it belongs to and the element that shows the mark.
interface Placement {
  readonly finding: Finding
  readonly mark: number
  readonly element: Element
}

interface Pin {
  readonly mark: number
  readonly element: Element
  readonly findings: readonly Finding[]
  readonly errors: boolean
}

const SECTION: RegExp = /(?:^|\s)sect\d(?:\s|$)/u

const LIST: RegExp = /(?:^|\s)(?:[oudq]|co|hd)list(?:\s|$)/u

const HEADING_CHILD: string = ':scope > h1, :scope > h2, :scope > h3, :scope > h4, :scope > h5, :scope > h6'

// The text of a list item, without the blocks attached to it, which carry marks of their own.
const ITEM_TEXT_CHILD: string = ':scope > p'

const NOT_TEXT: RegExp = /\S/u

const RAIL_GAP_PX: number = 14

const RAIL_EDGE_PX: number = 6

const RULER_MIN_PX: number = 3

const HALF: number = 2

// The gap left above the start of a change that a click on its tick brings to the top of the screen.
const TICK_GAP_PX: number = 16

// The unit every computed length is written in.
const PIXEL_UNIT: RegExp = /px$/u

/**
 * Gives the mark a finding is pinned on, which is the mark of the block holding its line.
 * @param located the index of the rendering.
 * @param finding the finding.
 * @returns the mark, or -1 when no block holds the line.
 */
export const markFor = (located: Located, finding: Finding): number => markAt(located, finding.path, finding.line)

/**
 * Finds the block of a rendering that carries a mark.
 * @param doc the rendering.
 * @param mark the mark.
 * @returns the block, if the rendering holds it.
 */
export const markedElement = (doc: Document, mark: number): Element | null =>
  mark >= 0 ? doc.querySelector(`.adocent-mark-${String(mark)}`) : null

/**
 * Gives the part of a block a reader takes for it, such as the heading of a section or the text of a list item.
 * @param element the block.
 * @returns the part.
 */
export const targetOf = (element: Element): Element => {
  if (SECTION.test(classOf(element))) {
    return element.querySelector(HEADING_CHILD) ?? element
  }
  return element.tagName === 'LI' ? (element.querySelector(ITEM_TEXT_CHILD) ?? element) : element
}

// A list starts on the line of its first item and holds every item after it, each carrying a mark of its
// own. Measured whole, it would draw a change to its first item down the length of the items left as they
// were, so it stands for its first item instead.
const spannedPart = (element: Element): Element => {
  if (LIST.test(classOf(element))) {
    const item: Element | null = element.querySelector(MARK_SELECTOR)
    return item === null ? element : targetOf(item)
  }
  return targetOf(element)
}

const pixels = (value: number): string => `${String(value)}px`

const button = (doc: Document, className: string, title: string): HTMLButtonElement => {
  const element: HTMLButtonElement = doc.createElement('button')
  element.setAttribute('type', 'button')
  element.setAttribute('class', className)
  element.setAttribute('title', title)
  return element
}

// A layer of the rendering holding marks, named so a rendering scrolled or resized has it drawn again,
// and carrying the canvas of the rendering for the rim that sets a dot off the rail.
const railLayer = (doc: Document, id: string): HTMLDivElement => {
  doc.querySelector(`:scope #${id}`)?.remove()
  const layer: HTMLDivElement = doc.createElement('div')
  layer.setAttribute('id', id)
  layer.style.setProperty('--adocent-rail-canvas', canvasOf(doc))
  return layer
}

const railLeft = (doc: Document, view: Window): number => {
  const content: HTMLElement = doc.querySelector(':scope #content') ?? doc.body
  const padding: number = Number(view.getComputedStyle(content).paddingLeft.replace(PIXEL_UNIT, ''))
  const column: number = content.getBoundingClientRect().left + padding
  return Math.max(column - RAIL_GAP_PX, RAIL_EDGE_PX) + view.scrollX
}

// The middle of the first line of text a block shows, measured where the text is set, since the padding
// and line height of a block say little about where its first line sits.
const firstLineMiddle = (element: Element): number => {
  const doc: Document = element.ownerDocument
  const walker: TreeWalker = doc.createTreeWalker(element, NodeFilter.SHOW_TEXT, {
    acceptNode: (node: Node): number =>
      NOT_TEXT.test(node.nodeValue ?? '') ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP,
  })
  const node: Node | null = walker.nextNode()
  const range: Range = doc.createRange()
  if (node !== null) {
    range.selectNodeContents(node)
  }
  const line: DOMRect | undefined = node === null ? undefined : range.getClientRects()[0]
  return lineMiddle(line, element.getBoundingClientRect())
}

const spoken = (finding: Finding): string => `${finding.severity} ${finding.rule}: ${finding.message}`

const pinned = (doc: Document, pinning: Pinning): readonly Pin[] => {
  const placed: readonly Placement[] = pinning.findings.flatMap((finding: Finding): readonly Placement[] => {
    const mark: number = markFor(pinning.located, finding)
    const element: Element | null = markedElement(doc, mark)
    return element === null ? [] : [{ finding, mark, element }]
  })
  const marks: readonly number[] = placed
    .map((placement: Placement): number => placement.mark)
    .filter((mark: number, at: number, all: readonly number[]): boolean => all.indexOf(mark) === at)
  return marks.flatMap((mark: number): readonly Pin[] => {
    const own: readonly Placement[] = placed.filter((placement: Placement): boolean => placement.mark === mark)
    const [first]: readonly Placement[] = own
    return first === undefined
      ? []
      : [
          {
            mark,
            element: first.element,
            findings: own.map((placement: Placement): Finding => placement.finding),
            errors: own.some((placement: Placement): boolean => placement.finding.severity === 'error'),
          },
        ]
  })
}

const marker = (doc: Document, pin: Pin, active: number | undefined): HTMLButtonElement => {
  const element: HTMLButtonElement = button(
    doc,
    `adocent-marker adocent-marker-${pin.errors ? 'error' : 'warning'}`,
    pin.findings.map((finding: Finding): string => spoken(finding)).join('\n'),
  )
  element.classList.toggle('adocent-active', active === pin.mark)
  return element
}

/**
 * Draws a dot beside every block holding findings, in place of the dots drawn before.
 * @param doc the shown rendering.
 * @param pinning the findings and the dot whose findings the panel shows.
 * @param onDot what a click on a dot does, given the mark of its block.
 * @returns the marks of the blocks a dot was drawn beside.
 */
export const markersPlaced = (doc: Document, pinning: Pinning, onDot: (mark: number) => void): readonly number[] => {
  const layer: HTMLDivElement = railLayer(doc, 'adocent-markers')
  const view: Window | null = doc.defaultView
  if (view === null) {
    return []
  }
  layer.classList.toggle('adocent-stale', pinning.stale)
  const left: number = railLeft(doc, view)
  const marks: readonly number[] = pinned(doc, pinning).map((pin: Pin): number => {
    const element: HTMLButtonElement = marker(doc, pin, pinning.active)
    const middle: number = firstLineMiddle(targetOf(pin.element))
    element.style.setProperty('left', pixels(left))
    element.style.setProperty('top', pixels(middle + view.scrollY - DOT_PX / HALF))
    element.addEventListener('click', (): void => {
      onDot(pin.mark)
    })
    layer.append(element)
    return pin.mark
  })
  doc.body.append(layer)
  return marks
}

/**
 * Removes the dots of a rendering.
 * @param doc the rendering.
 */
export const markersRemoved = (doc: Document): void => {
  doc.querySelector(':scope #adocent-markers')?.remove()
}

const boxOf = (element: Element | null | undefined): DOMRect | undefined => element?.getBoundingClientRect()

// The screen span of the blocks holding a run, each measured by the part a reader takes for it.
const spanOf = (doc: Document, located: Located, change: Change): Piece | undefined => {
  const span: Span | undefined = spanOver(
    marksWithin(located, change).map((mark: number): DOMRect | undefined => {
      const element: Element | null = markedElement(doc, mark)
      return element === null ? undefined : spannedPart(element).getBoundingClientRect()
    }),
  )
  return span === undefined ? undefined : { ...span, deleted: false, changes: [change], pictures: [] }
}

// Where deleted lines stood, measured from the block after them, what stands right above it, and the
// block they ended.
const gapOf = (doc: Document, located: Located, change: Change): number | undefined => {
  const following: Element | null = markedElement(doc, followingAfter(located, change.path, change.line)?.index ?? -1)
  const ended: Element | null = markedElement(doc, markAt(located, change.path, change.line))
  return gapAt(
    boxOf(following === null ? null : targetOf(following)),
    boxOf(following?.previousElementSibling),
    boxOf(ended),
  )
}

const picturePieces = (doc: Document, located: Located, pictures: readonly PictureChange[]): readonly Piece[] =>
  pictures.flatMap((picture: PictureChange): readonly Piece[] =>
    placesOf(doc, located, picture).flatMap((element: Element, at: number): readonly Piece[] => {
      const span: Span | undefined = spanOver([element.getBoundingClientRect()])
      return span === undefined ? [] : [{ ...span, deleted: false, changes: [], pictures: [{ picture, at }] }]
    }),
  )

/**
 * Measures the marks to draw for the changes of a rendering, in the order they stand in it, each with the
 * runs and images it shows. Their positions are measured on the screen, against the top of the viewport.
 * @param doc the shown rendering.
 * @param located the index of the rendering.
 * @param changes the runs of lines that differ from the last commit.
 * @param pictures the images whose files differ from the last commit.
 * @returns the marks.
 */
export const measuredChanges = (
  doc: Document,
  located: Located,
  changes: readonly Change[],
  pictures: readonly PictureChange[],
): readonly Drawn[] => {
  const texts: readonly Piece[] = changes
    .filter((change: Change): boolean => change.count > 0)
    .flatMap((change: Change): readonly Piece[] => {
      const span: Piece | undefined = spanOf(doc, located, change)
      return span === undefined ? [] : [span]
    })
  const cuts: readonly Piece[] = changes
    .filter((change: Change): boolean => change.count <= 0)
    .flatMap((change: Change): readonly Piece[] => {
      const gap: number | undefined = gapOf(doc, located, change)
      return gap === undefined ? [] : [{ top: gap, bottom: gap, deleted: true, changes: [change], pictures: [] }]
    })
  return drawnChanges([...texts, ...picturePieces(doc, located, pictures)], cuts)
}

// The height of the whole document a rendering shows, never zero, since the ruler divides by it.
const documentHeight = (doc: Document): number => Math.max(doc.documentElement.scrollHeight, 1)

/**
 * Draws on the ruler the band standing for the part of the document on the screen, in place of the one
 * drawn before. It stands behind the ticks, which stay in reach of a click.
 * @param ruler the ruler by the scrollbar.
 * @param view the window of the shown rendering.
 */
export const viewMarked = (ruler: HTMLElement, view: Window): void => {
  ruler.querySelector(':scope > .adocent-view')?.remove()
  const band: Span = shownBand(view.scrollY, view.innerHeight, documentHeight(view.document), RULER_MIN_PX)
  const element: HTMLDivElement = ruler.ownerDocument.createElement('div')
  element.setAttribute('class', 'adocent-view')
  element.setAttribute('aria-hidden', 'true')
  element.style.setProperty('top', pixels(band.top))
  element.style.setProperty('height', pixels(band.bottom - band.top))
  ruler.prepend(element)
}

const tick = (ruler: HTMLElement, drawn: Drawn, view: Window, height: number): HTMLButtonElement => {
  const viewport: number = view.innerHeight
  // Keep document coordinates from the measurement, before another click changes the scroll position.
  const top: number = drawn.top + view.scrollY
  const element: HTMLButtonElement = button(
    ruler.ownerDocument,
    `adocent-tick adocent-tick-${drawn.deleted ? 'deleted' : 'changed'}`,
    drawn.deleted ? 'Deleted since the last commit' : 'Changed since the last commit',
  )
  element.style.setProperty('top', pixels(onRuler(top, viewport, height)))
  if (!drawn.deleted) {
    const length: number = onRuler(drawn.bottom - drawn.top, viewport, height)
    element.style.setProperty('height', pixels(Math.max(length, RULER_MIN_PX)))
  }
  element.addEventListener('click', (): void => {
    view.scrollTo(view.scrollX, top - TICK_GAP_PX)
  })
  return element
}

/** The marks of the changes of one rendering, as they are drawn. */
export interface Drawing {
  readonly marks: readonly Drawn[]
  readonly update: number
  readonly active: string | undefined
}

/** A mark of the changes as a click on it reports it. */
export interface Chosen {
  readonly drawn: Drawn
  readonly element: HTMLButtonElement
  readonly key: string
}

/**
 * Draws the marks of the changes of a rendering beside its text and on the ruler, with the band for the part of
 * the document on the screen, in place of those drawn before.
 * @param doc the shown rendering.
 * @param ruler the ruler by the scrollbar.
 * @param drawing the marks, and the update and the key of the mark whose runs the card compares.
 * @param onMark what a click on a mark does.
 * @returns the keys of the marks drawn.
 */
export const changesPlaced = (
  doc: Document,
  ruler: HTMLElement,
  drawing: Drawing,
  onMark: (chosen: Chosen) => void,
): readonly string[] => {
  const layer: HTMLDivElement = railLayer(doc, 'adocent-changes')
  const view: Window | null = doc.defaultView
  if (view === null) {
    return []
  }
  const left: number = railLeft(doc, view)
  const height: number = documentHeight(doc)
  const keys: readonly string[] = drawing.marks.map((mark: Drawn): string => {
    const key: string = `${mark.key}|${String(drawing.update)}`
    const element: HTMLButtonElement = button(
      doc,
      mark.deleted ? 'adocent-cut' : 'adocent-stretch',
      mark.deleted ? 'Show what was deleted since the last commit' : 'Show what changed since the last commit',
    )
    element.classList.toggle('adocent-active', key === drawing.active)
    element.style.setProperty('left', pixels(left))
    element.style.setProperty('top', pixels(mark.top + view.scrollY))
    if (!mark.deleted) {
      element.style.setProperty('height', pixels(mark.bottom - mark.top))
    }
    element.addEventListener('click', (): void => {
      onMark({ drawn: mark, element, key })
    })
    layer.append(element)
    ruler.append(tick(ruler, mark, view, height))
    return key
  })
  viewMarked(ruler, view)
  doc.body.append(layer)
  return keys
}

/**
 * Removes the marks of the changes of a rendering.
 * @param doc the rendering, if one is shown.
 */
export const changesRemoved = (doc: Document | null): void => {
  doc?.querySelector(':scope #adocent-changes')?.remove()
}
