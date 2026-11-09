// Every block of a rendering carries a mark naming the source line it was converted from, which is how
// a finding is pinned on the block holding its line and how a run of changed lines is drawn beside the
// blocks holding it. The marks of a rendering are indexed once, by file and then by line.

import { comparedText, lastPassing } from './order.js'
import type { Change, Mark } from './state.js'

/** A marked block of one file: the line it starts on and its number among the marks. */
export interface Entry {
  readonly line: number
  readonly index: number
}

/** The marked blocks of each file, sorted by the line they start on. */
export type Located = ReadonlyMap<string, readonly Entry[]>

// A source line that opens the block after it rather than ending the one before it: a blank line, an
// anchor or attribute list, a block title, a line comment, or a conditional directive opening the lines
// it includes or excludes. Held by the block before, such a directive lands on whatever precedes it,
// often a passthrough block that occupies no space, and its mark is lost.
const LEADING: RegExp = /^\s*$|^\[.*\]$|^\.[^\s.]|^\/\/(?!\/\/)|^if(?:n?def|eval)::/u

// A leading line belonging to the block after it: an anchor or attribute list, a block title, or a
// conditional directive.
const OPENING: RegExp = /^\[.*\]$|^\.[^\s.]|^if(?:n?def|eval)::/u

const NOWHERE: Mark = { path: '', line: 0 }

const comparedMarks =
  (marks: readonly Mark[]) =>
  (first: number, second: number): number => {
    const one: Mark = marks[first] ?? NOWHERE
    const other: Mark = marks[second] ?? NOWHERE
    return comparedText(one.path, other.path) || one.line - other.line || first - second
  }

/**
 * Indexes the marks of a rendering by file and line.
 * @param marks the marks, numbered by their position.
 * @returns the marked blocks of each file, sorted by line.
 */
export const indexed = (marks: readonly Mark[]): Located => {
  const order: readonly number[] = [...marks.keys()].sort(comparedMarks(marks))
  const pathAt = (position: number): string => marks[order[position] ?? -1]?.path ?? ''
  const starts: readonly number[] = order.flatMap((_: number, position: number): readonly number[] =>
    position === 0 || pathAt(position) !== pathAt(position - 1) ? [position] : [],
  )
  return new Map(
    starts.map((start: number, at: number): readonly [string, readonly Entry[]] => [
      pathAt(start),
      order
        .slice(start, starts[at + 1] ?? order.length)
        .map((index: number): Entry => ({ line: marks[index]?.line ?? 0, index })),
    ]),
  )
}

/**
 * Finds the last block of a file that starts at or before a line.
 * @param entries the marked blocks of the file, sorted by line.
 * @param line the line.
 * @returns the position of the block among the entries, or -1 when every block starts after the line.
 */
export const lastAtOrBefore = (entries: readonly Entry[], line: number): number =>
  lastPassing(entries, (entry: Entry): boolean => entry.line <= line)

/**
 * Gives the marked blocks of one file.
 * @param located the index of a rendering.
 * @param path the file.
 * @returns the blocks, sorted by line, and none for a file the rendering holds nothing of.
 */
export const entriesOf = (located: Located, path: string): readonly Entry[] => located.get(path) ?? []

/**
 * Gives the mark of the block holding a line, which is the last block of its file starting at or before it.
 * @param located the index of a rendering.
 * @param path the file.
 * @param line the line.
 * @returns the mark, or -1 when no block holds the line.
 */
export const markAt = (located: Located, path: string, line: number): number => {
  const entries: readonly Entry[] = entriesOf(located, path)
  return entries[lastAtOrBefore(entries, line)]?.index ?? -1
}

/**
 * Gives the block after the one holding a line.
 * @param located the index of a rendering.
 * @param path the file.
 * @param line the line.
 * @returns the first block of the file starting after the line, if any.
 */
export const followingAfter = (located: Located, path: string, line: number): Entry | undefined => {
  const entries: readonly Entry[] = entriesOf(located, path)
  return entries[lastAtOrBefore(entries, line) + 1]
}

/**
 * Gives the mark of the block holding a run of changed lines. Blank lines, anchors, attribute lists,
 * block titles, and comments open the block after them, so a run starting with them leaves the block
 * before it untouched and is held by the block of its first line of content. A run of nothing else is
 * held by the next block when it names an anchor, attributes, or a title, since those belong to that
 * block even across lines left as they were, and otherwise by the block its first line falls in.
 * @param located the index of a rendering.
 * @param change the run.
 * @returns the mark of the holding block, or -1 when no block holds the run.
 */
export const holderOf = (located: Located, change: Change): number => {
  const content: number = change.now.findIndex((line: string): boolean => !LEADING.test(line))
  const lead: number = content === -1 ? change.now.length : content
  if (lead < change.count) {
    return markAt(located, change.path, change.line + lead)
  }
  const following: Entry | undefined = followingAfter(located, change.path, change.line + change.count - 1)
  return following !== undefined && change.now.some((line: string): boolean => OPENING.test(line))
    ? following.index
    : markAt(located, change.path, change.line)
}

/**
 * Gives the marks of the blocks holding a run of added or changed lines: the block holding its first
 * line of content and every block starting within it.
 * @param located the index of a rendering.
 * @param change the run.
 * @returns the marks, with -1 standing for a holder the rendering lacks.
 */
export const marksWithin = (located: Located, change: Change): readonly number[] => {
  const last: number = change.line + change.count - 1
  return [
    ...entriesOf(located, change.path)
      .filter((entry: Entry): boolean => entry.line > change.line && entry.line <= last)
      .map((entry: Entry): number => entry.index),
    holderOf(located, change),
  ]
}
