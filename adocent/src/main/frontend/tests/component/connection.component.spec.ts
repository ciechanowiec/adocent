import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { type Subscription, subscribed } from '@/connection.js'
import { type Log, logged, type Streams, sent, streams } from './support.js'

// happy-dom names PageTransitionEvent but builds a plain event, so the flag is given as a browser gives it.
const pageShown = (isPersisted: boolean): Event => Object.assign(new Event('pageshow'), { persisted: isPersisted })

/** A subscription and what it was seen to do. */
interface Watched {
  readonly received: Log
  readonly connected: Log
  readonly opened: Streams
  readonly subscription: Subscription
}

const started = (): Watched => {
  const received: Log = logged()
  const connected: Log = logged()
  const opened: Streams = streams()
  const subscription: Subscription = subscribed(
    (text: string): void => {
      received.record(text)
    },
    (isOpen: boolean): void => {
      connected.record(String(isOpen))
    },
    opened.opened,
  )
  return { received, connected, opened, subscription }
}

describe('subscribed', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('opens the stream of states of the watch run', () => {
    const { opened } = started()
    expect(opened.all().map((stream: Element): string => stream.textContent)).toStrictEqual(['/_adocent/events'])
  })

  it('hands every state to the receiver and reports the connection open', () => {
    const { received, connected, opened } = started()
    sent(opened.latest(), { document: 'a.adoc' })
    sent(opened.latest(), { document: 'b.adoc' })
    expect(received.entries()).toStrictEqual(['{"document":"a.adoc"}', '{"document":"b.adoc"}'])
    expect(connected.entries()).toStrictEqual(['true', 'true'])
  })

  it('passes over a state event that carries no text', () => {
    const { received, opened } = started()
    opened.latest().dispatchEvent(new MessageEvent('state', { data: 5 }))
    opened.latest().dispatchEvent(new Event('state'))
    expect(received.entries()).toStrictEqual([])
  })

  it('reports a dropped connection and leaves its retry to the event source', () => {
    const { connected, opened } = started()
    opened.latest().dispatchEvent(new Event('error'))
    vi.advanceTimersByTime(5000)
    expect(connected.entries()).toStrictEqual(['false'])
    expect(opened.all()).toHaveLength(1)
  })

  it('opens a new source a second after one that gave up', () => {
    const { opened } = started()
    const first: Element = opened.latest()
    first.classList.add('gave-up')
    first.dispatchEvent(new Event('error'))
    vi.advanceTimersByTime(999)
    expect(opened.all()).toHaveLength(1)
    vi.advanceTimersByTime(1)
    expect(opened.all()).toHaveLength(2)
    expect(first.classList.contains('closed')).toBe(true)
  })

  it('reopens when the page is shown again and no longer hears the replaced source', () => {
    const { received, opened } = started()
    const first: Element = opened.latest()
    document.dispatchEvent(new Event('visibilitychange'))
    expect(opened.all()).toHaveLength(2)
    expect(first.classList.contains('closed')).toBe(true)
    sent(first, { document: 'stale.adoc' })
    first.dispatchEvent(new Event('error'))
    sent(opened.latest(), { document: 'fresh.adoc' })
    expect(received.entries()).toStrictEqual(['{"document":"fresh.adoc"}'])
  })

  it('reopens when the browser goes back online', () => {
    const { opened } = started()
    globalThis.dispatchEvent(new Event('online'))
    expect(opened.all()).toHaveLength(2)
  })

  it('reopens when a page restored from the back-forward cache is shown, and only then', () => {
    const { opened } = started()
    globalThis.dispatchEvent(pageShown(false))
    expect(opened.all()).toHaveLength(1)
    globalThis.dispatchEvent(pageShown(true))
    expect(opened.all()).toHaveLength(2)
  })

  it('stops for good when closed, retry and listeners included', () => {
    const { opened, subscription } = started()
    const first: Element = opened.latest()
    first.classList.add('gave-up')
    first.dispatchEvent(new Event('error'))
    subscription.close()
    vi.advanceTimersByTime(5000)
    document.dispatchEvent(new Event('visibilitychange'))
    globalThis.dispatchEvent(new Event('online'))
    expect(opened.all()).toHaveLength(1)
    expect(first.classList.contains('closed')).toBe(true)
  })
})
