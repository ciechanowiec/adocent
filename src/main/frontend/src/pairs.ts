// The lines of a run as the card shows them. A line as it was pairs with a line now when the two read as
// one edited line, and the pairs keep the order of both sides, chosen so that they keep the most text in
// common. A line inserted or removed among edited lines then leaves the lines around it paired with
// their own edits rather than with their neighbours. Each pair stands together, the line as it was above
// the line as it is, and a line left unpaired stands alone where it falls.

import { isKeptEnough, type Part, type Worded, worded, wordsOf } from './words.js'

/** One line of a run as the card shows it, with its parts when it pairs with a line of the other side. */
export interface Shown {
  readonly isNow: boolean
  readonly text: string
  readonly parts: readonly Part[] | undefined
}

type Table = readonly (readonly number[])[]

const indices = (length: number): readonly number[] => Array.from({ length }, (_: unknown, at: number): number => at)

// Orders words by their UTF-16 code units, in which only equal words compare equal.
const byCodeUnit = (first: string, second: string): number => Number(first > second) - Number(first < second)

// How many times a line holds each of its words, counted over the words in sorted order, where every
// word stands in one run.
const counted = (line: string): ReadonlyMap<string, number> => {
  const sorted: readonly string[] = wordsOf(line).toSorted(byCodeUnit)
  const starts: readonly number[] = indices(sorted.length).filter(
    (at: number): boolean => at === 0 || sorted[at] !== sorted[at - 1],
  )
  return new Map(
    starts.map((start: number, at: number): readonly [string, number] => [
      sorted[start] ?? '',
      (starts[at + 1] ?? sorted.length) - start,
    ]),
  )
}

// The characters two lines hold in common, whatever their order, which no comparison along their order
// exceeds. It costs one look-up for each word of a line, so every pair of a run can be weighed.
const common = (was: ReadonlyMap<string, number>, now: ReadonlyMap<string, number>): number =>
  [...was].reduce(
    (total: number, [word, times]: readonly [string, number]): number =>
      total + Math.min(times, now.get(word) ?? 0) * word.length,
    0,
  )

// gains[i][j] is the text line i as it was and line j now keep in common, or zero when the two keep too
// little to read as one edited line.
const gainsOf = (was: readonly string[], now: readonly string[]): Table => {
  const oldCounts: readonly ReadonlyMap<string, number>[] = was.map(
    (line: string): ReadonlyMap<string, number> => counted(line),
  )
  const newCounts: readonly ReadonlyMap<string, number>[] = now.map(
    (line: string): ReadonlyMap<string, number> => counted(line),
  )
  return was.map((before: string, oldAt: number): readonly number[] =>
    now.map((after: string, newAt: number): number => {
      const kept: number = common(oldCounts[oldAt] ?? new Map(), newCounts[newAt] ?? new Map())
      return isKeptEnough(kept, before, after) ? kept : 0
    }),
  )
}

const cell = (table: Table, oldAt: number, newAt: number): number => table[oldAt]?.[newAt] ?? 0

// best[i][j] is the most text the pairs of the lines from i as it was and from j now keep in common. A
// row depends only on the row below it and on the cells to its right, so the rows are built from the
// last up and each row from its end.
const bestOf = (gains: Table, oldCount: number, newCount: number): Table =>
  indices(oldCount).reduceRight<Table>(
    (below: Table, oldAt: number): Table => {
      const row: readonly number[] = indices(newCount).reduceRight<readonly number[]>(
        (right: readonly number[], newAt: number): readonly number[] => {
          const gain: number = cell(gains, oldAt, newAt)
          const paired: number = gain > 0 ? gain + cell(below, 0, newAt + 1) : 0
          return [Math.max(cell(below, 0, newAt), right[0] ?? 0, paired), ...right]
        },
        [0],
      )
      return [row, ...below]
    },
    [indices(newCount + 1).map((): number => 0)],
  )

interface Walk {
  readonly shown: readonly Shown[]
  readonly oldAt: number
  readonly newAt: number
}

const alone = (text: string, isNow: boolean): Shown => ({ isNow, text, parts: undefined })

const pairShown = (before: string, after: string): readonly Shown[] => {
  const result: Worded | undefined = worded(before, after)
  return [
    { isNow: false, text: before, parts: result?.was },
    { isNow: true, text: after, parts: result?.now },
  ]
}

interface Sides {
  readonly was: readonly string[]
  readonly now: readonly string[]
  readonly gains: Table
  readonly best: Table
}

// One step along the pairs that keep the most: a pair, or a line of one side alone. A line as it was
// goes before a line now when either would do, so removed lines stand above the lines added in their place.
const stepped = (walk: Walk, sides: Sides): Walk => {
  const { oldAt, newAt }: Walk = walk
  const before: string | undefined = sides.was[oldAt]
  const after: string | undefined = sides.now[newAt]
  if (before === undefined) {
    return after === undefined ? walk : { ...walk, shown: [...walk.shown, alone(after, true)], newAt: newAt + 1 }
  }
  if (after === undefined) {
    return { ...walk, shown: [...walk.shown, alone(before, false)], oldAt: oldAt + 1 }
  }
  const here: number = cell(sides.best, oldAt, newAt)
  const gain: number = cell(sides.gains, oldAt, newAt)
  if (gain > 0 && here === gain + cell(sides.best, oldAt + 1, newAt + 1)) {
    return { shown: [...walk.shown, ...pairShown(before, after)], oldAt: oldAt + 1, newAt: newAt + 1 }
  }
  return here === cell(sides.best, oldAt + 1, newAt)
    ? { ...walk, shown: [...walk.shown, alone(before, false)], oldAt: oldAt + 1 }
    : { ...walk, shown: [...walk.shown, alone(after, true)], newAt: newAt + 1 }
}

/**
 * Pairs the lines of a run as it was with its lines now, in the order the card shows them.
 * @param was the lines as they were.
 * @param now the lines as they are.
 * @returns every line of both sides once, each pair together, with the words that differ in a pair marked.
 */
export const pairedLines = (was: readonly string[], now: readonly string[]): readonly Shown[] => {
  const gains: Table = gainsOf(was, now)
  const sides: Sides = { was, now, gains, best: bestOf(gains, was.length, now.length) }
  // Every step moves past a line of one side at least, so no walk takes more steps than both sides hold.
  return indices(was.length + now.length).reduce<Walk>((walk: Walk): Walk => stepped(walk, sides), {
    shown: [],
    oldAt: 0,
    newAt: 0,
  }).shown
}
