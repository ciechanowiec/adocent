// A changed line is compared word by word with the line it replaced, unless the two keep too little
// in common to read as one edited line or are too long to compare at once.

/** A stretch of a line, kept by both lines or differing between them. */
export interface Part {
  readonly text: string
  readonly changed: boolean
}

/** A line as it was and the line now in its place, each split into parts. */
export interface Worded {
  readonly was: readonly Part[]
  readonly now: readonly Part[]
}

const WORD: RegExp = /[\p{L}\p{N}_]+|\s+|[^\p{L}\p{N}_\s]/gu

const SPACING: RegExp = /^\s+$/u

const WORD_PAIRS_MAX: number = 250_000

const WORD_KEPT_MIN: number = 0.4

interface Walked {
  readonly was: readonly Part[]
  readonly now: readonly Part[]
  readonly kept: number
}

const joinedPart = (parts: readonly Part[], text: string, isChanged: boolean): readonly Part[] => {
  const last: Part | undefined = parts.at(-1)
  return last?.changed === isChanged
    ? [...parts.slice(0, -1), { text: last.text + text, changed: isChanged }]
    : [...parts, { text, changed: isChanged }]
}

// shared[i * width + j] is the number of words shared by the words from i of was and from j of now.
// Every cell depends on cells written before it, and a table over the words of two whole lines is too
// large to copy for every cell, so the table is filled in place and handed out only once it is full.
const sharedWords = (was: readonly string[], now: readonly string[]): Uint32Array => {
  const width: number = now.length + 1
  const shared: Uint32Array = new Uint32Array((was.length + 1) * width)
  const cell = (oldAt: number, newAt: number): number => shared[oldAt * width + newAt] ?? 0
  const rows: readonly number[] = Array.from(
    { length: was.length },
    (_: unknown, at: number): number => was.length - 1 - at,
  )
  const columns: readonly number[] = Array.from(
    { length: now.length },
    (_: unknown, at: number): number => now.length - 1 - at,
  )
  for (const oldAt of rows) {
    for (const newAt of columns) {
      const value: number =
        was[oldAt] === now[newAt]
          ? cell(oldAt + 1, newAt + 1) + 1
          : Math.max(cell(oldAt + 1, newAt), cell(oldAt, newAt + 1))
      // eslint-disable-next-line functional/immutable-data -- the table is filled in place before anything reads it
      shared[oldAt * width + newAt] = value
    }
  }
  return shared
}

interface Walk extends Walked {
  readonly oldAt: number
  readonly newAt: number
}

const kept = (walk: Walk, word: string): Walk => ({
  was: joinedPart(walk.was, word, false),
  now: joinedPart(walk.now, word, false),
  kept: walk.kept + word.length,
  oldAt: walk.oldAt + 1,
  newAt: walk.newAt + 1,
})

const dropped = (walk: Walk, word: string): Walk => ({
  ...walk,
  was: joinedPart(walk.was, word, true),
  oldAt: walk.oldAt + 1,
})

const added = (walk: Walk, word: string): Walk => ({
  ...walk,
  now: joinedPart(walk.now, word, true),
  newAt: walk.newAt + 1,
})

// One step along the longest run of shared words: a word both lines keep, or a word of one line only.
const stepped = (walk: Walk, was: readonly string[], now: readonly string[], shared: Uint32Array): Walk => {
  const before: string | undefined = was[walk.oldAt]
  const after: string | undefined = now[walk.newAt]
  if (before === undefined) {
    return added(walk, after ?? '')
  }
  if (before === after) {
    return kept(walk, before)
  }
  const width: number = now.length + 1
  const sharedDropping: number = shared[(walk.oldAt + 1) * width + walk.newAt] ?? 0
  const sharedAdding: number = shared[walk.oldAt * width + walk.newAt + 1] ?? 0
  return after === undefined || sharedDropping >= sharedAdding ? dropped(walk, before) : added(walk, after)
}

// The longest run of words two lines share, walked into the parts of each, with the number of
// characters the two keep. Every step moves past a word of one line at least, so no walk takes more
// steps than the two lines hold words.
const walked = (was: readonly string[], now: readonly string[]): Walked => {
  const shared: Uint32Array = sharedWords(was, now)
  const start: Walk = { was: [], now: [], kept: 0, oldAt: 0, newAt: 0 }
  return Array.from({ length: was.length + now.length }).reduce<Walk>(
    (walk: Walk): Walk => (walk.oldAt < was.length || walk.newAt < now.length ? stepped(walk, was, now, shared) : walk),
    start,
  )
}

// A differing part joins the differing part before it, and so does spacing kept between two differing parts.
const isJoining = (part: Part, next: Part | undefined): boolean =>
  part.changed || (next?.changed === true && SPACING.test(part.text))

/**
 * Joins two differing parts across the spacing kept between them, so one edit reads as one mark.
 * @param parts the parts of one line.
 * @returns the parts, with each differing run and the spacing inside it joined into one.
 */
export const bridged = (parts: readonly Part[]): readonly Part[] =>
  parts.reduce<readonly Part[]>((joined: readonly Part[], part: Part, index: number): readonly Part[] => {
    const last: Part | undefined = joined.at(-1)
    return last?.changed === true && isJoining(part, parts[index + 1])
      ? [...joined.slice(0, -1), { text: last.text + part.text, changed: true }]
      : [...joined, { text: part.text, changed: part.changed }]
  }, [])

/**
 * Splits a line as it was and the line now in its place into the parts both keep and the parts that
 * differ, along the longest run of words they share.
 * @param before the line as it was.
 * @param after the line now in its place.
 * @returns the parts of both lines, or nothing when they share too little or are too long to compare.
 */
export const worded = (before: string, after: string): Worded | undefined => {
  const was: readonly string[] = before.match(WORD) ?? []
  const now: readonly string[] = after.match(WORD) ?? []
  if (was.length === 0 || now.length === 0 || was.length * now.length > WORD_PAIRS_MAX) {
    return undefined
  }
  const result: Walked = walked(was, now)
  if (result.kept < WORD_KEPT_MIN * Math.max(before.length, after.length)) {
    return undefined
  }
  return { was: bridged(result.was), now: bridged(result.now) }
}
