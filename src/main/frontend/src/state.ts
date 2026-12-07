// The state adocent watch sends with every event, read from its JSON without trusting the shape it
// arrives in. A field of the wrong type reads as absent, so a malformed state shows as an empty one
// rather than stopping the page.

/** One finding of a lint, as the machine answer of a lint run states it. */
export interface Finding {
  readonly path: string
  readonly line: number
  readonly column: number
  readonly severity: string
  readonly rule: string
  readonly message: string
}

/** One run of source lines that differs from the last commit. */
export interface Change {
  readonly path: string
  readonly line: number
  readonly count: number
  readonly removed: number
  readonly was: readonly string[]
  readonly now: readonly string[]
}

/** The source location of one marked block: the file and the line the block was converted from. */
export interface Mark {
  readonly path: string
  readonly line: number
}

/**
 * One image whose file differs from the last commit: the file, the address it is served at as it is, the
 * address it is served at as it was when the last commit holds it, and the macros that show it.
 */
export interface PictureChange {
  readonly path: string
  readonly now: string
  readonly was: string | undefined
  readonly added: boolean
  readonly uses: readonly Mark[]
}

/** One rendering of the document, as the page loads it. */
export interface Rendering {
  readonly update: number
  readonly url: string
  readonly at: string
  readonly marks: readonly Mark[]
  readonly changes: readonly Change[]
  readonly pictures: readonly PictureChange[]
}

/** The findings of one lint, and the update whose state was linted. */
export interface Lint {
  readonly update: number
  readonly findings: readonly Finding[]
}

/** Everything the page shows, as one event states it. */
export interface WatchState {
  readonly document: string
  readonly rendering: Rendering | undefined
  readonly updating: boolean
  readonly failure: string | undefined
  readonly linting: boolean
  readonly lint: Lint | undefined
  readonly lintFailure: string | undefined
  readonly stopped: boolean
}

type Fields = Readonly<Record<string, unknown>>

const isFields = (value: unknown): value is Fields =>
  typeof value === 'object' && value !== null && !Array.isArray(value)

const isList = (value: unknown): value is readonly unknown[] => Array.isArray(value)

const isText = (value: unknown): value is string => typeof value === 'string'

const fieldsOf = (value: unknown): Fields => (isFields(value) ? value : {})

const listOf = (value: unknown): readonly unknown[] => (isList(value) ? value : [])

const optionalText = (fields: Fields, key: string): string | undefined => {
  const value: unknown = fields[key]
  return isText(value) ? value : undefined
}

const textOf = (fields: Fields, key: string): string => optionalText(fields, key) ?? ''

const numberOf = (value: unknown): number => (typeof value === 'number' ? value : 0)

const linesOf = (value: unknown): readonly string[] => listOf(value).filter(isText)

const finding = (value: unknown): Finding => {
  const fields: Fields = fieldsOf(value)
  return {
    path: textOf(fields, 'path'),
    line: numberOf(fields['line']),
    column: numberOf(fields['column']),
    severity: textOf(fields, 'severity'),
    rule: textOf(fields, 'rule'),
    message: textOf(fields, 'message'),
  }
}

const change = (value: unknown): Change => {
  const fields: Fields = fieldsOf(value)
  return {
    path: textOf(fields, 'path'),
    line: numberOf(fields['line']),
    count: numberOf(fields['count']),
    removed: numberOf(fields['removed']),
    was: linesOf(fields['was']),
    now: linesOf(fields['now']),
  }
}

// A mark arrives as a pair of its path and its line, and its position in the list is its number.
const mark = (value: unknown): Mark => {
  const [path, line]: readonly unknown[] = listOf(value)
  return { path: isText(path) ? path : '', line: numberOf(line) }
}

const picture = (value: unknown): PictureChange => {
  const fields: Fields = fieldsOf(value)
  return {
    path: textOf(fields, 'path'),
    now: textOf(fields, 'now'),
    was: optionalText(fields, 'was'),
    added: fields['added'] === true,
    uses: listOf(fields['uses']).map((entry: unknown): Mark => mark(entry)),
  }
}

const rendering = (value: unknown): Rendering | undefined => {
  if (!isFields(value)) {
    return undefined
  }
  return {
    update: numberOf(value['update']),
    url: textOf(value, 'url'),
    at: textOf(value, 'at'),
    marks: listOf(value['marks']).map((entry: unknown): Mark => mark(entry)),
    changes: listOf(value['changes']).map((entry: unknown): Change => change(entry)),
    pictures: listOf(value['pictures']).map((entry: unknown): PictureChange => picture(entry)),
  }
}

const lint = (value: unknown): Lint | undefined => {
  if (!isFields(value)) {
    return undefined
  }
  return {
    update: numberOf(value['update']),
    findings: listOf(value['findings']).map((entry: unknown): Finding => finding(entry)),
  }
}

/**
 * Reads one state from the text of the event that carried it.
 * @param text the JSON the watch run sent.
 * @returns the state, with every field of the wrong type read as absent.
 */
export const decoded = (text: string): WatchState => {
  const parsed: unknown = JSON.parse(text)
  const fields: Fields = fieldsOf(parsed)
  return {
    document: textOf(fields, 'document'),
    rendering: rendering(fields['rendering']),
    updating: fields['updating'] === true,
    failure: optionalText(fields, 'failure'),
    linting: fields['linting'] === true,
    lint: lint(fields['lint']),
    lintFailure: optionalText(fields, 'lintFailure'),
    stopped: fields['stopped'] === true,
  }
}
