// Searches over sorted lists, which tell where a value stands among many without a pass over all of them.

const HALF: number = 2

/**
 * Compares two texts by their UTF-16 code units, as the default sort of an array of texts does.
 * @param first the first text.
 * @param second the second text.
 * @returns a negative number, zero, or a positive number as the first sorts before, with, or after the second.
 */
export const comparedText = (first: string, second: string): number => {
  if (first === second) {
    return 0
  }
  return first < second ? -1 : 1
}

/**
 * Finds the last position of a sorted list whose value passes a test that holds for a prefix of the list.
 * @param values the list.
 * @param isPassing whether a value passes.
 * @returns the last passing position, or -1 when none passes.
 */
export const lastPassing = <T>(values: readonly T[], isPassing: (value: T) => boolean): number => {
  const search = (low: number, high: number, found: number): number => {
    if (low > high) {
      return found
    }
    const middle: number = Math.floor((low + high) / HALF)
    // The value at the middle, tested where it stands without reading past the end of the list.
    const isMiddlePassing: boolean = values.slice(middle, middle + 1).some((value: T): boolean => isPassing(value))
    return isMiddlePassing ? search(middle + 1, high, middle) : search(low, middle - 1, found)
  }
  return search(0, values.length - 1, -1)
}

/**
 * Counts how many times a text occurs in a sorted list of texts.
 * @param sorted the texts, sorted by their code units.
 * @param text the text to count.
 * @returns the number of occurrences.
 */
export const occurrences = (sorted: readonly string[], text: string): number =>
  lastPassing(sorted, (value: string): boolean => value <= text) -
  lastPassing(sorted, (value: string): boolean => value < text)

interface Placed {
  readonly text: string
  readonly position: number
}

/**
 * Numbers each text by the times it occurred before it in the list: zero for a first occurrence, one for
 * a second, and so on.
 * @param texts the texts, in their order.
 * @returns the occurrence number of each text, at its position.
 */
export const ranked = (texts: readonly string[]): readonly number[] => {
  const order: readonly Placed[] = texts
    .map((text: string, position: number): Placed => ({ text, position }))
    .sort(
      (first: Placed, second: Placed): number =>
        comparedText(first.text, second.text) || first.position - second.position,
    )
  const sorted: readonly string[] = order.map((placed: Placed): string => placed.text)
  return order
    .map((placed: Placed, at: number): readonly [number, number] => [
      placed.position,
      at - lastPassing(sorted, (value: string): boolean => value < placed.text) - 1,
    ])
    .sort((first: readonly [number, number], second: readonly [number, number]): number => first[0] - second[0])
    .map(([, rank]: readonly [number, number]): number => rank)
}
