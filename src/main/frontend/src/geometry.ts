// Where the marks beside the text go, worked out from boxes already measured on the screen. Measuring is
// the document's part; what follows from the measurements is decided here.

/** The vertical extent of a box on the screen, against the top of the viewport. */
export interface Extent {
  readonly top: number
  readonly bottom: number
  readonly height: number
}

/** A stretch of the screen from its top to its bottom. */
export interface Span {
  readonly top: number
  readonly bottom: number
}

/** The size of a findings dot. */
export const DOT_PX: number = 10

const CUT_GAP_PX: number = 6

const HALF: number = 2

// The line a box has to cross to count as standing at the top of the screen.
const SCREEN_TOP_PX: number = 1

// Whether a box was measured and shows anything.
const isVisible = (box: Extent | undefined): box is Extent => box !== undefined && box.height > 0

/**
 * Gives the stretch of the screen the visible boxes cover together.
 * @param boxes the boxes, some of which may not have been measured.
 * @returns the stretch, or nothing when no box shows anything.
 */
export const spanOver = (boxes: readonly (Extent | undefined)[]): Span | undefined => {
  const shown: readonly Extent[] = boxes.filter((box: Extent | undefined): box is Extent => isVisible(box))
  if (shown.length === 0) {
    return undefined
  }
  return {
    top: Math.min(...shown.map((box: Extent): number => box.top)),
    bottom: Math.max(...shown.map((box: Extent): number => box.bottom)),
  }
}

/**
 * Gives where a point of the document falls on the ruler, which stands for the whole document over the
 * height of the screen.
 * @param point the point, measured from the top of the document.
 * @param viewport the height of the screen, which the ruler spans.
 * @param height the height of the whole document.
 * @returns the position on the ruler.
 */
export const onRuler = (point: number, viewport: number, height: number): number => (point / height) * viewport

/**
 * Gives the band of the ruler standing for the part of the document on the screen, on the scale of the
 * ticks. A browser keeps the scrollbar thumb of a long document at a least length, so the thumb moves on
 * a scale of its own and can't show where the ticks of what is on the screen stand. The band is kept
 * whole on the ruler, which may move it up by its least length at the end of the document.
 * @param scrolled how far the document is scrolled.
 * @param viewport the height of the screen, which the ruler spans.
 * @param height the height of the whole document.
 * @param least the shortest band drawn.
 * @returns the stretch of the ruler the band covers.
 */
export const shownBand = (scrolled: number, viewport: number, height: number, least: number): Span => {
  const length: number = Math.min(Math.max(onRuler(viewport, viewport, height), least), viewport)
  const top: number = Math.max(Math.min(onRuler(scrolled, viewport, height), viewport - length), 0)
  return { top, bottom: top + length }
}

/**
 * Gives where deleted lines stood: in the middle of the gap above the block that follows them, a little
 * above that block when nothing stands right above it or the two touch, or below the block they ended
 * when nothing follows them.
 * @param following the box of the block starting after the lines, if one was measured.
 * @param above the box of the element right above that block, if any.
 * @param ended the box of the block the lines ended, if one was measured.
 * @returns the position of the cut, or nothing when none of the blocks shows anything.
 */
export const gapAt = (
  following: Extent | undefined,
  above: Extent | undefined,
  ended: Extent | undefined,
): number | undefined => {
  if (isVisible(following)) {
    const bottom: number = above === undefined ? following.top - HALF * CUT_GAP_PX : above.bottom
    return bottom < following.top ? (bottom + following.top) / HALF : following.top - CUT_GAP_PX
  }
  return isVisible(ended) ? ended.bottom + CUT_GAP_PX : undefined
}

/**
 * Gives the middle of the first line of text a block shows, from where that line is set when it was
 * measured, and from the box of the block otherwise.
 * @param line the box of the first line of text, if one was measured.
 * @param box the box of the block.
 * @returns the position of the middle.
 */
export const lineMiddle = (line: Extent | undefined, box: Extent): number =>
  line === undefined ? box.top + Math.min(box.height / HALF, DOT_PX) : (line.top + line.bottom) / HALF

/**
 * Finds the deepest block crossing the top of the screen, or the first block below it.
 * @param boxes the boxes of the blocks, in the order they are written.
 * @returns the position of the block, or -1 when no block stands at or below the top of the screen.
 */
export const topmost = (boxes: readonly Extent[]): number => {
  const below: number = boxes.findIndex((box: Extent): boolean => box.height > 0 && box.top > SCREEN_TOP_PX)
  const above: readonly Extent[] = below === -1 ? boxes : boxes.slice(0, below)
  const crossing: number = above.findLastIndex(
    (box: Extent): boolean => box.height > 0 && box.top <= SCREEN_TOP_PX && box.bottom > SCREEN_TOP_PX,
  )
  return crossing === -1 ? below : crossing
}

/** The size of an image as its file states it. */
export interface Size {
  readonly width: number
  readonly height: number
}

/** Two images laid over each other on one scale, with their top left corners in one place. */
export interface Overlaid {
  // The width of the area holding both, divided by its height.
  readonly ratio: number
  // The part of the width of that area each image takes.
  readonly was: number
  readonly now: number
}

/**
 * Gives how two images lie over each other on one scale, so that a change of size shows.
 * @param was the size of the image as it was.
 * @param now the size of the image as it is.
 * @returns the proportions, or nothing while the size of either image isn't known.
 */
export const overlaidSizes = (was: Size, now: Size): Overlaid | undefined => {
  if (Math.min(was.width, was.height, now.width, now.height) <= 0) {
    return undefined
  }
  const width: number = Math.max(was.width, now.width)
  return { ratio: width / Math.max(was.height, now.height), was: was.width / width, now: now.width / width }
}

// The fraction of the height of the card's lines, from their top, a word scrolled to stands at.
const WORD_SHOWN_AT: number = 3

/**
 * Gives where the lines of the card scroll to show a word, a third of the way down, when the word doesn't
 * show at their top. A long edited line can hold its edit far below the top of the card.
 * @param lines the lines of the card, scrolled to their top.
 * @param word the word.
 * @param height the height of the lines shown.
 * @returns the scroll position, or nothing when the word shows at the top.
 */
export const wordScroll = (lines: Span, word: Span, height: number): number | undefined =>
  word.bottom > lines.bottom ? word.top - lines.top - height / WORD_SHOWN_AT : undefined
