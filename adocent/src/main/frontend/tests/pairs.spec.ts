import { describe, expect, it } from 'vitest'
import { pairedLines, type Shown } from '@/pairs.js'

// Each line as the card shows it: its sign, its text, and the parts of it that differ, in brackets.
const read = (lines: readonly Shown[]): readonly string[] =>
  lines.map((line: Shown): string => {
    const sign: string = line.isNow ? '+' : '-'
    const parts: string =
      line.parts
        ?.map((part: { readonly text: string; readonly changed: boolean }): string =>
          part.changed ? `[${part.text}]` : part.text,
        )
        .join('') ?? '(whole)'
    return `${sign}${line.text} ${parts}`
  })

describe('pairedLines', () => {
  it('pairs edited lines in order, each above its edit', () => {
    expect(read(pairedLines(['The quick fox', 'jumps over it'], ['The slow fox', 'jumps past it']))).toStrictEqual([
      '-The quick fox The [quick] fox',
      '+The slow fox The [slow] fox',
      '-jumps over it jumps [over] it',
      '+jumps past it jumps [past] it',
    ])
  })

  it('pairs edited lines with their edits around a line inserted before them', () => {
    expect(
      read(
        pairedLines(
          ['An agent works in the project.', 'An agent uses the board.'],
          ['An agent is a tool.', 'An xref agent works in the project.', 'An xref agent uses the board.'],
        ),
      ),
    ).toStrictEqual([
      '+An agent is a tool. (whole)',
      '-An agent works in the project. An agent works in the project.',
      '+An xref agent works in the project. An [xref ]agent works in the project.',
      '-An agent uses the board. An agent uses the board.',
      '+An xref agent uses the board. An [xref ]agent uses the board.',
    ])
  })

  it('pairs edited lines with their edits around a line inserted between and after them', () => {
    expect(
      read(
        pairedLines(['First line here', 'Second line here'], ['First line now', 'Inserted', 'Second line now', 'End']),
      ),
    ).toStrictEqual([
      '-First line here First line [here]',
      '+First line now First line [now]',
      '+Inserted (whole)',
      '-Second line here Second line [here]',
      '+Second line now Second line [now]',
      '+End (whole)',
    ])
  })

  it('leaves a removed line alone where it stood among edited lines', () => {
    expect(
      read(pairedLines(['First line here', 'Removed', 'Second line here'], ['First line now', 'Second line now'])),
    ).toStrictEqual([
      '-First line here First line [here]',
      '+First line now First line [now]',
      '-Removed (whole)',
      '-Second line here Second line [here]',
      '+Second line now Second line [now]',
    ])
  })

  it('pairs a line with the line that keeps the most of it', () => {
    expect(read(pairedLines(['shared words here x'], ['shared words here why', 'shared words here x']))).toStrictEqual([
      '+shared words here why (whole)',
      '-shared words here x shared words here x',
      '+shared words here x shared words here x',
    ])
  })

  it('shows removed lines above added lines when no line pairs', () => {
    expect(read(pairedLines(['alpha beta', 'gamma'], ['one two', 'three']))).toStrictEqual([
      '-alpha beta (whole)',
      '-gamma (whole)',
      '+one two (whole)',
      '+three (whole)',
    ])
  })

  it('pairs lines that hold the same words in another order, without marking words', () => {
    expect(read(pairedLines(['alpha,beta,gamma'], ['gamma,beta,alpha']))).toStrictEqual([
      '-alpha,beta,gamma (whole)',
      '+gamma,beta,alpha (whole)',
    ])
  })

  it('leaves empty lines unpaired', () => {
    expect(read(pairedLines([''], ['']))).toStrictEqual(['- (whole)', '+ (whole)'])
  })

  it('shows only the side a run holds', () => {
    expect(read(pairedLines([], ['added', 'lines']))).toStrictEqual(['+added (whole)', '+lines (whole)'])
    expect(read(pairedLines(['removed'], []))).toStrictEqual(['-removed (whole)'])
    expect(pairedLines([], [])).toStrictEqual([])
  })

  it('pairs the longest runs a card is sent, line for line', () => {
    const was: readonly string[] = Array.from(
      { length: 40 },
      (_: unknown, at: number): string => `Line ${String(at)} as it was`,
    )
    const now: readonly string[] = Array.from(
      { length: 40 },
      (_: unknown, at: number): string => `Line ${String(at)} as it is`,
    )
    const shown: readonly Shown[] = pairedLines(was, now)
    expect(shown).toHaveLength(80)
    expect(shown.every((line: Shown): boolean => line.parts !== undefined)).toBe(true)
    expect(read(shown).slice(-2)).toStrictEqual([
      '-Line 39 as it was Line 39 as it [was]',
      '+Line 39 as it is Line 39 as it [is]',
    ])
  })
})
