// Each rendering is loaded into a frame of its own, out of sight behind the one shown, and shown only once
// it is laid out. The block at the top of the screen is then found again in the new rendering by its
// text, and the new rendering is scrolled so that block keeps its place on the screen. A block whose
// text the last rendering lacked is tinted for a moment.

import { topmost } from './geometry.js'
import { classOf, isElement } from './nodes.js'
import { comparedText, occurrences, ranked } from './order.js'

/** A block holding text of its own, with what tells it apart from every other block. */
export interface Signed {
  readonly element: Element
  readonly signature: string
}

/** What selects every marked block of a rendering. */
export const MARK_SELECTOR: string = '[class*="adocent-mark-"]'

const MARK_PATTERN: RegExp = /(?:^|\s)adocent-mark-(\d+)(?:\s|$)/u

// Text a rendering generates rather than the author writes: section and footnote numbers, and the
// markers this page adds. A change limited to these tints nothing.
const GENERATED: string =
  '.adnum, .adfn-num, sup.footnote, sup.footnoteref, #adocent-markers, #adocent-changes, adocent-overlay'

const HEADING: RegExp = /^H[1-6]$/u

const LEADING_NUMBER: RegExp = /^\s*(?:\d+\.)+\s*/u

const SPACES: RegExp = /\s+/gu

/**
 * Reads the mark of a block.
 * @param element the block.
 * @returns the number of its mark, or -1 when it carries none.
 */
export const markOf = (element: Element): number => {
  const mark: string | undefined = MARK_PATTERN.exec(classOf(element))?.[1]
  return mark === undefined ? -1 : Number(mark)
}

// The text a block holds itself, leaving out the blocks inside it and the text a rendering generates. A
// cross-reference counts by its target rather than by its text, which carries the number of whatever it
// points at.
const ownText = (element: Element): string =>
  [...element.childNodes]
    .map((child: ChildNode): string => childText(child))
    .join('')
    .replaceAll(SPACES, ' ')
    .trim()

const elementText = (child: Element): string => {
  const href: string = child.getAttribute('href') ?? ''
  if (child.tagName === 'A' && href.startsWith('#')) {
    return href
  }
  if (child.tagName === 'IMG') {
    return child.getAttribute('src') ?? ''
  }
  const text: string = ownText(child)
  return HEADING.test(child.tagName) ? text.replace(LEADING_NUMBER, '') : text
}

function childText(child: ChildNode): string {
  if (child.nodeType === Node.TEXT_NODE) {
    return child.nodeValue ?? ''
  }
  if (!isElement(child) || markOf(child) >= 0 || child.matches(GENERATED)) {
    return ''
  }
  return ` ${elementText(child)} `
}

/**
 * Gives the blocks of a rendering that hold text of their own, each with what tells it apart. A block
 * holding nothing but other blocks, such as a list around its items, is left out: its items say whether
 * it changed, and every such block would otherwise look like every other one.
 * @param doc the rendering.
 * @returns the blocks, in the order they are written.
 */
export const signed = (doc: Document): readonly Signed[] =>
  [...doc.querySelectorAll(MARK_SELECTOR)]
    .filter((element: Element): boolean => markOf(element) >= 0)
    .map((element: Element): readonly [Element, string] => [element, ownText(element)])
    .filter(([, text]: readonly [Element, string]): boolean => text.length > 0)
    .map(
      ([element, text]: readonly [Element, string]): Signed => ({ element, signature: `${element.tagName}|${text}` }),
    )

const keptTableOfContents = (before: Document, after: Document): void => {
  const beforeToc: HTMLElement | null = before.querySelector(':scope #toc')
  const afterToc: HTMLElement | null = after.querySelector(':scope #toc')
  if (beforeToc !== null && afterToc !== null) {
    afterToc.scrollTo({ top: beforeToc.scrollTop })
  }
}

/** A block of the rendering shown so far and the block of the new rendering standing in its place. */
export interface Anchor {
  readonly entry: Signed
  readonly match: Signed
}

/**
 * Finds the block the new rendering keeps in place: the block at the top of the screen, or the nearest
 * block above it whose text the new rendering still holds, matched to the same occurrence of that text.
 * @param previous the blocks of the rendering shown so far.
 * @param next the blocks of the new rendering.
 * @param start the position of the block at the top of the screen, -1 for none.
 * @returns the block and its counterpart, or nothing when no block from the top up has one.
 */
export const anchorOf = (previous: readonly Signed[], next: readonly Signed[], start: number): Anchor | undefined => {
  const entry: Signed | undefined = previous
    .slice(0, start + 1)
    .findLast((candidate: Signed): boolean =>
      next.some((found: Signed): boolean => found.signature === candidate.signature),
    )
  if (entry === undefined) {
    return undefined
  }
  const isSame = (found: Signed): boolean => found.signature === entry.signature
  const matches: readonly Signed[] = next.filter((found: Signed): boolean => isSame(found))
  const occurrence: number = Math.max(
    previous
      .filter((found: Signed): boolean => isSame(found))
      .findIndex((found: Signed): boolean => found.element === entry.element),
    0,
  )
  const match: Signed | undefined = matches[Math.min(occurrence, matches.length - 1)]
  return match === undefined ? undefined : { entry, match }
}

const scrolledTo = (after: Window, previous: readonly Signed[], next: readonly Signed[]): number | undefined => {
  const start: number = topmost(previous.map((entry: Signed): DOMRect => entry.element.getBoundingClientRect()))
  const anchor: Anchor | undefined = anchorOf(previous, next, start)
  return anchor === undefined
    ? undefined
    : anchor.match.element.getBoundingClientRect().top +
        after.scrollY -
        anchor.entry.element.getBoundingClientRect().top
}

/**
 * Scrolls a new rendering so the block at the top of the screen in the rendering it replaces keeps its place.
 * @param before the window of the rendering shown so far.
 * @param after the window of the new rendering.
 * @param previous the blocks of the rendering shown so far.
 * @param next the blocks of the new rendering.
 */
export const anchored = (before: Window, after: Window, previous: readonly Signed[], next: readonly Signed[]): void => {
  keptTableOfContents(before.document, after.document)
  if (before.scrollY <= 0) {
    after.scrollTo(before.scrollX, 0)
    return
  }
  after.scrollTo(before.scrollX, scrolledTo(after, previous, next) ?? before.scrollY)
}

/**
 * Tints a block for a moment, restarting the tint when it is still running.
 * @param element the block.
 */
export const flashed = (element: Element): void => {
  element.classList.remove('adocent-changed')
  // Reading the layout between taking the class away and giving it back ends a tint still running, so the
  // class given back starts it again.
  const isLaidOut: boolean = element.getBoundingClientRect().width >= 0
  element.classList.toggle('adocent-changed', isLaidOut)
  element.addEventListener(
    'animationend',
    (): void => {
      element.classList.remove('adocent-changed')
    },
    { once: true },
  )
}

/**
 * Tints every block of a new rendering whose text the rendering it replaces lacked, counting a text held
 * by several blocks as often as it occurs.
 * @param previous the blocks of the rendering shown so far.
 * @param next the blocks of the new rendering.
 */
export const tinted = (previous: readonly Signed[], next: readonly Signed[]): void => {
  const before: readonly string[] = previous.map((entry: Signed): string => entry.signature).sort(comparedText)
  const ranks: readonly number[] = ranked(next.map((entry: Signed): string => entry.signature))
  for (const [at, entry] of next.entries()) {
    if ((ranks[at] ?? 0) >= occurrences(before, entry.signature)) {
      flashed(entry.element)
    }
  }
}
