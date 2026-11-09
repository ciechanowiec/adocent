// Each run of lines that differs from the last commit is drawn beside the blocks holding it: a stretch
// of the rail for lines added or changed, and a cut across it in the gap where lines were deleted.
// Runs drawn over the same stretch or at the same gap become one mark.

import { DOT_PX } from './geometry.js'
import type { Change } from './state.js'

/** Where the runs of one mark are drawn, measured against the top of the viewport. */
export interface Piece {
  readonly top: number
  readonly bottom: number
  readonly deleted: boolean
  readonly changes: readonly Change[]
}

/** One mark to draw, named by the runs it shows. */
export interface Drawn extends Piece {
  readonly key: string
}

const byTop = (first: Piece, second: Piece): number => first.top - second.top

const joined = (pieces: readonly Piece[], isTouching: (last: Piece, next: Piece) => boolean): readonly Piece[] =>
  [...pieces].sort(byTop).reduce<readonly Piece[]>((kept: readonly Piece[], next: Piece): readonly Piece[] => {
    const last: Piece | undefined = kept.at(-1)
    if (last === undefined || !isTouching(last, next)) {
      return [...kept, next]
    }
    const merged: Piece = {
      ...last,
      bottom: Math.max(last.bottom, next.bottom),
      changes: [...last.changes, ...next.changes],
    }
    return [...kept.slice(0, -1), merged]
  }, [])

const keyOf = (changes: readonly Change[]): string =>
  changes.map((change: Change): string => `${change.path}:${String(change.line)}:${String(change.count)}`).join(' ')

/**
 * Merges the stretches and cuts measured for the runs of a rendering into the marks to draw.
 * @param stretches the runs of added or changed lines, each with its screen span.
 * @param cuts the runs of deleted lines, each with the gap they stood in.
 * @returns the marks, in the order they stand in the rendering.
 */
export const drawnChanges = (stretches: readonly Piece[], cuts: readonly Piece[]): readonly Drawn[] =>
  [
    ...joined(stretches, (last: Piece, next: Piece): boolean => next.top <= last.bottom),
    // Two cuts closer than a dot would draw one over the other.
    ...joined(cuts, (last: Piece, next: Piece): boolean => next.top - last.top < DOT_PX),
  ]
    .sort(byTop)
    .map((piece: Piece): Drawn => ({ ...piece, key: keyOf(piece.changes) }))

const linesOf = (change: Change): string => {
  if (change.count === 0) {
    return `after line ${String(change.line)}`
  }
  return change.count === 1
    ? `line ${String(change.line)}`
    : `lines ${String(change.line)}\u{2013}${String(change.line + change.count - 1)}`
}

/**
 * Names where the runs of a mark stand. Lines of the document go by their numbers, and lines of an
 * included file by its path as well.
 * @param changes the runs.
 * @param main the path of the document itself.
 * @returns the description.
 */
export const where = (changes: readonly Change[], main: string | undefined): string => {
  const isNamed: boolean = changes.some((change: Change): boolean => change.path !== main)
  return changes
    .map((change: Change): string => (isNamed ? `${change.path}, ${linesOf(change)}` : linesOf(change)))
    .join('; ')
}

/**
 * Names what a mark shows.
 * @param drawn the mark.
 * @returns the title of the card comparing its runs.
 */
export const titled = (drawn: Piece): string => {
  if (drawn.deleted) {
    return 'Deleted'
  }
  return drawn.changes.every((change: Change): boolean => change.removed === 0) ? 'Added' : 'Changed'
}
