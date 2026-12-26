// Which block of a new rendering stands in for a block of the rendering shown so far. Blocks are told
// apart only by their signatures, so a text held by several blocks is matched occurrence by occurrence.

/** A block told apart from every other block by its signature. */
interface Signature {
  readonly signature: string
}

/** A block of the rendering shown so far and the block of the new rendering standing in its place. */
export interface Anchor<T extends Signature> {
  readonly entry: T
  readonly match: T
}

/**
 * Finds the block the new rendering keeps in place: the block at the top of the screen, or the nearest
 * block above it whose text the new rendering still holds, matched to the same occurrence of that text.
 * @param previous the blocks of the rendering shown so far.
 * @param next the blocks of the new rendering.
 * @param start the position of the block at the top of the screen, -1 for none.
 * @returns the block and its counterpart, or nothing when no block from the top up has one.
 */
export const anchorOf = <T extends Signature>(
  previous: readonly T[],
  next: readonly T[],
  start: number,
): Anchor<T> | undefined => {
  const entry: T | undefined = previous
    .slice(0, start + 1)
    .findLast((candidate: T): boolean => next.some((found: T): boolean => found.signature === candidate.signature))
  // Without an entry nothing is the same, so nothing matches either.
  const isSame = (found: T): boolean => found.signature === entry?.signature
  const matches: readonly T[] = next.filter((found: T): boolean => isSame(found))
  const occurrence: number = Math.max(
    previous.filter((found: T): boolean => isSame(found)).findIndex((found: T): boolean => found === entry),
    0,
  )
  // The same occurrence of the text, or the last one when the new rendering holds it fewer times.
  const match: T | undefined = matches[occurrence] ?? matches.at(-1)
  return entry === undefined || match === undefined ? undefined : { entry, match }
}
