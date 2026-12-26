import { describe, expect, it } from 'vitest'
import { type Page, pageOf } from '@/page.js'
import { described, isStale, listed, noted, panelShown, type Status } from '@/panel.js'
import { decoded, type Finding, type WatchState } from '@/state.js'
import { type Log, laidOutPage, logged } from './support.js'

const state = (fields: Readonly<Record<string, unknown>>): WatchState =>
  decoded(JSON.stringify({ document: 'guide.adoc', updating: false, linting: false, stopped: false, ...fields }))

const rendering: Readonly<Record<string, unknown>> = {
  update: 2,
  url: '/guide.html',
  at: '12:00:01',
  marks: [],
  changes: [],
}

const finding = (severity: string, line: number): Readonly<Record<string, unknown>> => ({
  path: 'guide.adoc',
  line,
  column: 4,
  severity,
  rule: 'Rule.Id',
  message: `Message ${String(line)}`,
})

const page = (): Page => {
  laidOutPage()
  return pageOf(document)
}

const status = (watched: WatchState | undefined, overrides: Partial<Status> = {}): Status => ({
  state: watched,
  stopped: false,
  connected: true,
  showing: false,
  ...overrides,
})

const badge = (watched: WatchState | undefined, overrides: Partial<Status> = {}): HTMLButtonElement => {
  const shown: Page = page()
  described(shown, status(watched, overrides))
  return shown.badge
}

const message = (watched: WatchState | undefined, overrides: Partial<Status> = {}): HTMLElement => {
  const shown: Page = page()
  noted(shown, status(watched, overrides))
  return shown.message
}

describe('isStale', () => {
  it('tells findings of an older update than the rendering shown', () => {
    expect(isStale(state({ rendering, lint: { update: 1, findings: [] } }))).toBe(true)
    expect(isStale(state({ lint: { update: 1, findings: [] } }))).toBe(true)
    expect(isStale(state({ rendering, lint: { update: 2, findings: [] } }))).toBe(false)
    expect(isStale(state({ rendering }))).toBe(false)
    expect(isStale(undefined)).toBe(false)
  })
})

describe('listed', () => {
  it('lists every finding, revealing the placed ones on a click and naming the others unplaced', () => {
    const shown: Page = page()
    const revealed: Log = logged()
    listed(
      shown,
      state({ rendering, lint: { update: 2, findings: [finding('error', 3), finding('warning', 9)] } }),
      (found: Finding): ((found: Finding) => void) | undefined =>
        found.line === 3
          ? (chosen: Finding): void => {
              revealed.record(chosen.message)
            }
          : undefined,
    )
    expect(shown.panelTitle.textContent).toBe('1 errors, 1 warnings')
    const items: readonly Element[] = [...shown.list.children]
    expect(items.map((item: Element): string => item.className)).toStrictEqual([
      'adocent-finding adocent-finding-error',
      'adocent-finding adocent-finding-warning adocent-unplaced',
    ])
    expect(items[0]?.textContent).toBe('Message 3guide.adoc:3:4  error  Rule.Id')
    expect(items[1]?.getAttribute('title')).toBe('No block of the preview holds this line')
    for (const item of items) {
      item.dispatchEvent(new MouseEvent('click'))
    }
    expect(revealed.entries()).toStrictEqual(['Message 3'])
    expect(shown.panel.classList.contains('adocent-stale')).toBe(false)
  })

  it('says when a lint found nothing, and marks the list stale while the next lint runs', () => {
    const shown: Page = page()
    listed(shown, state({ rendering, linting: true, lint: { update: 2, findings: [] } }), (): undefined => undefined)
    expect(shown.list.textContent).toBe('Lint found nothing.')
    expect(shown.panel.classList.contains('adocent-stale')).toBe(true)
  })

  it('says whether a first lint runs or none has finished yet', () => {
    const shown: Page = page()
    listed(shown, state({ linting: true }), (): undefined => undefined)
    expect(shown.list.textContent).toBe('Linting...')
    expect(shown.panelTitle.textContent).toBe('Findings')
    listed(shown, undefined, (): undefined => undefined)
    expect(shown.list.textContent).toBe('No lint has finished yet.')
  })
})

