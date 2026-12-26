// Each run of lines that differs from the last commit is drawn beside the blocks holding it: a stretch
// of the rail for lines added or changed, and a cut across it in the gap where lines were deleted. An
// image whose file differs is drawn as a stretch beside each place it is shown. Runs and images drawn
// over the same stretch or at the same gap become one mark.

import { DOT_PX } from './geometry.js'
import type { Change, PictureChange } from './state.js'

/** One place an image that differs from the last commit is shown, counted among the places it is shown. */
export interface ShownPicture {
  readonly picture: PictureChange
  readonly at: number
}

/** Where the runs and images of one mark are drawn, measured against the top of the viewport. */
export interface Piece {
  readonly top: number
  readonly bottom: number
  readonly deleted: boolean
  readonly changes: readonly Change[]
  readonly pictures: readonly ShownPicture[]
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
      pictures: [...last.pictures, ...next.pictures],
    }
    return [...kept.slice(0, -1), merged]
  }, [])

const keyOf = (piece: Piece): string =>
  [
    ...piece.changes.map((change: Change): string => `${change.path}:${String(change.line)}:${String(change.count)}`),
    ...piece.pictures.map((shown: ShownPicture): string => `picture:${shown.picture.path}:${String(shown.at)}`),
  ].join(' ')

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
    .map((piece: Piece): Drawn => ({ ...piece, key: keyOf(piece) }))

const EN_DASH: string = '\u{2013}'

const linesOf = (change: Change): string => {
  if (change.count === 0) {
    return `after line ${String(change.line)}`
  }
  return change.count === 1
    ? `line ${String(change.line)}`
    : `lines ${String(change.line)}${EN_DASH}${String(change.line + change.count - 1)}`
}

/**
 * Gives the name of a file, the last segment of its path.
 * @param path the path of the file.
 * @returns the name.
 */
export const fileName = (path: string): string => path.slice(path.lastIndexOf('/') + 1)

/**
 * Names where the runs and images of a mark stand. Lines of the document go by their numbers, and lines
 * of an included file by its path as well. An image goes by the path of its file.
 * @param piece the mark.
 * @param main the path of the document itself.
 * @param named how a path is written, which is whole unless given.
 * @returns the description.
 */
export const where = (
  piece: Piece,
  main: string | undefined,
  named: (path: string) => string = (path: string): string => path,
): string => {
  const isNamed: boolean = piece.changes.some((change: Change): boolean => change.path !== main)
  const pictures: readonly string[] = piece.pictures
    .map((shown: ShownPicture): string => shown.picture.path)
    .filter((path: string, at: number, all: readonly string[]): boolean => all.indexOf(path) === at)
  return [
    ...piece.changes.map((change: Change): string =>
      isNamed ? `${named(change.path)}, ${linesOf(change)}` : linesOf(change),
    ),
    ...pictures.map((path: string): string => named(path)),
  ].join('; ')
}

/**
 * Names what a mark shows.
 * @param drawn the mark.
 * @returns the title of the card comparing its runs and images.
 */
export const titled = (drawn: Piece): string => {
  if (drawn.deleted) {
    return 'Deleted'
  }
  const isAdded: boolean =
    drawn.changes.every((change: Change): boolean => change.removed === 0) &&
    drawn.pictures.every((shown: ShownPicture): boolean => shown.picture.added)
  return isAdded ? 'Added' : 'Changed'
}
