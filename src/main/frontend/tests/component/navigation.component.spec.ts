// @vitest-environment-options {"settings": {"enableIframePageLoading": true}}
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { followingFragments, linked } from '@/navigation.js'
import { bodyOf } from './support.js'

const RENDERING: string =
  '<html><body>' +
  '<a id="local" href="#later">Later</a>' +
  '<a id="blank" href="#later" target="_blank">Elsewhere</a>' +
  '<a id="download" href="#later" download>Save</a>' +
  '<a id="query" href="?other=1#later">Other query</a>' +
  '<a id="away" href="https://example.org/page">Away</a>' +
  '<p id="later">Later text</p>' +
  '</body></html>'

const loadedFrame = async (markup: string = RENDERING): Promise<HTMLIFrameElement> => {
  bodyOf('<iframe class="adocent-frame"></iframe>')
  const frame: HTMLIFrameElement | null = document.querySelector('iframe')
  if (frame === null) {
    throw new Error('No frame')
  }
  const loaded: Promise<void> = new Promise((resolve: () => void): void => {
    frame.addEventListener('load', (): void => {
      resolve()
    })
  })
  frame.setAttribute('srcdoc', markup)
  await loaded
  return frame
}

const isPrevented = (frame: HTMLIFrameElement, id: string, init: MouseEventInit = {}): boolean => {
  const link: Element | null | undefined = frame.contentDocument?.querySelector(`#${id}`)
  const event: MouseEvent = new MouseEvent('click', { bubbles: true, cancelable: true, button: 0, ...init })
  link?.dispatchEvent(event)
  return event.defaultPrevented
}

describe('navigation', () => {
  beforeEach(() => {
    globalThis.history.replaceState(null, '', '/')
  })

  it('follows a link to a fragment of the rendering in the history of this page', async () => {
    const frame: HTMLIFrameElement = await loadedFrame()
    frame.classList.add('adocent-shown')
    linked(frame)
    expect(isPrevented(frame, 'local')).toBe(true)
    expect(globalThis.location.hash).toBe('#later')
    await vi.waitFor(() => {
      expect(frame.contentWindow?.location.hash).toBe('#later')
    })
    expect(isPrevented(frame, 'local')).toBe(true)
    expect(globalThis.location.hash).toBe('#later')
  })

  it('leaves to the browser a click that is not a plain click on a link to this rendering', async () => {
    const frame: HTMLIFrameElement = await loadedFrame()
    linked(frame)
    expect(isPrevented(frame, 'local', { ctrlKey: true })).toBe(false)
    expect(isPrevented(frame, 'local', { button: 1 })).toBe(false)
    expect(isPrevented(frame, 'blank')).toBe(false)
    expect(isPrevented(frame, 'download')).toBe(false)
    expect(isPrevented(frame, 'query')).toBe(false)
    expect(isPrevented(frame, 'away')).toBe(false)
    expect(isPrevented(frame, 'later')).toBe(false)
    expect(globalThis.location.hash).toBe('')
  })

  it('leaves a link to another browsing context that the base names to the browser', async () => {
    const frame: HTMLIFrameElement = await loadedFrame(
      '<html><head><base target="side"></head><body><a id="local" href="#x">X</a></body></html>',
    )
    linked(frame)
    expect(isPrevented(frame, 'local')).toBe(false)
  })

  it('follows a link whose own target names this browsing context over the base', async () => {
    const frame: HTMLIFrameElement = await loadedFrame(
      '<html><head><base target="side"></head><body><a id="local" href="#x" target="_self">X</a></body></html>',
    )
    linked(frame)
    expect(isPrevented(frame, 'local')).toBe(true)
  })

  it('carries a fragment the shown rendering moved to into the address of this page', async () => {
    const frame: HTMLIFrameElement = await loadedFrame()
    linked(frame)
    frame.contentWindow?.history.replaceState(null, '', '#later')
    frame.contentWindow?.dispatchEvent(new Event('hashchange'))
    expect(globalThis.location.hash).toBe('')
    frame.classList.add('adocent-shown')
    frame.contentWindow?.dispatchEvent(new Event('hashchange'))
    expect(globalThis.location.hash).toBe('#later')
  })

  it('moves the shown rendering to the fragment the address of this page names', async () => {
    const frame: HTMLIFrameElement = await loadedFrame()
    frame.classList.add('adocent-shown')
    followingFragments()
    globalThis.history.replaceState(null, '', '#later')
    globalThis.dispatchEvent(new Event('hashchange'))
    await vi.waitFor(() => {
      expect(frame.contentWindow?.location.hash).toBe('#later')
    })
  })

  it('moves nothing while no rendering is shown', async () => {
    const frame: HTMLIFrameElement = await loadedFrame()
    followingFragments()
    globalThis.history.replaceState(null, '', '#later')
    globalThis.dispatchEvent(new Event('hashchange'))
    expect(frame.contentWindow?.location.hash).toBe('')
  })

  it('hands nothing over from a frame without a document', () => {
    const frame: HTMLIFrameElement = document.createElement('iframe')
    expect(() => {
      linked(frame)
    }).not.toThrow()
  })
})
