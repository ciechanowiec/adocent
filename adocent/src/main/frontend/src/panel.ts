// The findings panel, the badge that opens it, and the message shown before the first rendering.

import type { Page } from './page.js'
import type { Finding, Lint, WatchState } from './state.js'

/** What the badge and the message say, read from the session. */
export interface Status {
  readonly state: WatchState | undefined
  readonly stopped: boolean
  readonly connected: boolean
  readonly showing: boolean
}

/**
 * Tells whether the findings shown belong to a state older than the rendering shown.
 * @param state the last state received.
 * @returns whether the findings are stale.
 */
export const isStale = (state: WatchState | undefined): boolean =>
  state?.lint !== undefined && state.lint.update !== state.rendering?.update

const counted = (findings: readonly Finding[], severity: string): number =>
  findings.filter((finding: Finding): boolean => finding.severity === severity).length

const empty = (doc: Document, text: string): HTMLLIElement => {
  const entry: HTMLLIElement = doc.createElement('li')
  entry.setAttribute('class', 'adocent-empty')
  entry.replaceChildren(text)
  return entry
}

const span = (doc: Document, className: string, text: string): HTMLSpanElement => {
  const element: HTMLSpanElement = doc.createElement('span')
  element.setAttribute('class', className)
  element.replaceChildren(text)
  return element
}

const item = (doc: Document, finding: Finding, onReveal: ((finding: Finding) => void) | undefined): HTMLLIElement => {
  const entry: HTMLLIElement = doc.createElement('li')
  entry.setAttribute('class', `adocent-finding adocent-finding-${finding.severity}`)
  entry.append(
    span(doc, 'adocent-finding-dot', ''),
    span(doc, 'adocent-finding-message', finding.message),
    span(
      doc,
      'adocent-finding-where',
      `${finding.path}:${String(finding.line)}:${String(finding.column)}  ${finding.severity}  ${finding.rule}`,
    ),
  )
  if (onReveal === undefined) {
    entry.classList.add('adocent-unplaced')
    entry.setAttribute('title', 'No block of the preview holds this line')
  } else {
    entry.addEventListener('click', (): void => {
      onReveal(finding)
    })
  }
  return entry
}

const lintTitle = (lint: Lint): string =>
  `${String(counted(lint.findings, 'error'))} errors, ${String(counted(lint.findings, 'warning'))} warnings`

/**
 * Lists the findings of the last lint in the panel.
 * @param page the elements of the page.
 * @param state the last state received.
 * @param revealing what a click on a finding does, or nothing for a finding no block of the preview holds.
 */
export const listed = (
  page: Page,
  state: WatchState | undefined,
  revealing: (finding: Finding) => ((finding: Finding) => void) | undefined,
): void => {
  const doc: Document = page.list.ownerDocument
  const lint: Lint | undefined = state?.lint
  page.panel.classList.toggle('adocent-stale', isStale(state) || state?.linting === true)
  if (lint === undefined) {
    page.list.replaceChildren(empty(doc, state?.linting === true ? 'Linting...' : 'No lint has finished yet.'))
    page.panelTitle.replaceChildren('Findings')
    return
  }
  page.panelTitle.replaceChildren(lintTitle(lint))
  page.list.replaceChildren(
    ...(lint.findings.length === 0
      ? [empty(doc, 'Lint found nothing.')]
      : lint.findings.map((finding: Finding): HTMLLIElement => item(doc, finding, revealing(finding)))),
  )
}

/**
 * Opens or closes the panel.
 * @param page the elements of the page.
 * @param isOpen whether the panel is open.
 */
export const panelShown = (page: Page, isOpen: boolean): void => {
  page.panel.toggleAttribute('hidden', !isOpen)
  page.panel.parentElement?.classList.toggle('adocent-open', isOpen)
  page.badge.setAttribute('aria-expanded', String(isOpen))
}

const count = (doc: Document, findings: readonly Finding[], severity: string): HTMLSpanElement => {
  const amount: number = counted(findings, severity)
  return span(
    doc,
    amount > 0 ? `adocent-count-${severity}` : '',
    `${String(amount)} ${severity}${amount === 1 ? '' : 's'}`,
  )
}

const progress = (badge: HTMLButtonElement, state: WatchState): string => {
  badge.classList.toggle('adocent-busy', state.updating || state.linting)
  if (state.failure !== undefined) {
    badge.classList.add('adocent-failed')
    return `Update failed: ${state.failure}`
  }
  if (state.lintFailure !== undefined && !state.linting) {
    badge.classList.add('adocent-failed')
    return `Lint failed: ${state.lintFailure}`
  }
  if (state.updating) {
    return 'Updating'
  }
  return state.linting ? 'Linting' : 'Watching'
}

const activity = (badge: HTMLButtonElement, status: Status): string => {
  if (status.stopped) {
    badge.classList.add('adocent-stopped')
    return 'Watch stopped'
  }
  if (status.state === undefined) {
    return 'Connecting...'
  }
  return status.connected ? progress(badge, status.state) : 'Reconnecting...'
}

/**
 * Says on the badge what the watch run is doing, when the rendering shown was made, and how many findings it has.
 * @param page the elements of the page.
 * @param status the session.
 */
export const described = (page: Page, status: Status): void => {
  const { badge }: Page = page
  const doc: Document = badge.ownerDocument
  badge.setAttribute('class', 'adocent-badge')
  const parts: readonly (Node | string)[] = [
    activity(badge, status),
    ...(status.state?.rendering === undefined ? [] : [` · Updated ${status.state.rendering.at}`]),
    ...(status.state?.lint === undefined
      ? []
      : [
          ' · ',
          count(doc, status.state.lint.findings, 'error'),
          ', ',
          count(doc, status.state.lint.findings, 'warning'),
        ]),
  ]
  badge.replaceChildren(...parts)
  badge.setAttribute('title', badge.textContent)
}

const messageOf = (status: Status): string => {
  if (status.stopped) {
    return 'Watch stopped before the first rendering.'
  }
  if (status.state?.failure !== undefined) {
    return `The document did not render:\n${status.state.failure}`
  }
  return `Rendering ${status.state?.document ?? 'the document'}...`
}

/**
 * Shows the message standing in for the rendering until the first one is shown.
 * @param page the elements of the page.
 * @param status the session.
 */
export const noted = (page: Page, status: Status): void => {
  page.message.toggleAttribute('hidden', status.showing)
  if (status.showing) {
    return
  }
  page.message.classList.toggle('adocent-failed', status.state?.failure !== undefined)
  page.message.replaceChildren(messageOf(status))
}