describe('panelShown', () => {
  it('opens and closes the panel and says so on the badge', () => {
    const shown: Page = page()
    const dock: HTMLDivElement = document.createElement('div')
    dock.append(shown.panel)
    panelShown(shown, true)
    expect(shown.panel.hasAttribute('hidden')).toBe(false)
    expect(dock.classList.contains('adocent-open')).toBe(true)
    expect(shown.badge.getAttribute('aria-expanded')).toBe('true')
    panelShown(shown, false)
    expect(shown.panel.hasAttribute('hidden')).toBe(true)
    expect(dock.classList.contains('adocent-open')).toBe(false)
  })
})

describe('described', () => {
  it('says what the watch run does', () => {
    expect(badge(undefined).textContent).toBe('Connecting...')
    expect(badge(state({}), { connected: false }).textContent).toBe('Reconnecting...')
    expect(badge(state({})).textContent).toBe('Watching')
    expect(badge(state({ updating: true, linting: true })).textContent).toBe('Updating')
    expect(badge(state({ linting: true })).className).toBe('adocent-badge adocent-busy')
    expect(badge(state({ linting: true })).textContent).toBe('Linting')
  })

  it('says that the watch run stopped', () => {
    const stopped: HTMLButtonElement = badge(state({}), { stopped: true })
    expect(stopped.textContent).toBe('Watch stopped')
    expect(stopped.className).toBe('adocent-badge adocent-stopped')
  })

  it('says why an update or a finished lint failed', () => {
    const failed: HTMLButtonElement = badge(state({ failure: 'Bad include', lintFailure: 'Other' }))
    expect(failed.textContent).toBe('Update failed: Bad include')
    expect(failed.className).toBe('adocent-badge adocent-failed')
    expect(badge(state({ lintFailure: 'No engine' })).textContent).toBe('Lint failed: No engine')
    expect(badge(state({ lintFailure: 'No engine', linting: true })).textContent).toBe('Linting')
  })

  it('says when the rendering was made and how many findings the last lint has', () => {
    const counted: HTMLButtonElement = badge(
      state({
        rendering,
        lint: { update: 2, findings: [finding('error', 1), finding('warning', 2), finding('warning', 3)] },
      }),
    )
    expect(counted.textContent).toBe('Watching · Updated 12:00:01 · 1 error, 2 warnings')
    expect(counted.getAttribute('title')).toBe(counted.textContent)
    expect([...counted.querySelectorAll('span')].map((part: Element): string => part.className)).toStrictEqual([
      'adocent-count-error',
      'adocent-count-warning',
    ])
    const none: HTMLButtonElement = badge(state({ lint: { update: 2, findings: [] } }))
    expect(none.textContent).toBe('Watching · 0 errors, 0 warnings')
    expect([...none.querySelectorAll('span')].map((part: Element): string => part.className)).toStrictEqual(['', ''])
  })
})

describe('noted', () => {
  it('hides the message once a rendering is shown', () => {
    expect(message(state({}), { showing: true }).hasAttribute('hidden')).toBe(true)
  })

  it('says what is rendered, what failed, or that the watch run stopped first', () => {
    expect(message(undefined).textContent).toBe('Rendering the document...')
    expect(message(state({})).textContent).toBe('Rendering guide.adoc...')
    const failed: HTMLElement = message(state({ failure: 'Bad include' }))
    expect(failed.textContent).toBe('The document did not render:\nBad include')
    expect(failed.classList.contains('adocent-failed')).toBe(true)
    expect(message(state({}), { stopped: true }).textContent).toBe('Watch stopped before the first rendering.')
    expect(message(state({})).hasAttribute('hidden')).toBe(false)
  })
})
