// @vitest-environment-options {"settings": {"enableIframePageLoading": true}}
import { describe, expect, it, vi } from 'vitest'
import { started } from '@/controller.js'
import { type Page, pageOf } from '@/page.js'
import { laidOutPage, type Streams, sent, streams } from './support.js'

/** A preview started in the page, with what stands in for the watch run. */
interface Running {
  readonly page: Page
  readonly opened: Streams
}

const rendering = (update: number, paragraph: string): string =>
  `<html><head><title>Guide ${String(update)}</title></head><body><div id="content">` +
  '<div class="sect1 adocent-mark-0"><h2>1. Intro</h2>' +
  `<div class="paragraph adocent-mark-1"><p>${paragraph}</p></div>` +
  '<div class="paragraph adocent-mark-2"><p>Closing words</p></div>' +
  '</div></div></body></html>'

const PARAGRAPHS: Readonly<Record<string, string>> = {
  '/guide.html?update=1': 'First words',
  '/guide.html?update=2': 'Second words',
  '/guide.html?update=3': 'Third words',
}

const preview = (): Running => {
  laidOutPage()
  const page: Page = pageOf(document)
  const opened: Streams = streams()
  started(document, {
    stream: opened.opened,
    fetched: async (url: string): Promise<string> => {
      await Promise.resolve()
      return `/* ${url} */`
    },
    navigated: (frame: HTMLIFrameElement, url: string): void => {
      const [address = ''] = url.split('#', 1)
      const paragraph: string | undefined = PARAGRAPHS[address]
      if (paragraph === undefined) {
        frame.removeAttribute('srcdoc')
        return
      }
      frame.setAttribute('srcdoc', rendering(Number(address.slice(-1)), paragraph))
    },
  })
  return { page, opened }
}

const state = (update: number, fields: Readonly<Record<string, unknown>> = {}): Readonly<Record<string, unknown>> => ({
  document: 'guide.adoc',
  rendering: {
    update,
    url: `/guide.html?update=${String(update)}`,
    at: `12:00:0${String(update)}`,
    marks: [
      ['guide.adoc', 1],
      ['guide.adoc', 3],
      ['guide.adoc', 5],
    ],
    changes: [{ path: 'guide.adoc', line: 3, count: 1, removed: 1, was: ['Old words'], now: ['First words'] }],
  },
  updating: false,
  linting: false,
  lint: {
    update,
    findings: [
      { path: 'guide.adoc', line: 3, column: 1, severity: 'error', rule: 'Rule.Id', message: 'Wrong words' },
      { path: 'other.adoc', line: 1, column: 1, severity: 'warning', rule: 'Rule.Id', message: 'Elsewhere' },
    ],
  },
  stopped: false,
  ...fields,
})

const shownFrame = (page: Page): HTMLIFrameElement | undefined =>
  page.frames.find((frame: HTMLIFrameElement): boolean => frame.classList.contains('adocent-shown'))

const shownDocument = (page: Page): Document => {
  const doc: Document | null | undefined = shownFrame(page)?.contentDocument
  if (doc === null || doc === undefined) {
    throw new Error('No rendering is shown')
  }
  return doc
}

const awaitShown = async (page: Page, title: string): Promise<Document> => {
  await vi.waitFor(() => {
    expect(shownDocument(page).title).toBe(title)
    expect(page.badge.ownerDocument.title).toBe(title)
  })
  return shownDocument(page)
}

const dot = (page: Page): Element => {
  const found: Element | null = shownDocument(page).querySelector(':scope #adocent-markers .adocent-marker')
  if (found === null) {
    throw new Error('No dot is drawn')
  }
  return found
}

const click = (target: EventTarget | null | undefined): void => {
  target?.dispatchEvent(new MouseEvent('click', { bubbles: true }))
}

const pointed = (target: EventTarget, type: string): void => {
  target.dispatchEvent(new PointerEvent(type, { bubbles: true, composed: true }))
}

describe('started', () => {
  it('waits for the first rendering, saying what it renders', () => {
    const { page } = preview()
    expect(page.badge.textContent).toBe('Connecting...')
    expect(page.message.textContent).toBe('Rendering the document...')
    expect(page.list.textContent).toBe('No lint has finished yet.')
  })

  it('shows the first rendering with the dots of its findings and the findings listed', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const doc: Document = await awaitShown(page, 'Guide 1')
    expect(page.message.hasAttribute('hidden')).toBe(true)
    expect(page.badge.textContent).toBe('Watching · Updated 12:00:01 · 1 error, 1 warning')
    expect(doc.querySelector('#adocent-frame-style')?.textContent).toBe('/* /_adocent/frame.css */')
    expect(doc.querySelector('adocent-overlay')).not.toBeNull()
    expect(dot(page).className).toBe('adocent-marker adocent-marker-error')
    expect([...page.list.children].map((item: Element): string => item.className)).toStrictEqual([
      'adocent-finding adocent-finding-error',
      'adocent-finding adocent-finding-warning adocent-unplaced',
    ])
    expect(page.ruler.hasAttribute('hidden')).toBe(true)
  })

  it('opens the panel from the badge and from a dot, and closes it from the same dot', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    await awaitShown(page, 'Guide 1')
    click(page.badge)
    expect(page.panel.hasAttribute('hidden')).toBe(false)
    expect(page.badge.getAttribute('aria-expanded')).toBe('true')
    click(dot(page))
    expect(dot(page).classList.contains('adocent-active')).toBe(true)
    click(dot(page))
    expect(page.panel.hasAttribute('hidden')).toBe(true)
    click(dot(page))
    expect(page.panel.hasAttribute('hidden')).toBe(false)
    click(page.closer)
    expect(page.panel.hasAttribute('hidden')).toBe(true)
    expect(dot(page).classList.contains('adocent-active')).toBe(false)
  })

  it('closes what is open on Escape, in this page and in the rendering', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const doc: Document = await awaitShown(page, 'Guide 1')
    click(page.badge)
    globalThis.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }))
    expect(page.panel.hasAttribute('hidden')).toBe(false)
    globalThis.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(page.panel.hasAttribute('hidden')).toBe(true)
    click(page.badge)
    doc.defaultView?.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(page.panel.hasAttribute('hidden')).toBe(true)
    globalThis.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(page.card.hasAttribute('hidden')).toBe(true)
  })

  it('closes the panel on a press and a release outside it, and not on a drag out of it', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const doc: Document = await awaitShown(page, 'Guide 1')
    click(page.badge)
    pointed(page.panelTitle, 'pointerdown')
    pointed(document.body, 'pointerup')
    expect(page.panel.hasAttribute('hidden')).toBe(false)
    pointed(dot(page), 'pointerdown')
    pointed(dot(page), 'pointerup')
    expect(page.panel.hasAttribute('hidden')).toBe(false)
    pointed(doc.body, 'pointerdown')
    pointed(doc.body, 'pointerup')
    expect(page.panel.hasAttribute('hidden')).toBe(true)
    pointed(document.body, 'pointerdown')
    pointed(document.body, 'pointerup')
    expect(page.panel.hasAttribute('hidden')).toBe(true)
  })

  it('reveals the block holding a finding when the finding is chosen', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const doc: Document = await awaitShown(page, 'Guide 1')
    click(page.list.firstElementChild)
    expect(doc.querySelector('.adocent-mark-1')?.classList.contains('adocent-changed')).toBe(true)
  })

  it('shows the next rendering in the other frame, tinting what changed and keeping the old findings stale', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const first: Document = await awaitShown(page, 'Guide 1')
    const firstFrame: HTMLIFrameElement | undefined = shownFrame(page)
    sent(opened.latest(), state(2, { lint: { update: 1, findings: [] }, linting: true }))
    const second: Document = await awaitShown(page, 'Guide 2')
    expect(shownFrame(page)).not.toBe(firstFrame)
    expect(firstFrame?.hasAttribute('srcdoc')).toBe(false)
    expect(second.querySelector('.adocent-mark-1')?.classList.contains('adocent-changed')).toBe(true)
    expect(second.querySelector('.adocent-mark-2')?.classList.contains('adocent-changed')).toBe(false)
    expect(page.panel.classList.contains('adocent-stale')).toBe(true)
    expect(page.badge.textContent).toBe('Linting · Updated 12:00:02 · 0 errors, 0 warnings')
    expect(first).not.toBe(second)
  })

  it('loads the newest rendering once the one loading is shown', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    sent(opened.latest(), state(2))
    sent(opened.latest(), state(3))
    await awaitShown(page, 'Guide 3')
    expect(page.badge.textContent).toBe('Watching · Updated 12:00:03 · 1 error, 1 warning')
  })

  it('keeps the rendering shown when a state brings only new findings', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    await awaitShown(page, 'Guide 1')
    const frame: HTMLIFrameElement | undefined = shownFrame(page)
    sent(opened.latest(), state(1, { lint: { update: 1, findings: [] } }))
    expect(shownFrame(page)).toBe(frame)
    expect(shownDocument(page).querySelector(':scope #adocent-markers .adocent-marker')).toBeNull()
    sent(opened.latest(), state(1, { lint: undefined }))
    expect(shownDocument(page).querySelector(':scope #adocent-markers')).toBeNull()
  })

  it('draws the marks again when the rendering is resized, and moves the band of the ruler when it is scrolled', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    const doc: Document = await awaitShown(page, 'Guide 1')
    const before: Element = dot(page)
    doc.defaultView?.dispatchEvent(new Event('resize'))
    expect(dot(page)).not.toBe(before)
    doc.defaultView?.dispatchEvent(new Event('scroll'))
    expect(page.ruler.querySelectorAll(':scope > .adocent-view')).toHaveLength(1)
    click(page.cardCloser)
    expect(page.card.hasAttribute('hidden')).toBe(true)
  })

  it('says when the connection drops and when an update fails before the first rendering', () => {
    const { page, opened } = preview()
    sent(opened.latest(), { document: 'guide.adoc', failure: 'Bad include', stopped: false })
    expect(page.message.textContent).toBe('The document did not render:\nBad include')
    opened.latest().dispatchEvent(new Event('error'))
    expect(page.badge.textContent).toBe('Reconnecting...')
  })

  it('stops listening once the watch run stops', async () => {
    const { page, opened } = preview()
    sent(opened.latest(), state(1))
    await awaitShown(page, 'Guide 1')
    sent(opened.latest(), state(1, { stopped: true }))
    expect(page.badge.textContent).toBe('Watch stopped · Updated 12:00:01 · 1 error, 1 warning')
    expect(opened.latest().classList.contains('closed')).toBe(true)
    sent(opened.latest(), state(1, { stopped: true }))
    expect(page.badge.textContent).toBe('Watch stopped · Updated 12:00:01 · 1 error, 1 warning')
  })

  it('says that the watch run stopped before the first rendering', () => {
    const { page, opened } = preview()
    sent(opened.latest(), { document: 'guide.adoc', stopped: true })
    expect(page.message.textContent).toBe('Watch stopped before the first rendering.')
  })
})
