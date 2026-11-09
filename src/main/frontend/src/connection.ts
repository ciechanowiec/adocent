// Each connection receives the complete current state. Reopening after a hidden page returns
// therefore catches up even when its old connection appeared open throughout the interruption.
//
// Every connection is a generation of its own, with an abort signal that closes its source, cancels
// its retry and removes every listener it added. Opening the next one aborts the one before, so an
// event that reaches a replaced source is never heard.

const EVENTS: string = '/_adocent/events'

const RETRY_MS: number = 1000

// The ready state of an event source that has given up rather than one retrying by itself.
const GAVE_UP: number = 2

/** What a subscription needs of a stream of server-sent events, which an EventSource provides. */
export interface EventStream {
  readonly readyState: number
  readonly close: () => void
  readonly addEventListener: (type: string, listener: (event: Event) => void, options: AddEventListenerOptions) => void
}

/** Opens a stream of server-sent events at an address. */
export type StreamOpener = (url: string) => EventStream

/** A running subscription to the states of the watch run. */
export interface Subscription {
  readonly close: () => void
}

const isMessage = (event: Event): event is MessageEvent<unknown> => event instanceof MessageEvent

/** What a subscription does with what it hears. */
interface Listeners {
  readonly received: (text: string) => void
  readonly connected: (isOpen: boolean) => void
}

/** One connection: its source, the signal that ends it, and how it hands over to the next one. */
interface Generation {
  readonly source: EventStream
  readonly signal: AbortSignal
  readonly reopen: () => void
}

// Runs once a signal aborts, or never when the signal it is bound to aborts first.
const onAbort = (signal: AbortSignal, ended: () => void, boundTo?: AbortSignal): void => {
  signal.addEventListener(
    'abort',
    (): void => {
      ended()
    },
    boundTo === undefined ? { once: true } : { once: true, signal: boundTo },
  )
}

const heardStates = ({ source, signal }: Generation, listeners: Listeners): void => {
  source.addEventListener(
    'state',
    (event: Event): void => {
      if (!(isMessage(event) && typeof event.data === 'string')) {
        return
      }

      listeners.connected(true)
      listeners.received(event.data)
    },
    { signal },
  )
}

const heardFailures = ({ source, signal, reopen }: Generation, listeners: Listeners): void => {
  source.addEventListener(
    'error',
    (): void => {
      listeners.connected(false)
      // EventSource retries a dropped stream itself. A terminal transport failure needs a new source,
      // but neither kind of failure says that the watch run has stopped.
      if (source.readyState !== GAVE_UP) {
        return
      }
      const retry: ReturnType<typeof setTimeout> = setTimeout(reopen, RETRY_MS)
      onAbort(signal, (): void => {
        clearTimeout(retry)
      })
    },
    { signal },
  )
}

const heardReturns = ({ signal, reopen }: Generation): void => {
  document.addEventListener(
    'visibilitychange',
    (): void => {
      if (!document.hidden) {
        reopen()
      }
    },
    { signal },
  )
  globalThis.addEventListener(
    'pageshow',
    (event: PageTransitionEvent): void => {
      if (event.persisted) {
        reopen()
      }
    },
    { signal },
  )
  globalThis.addEventListener('online', reopen, { signal })
}

/**
 * Subscribes to the states the watch run sends, reconnecting whenever the connection is lost.
 * @param received what to do with the text of each state.
 * @param connected what to do whenever the connection opens or drops.
 * @param opened how a stream is opened.
 * @returns the subscription, which stops when closed.
 */
export const subscribed = (
  received: (text: string) => void,
  connected: (isOpen: boolean) => void,
  opened: StreamOpener,
): Subscription => {
  const subscription: AbortController = new AbortController()
  const listeners: Listeners = { received, connected }
  const connect = (): void => {
    if (subscription.signal.aborted) {
      return
    }
    const ending: AbortController = new AbortController()
    const source: EventStream = opened(EVENTS)
    const generation: Generation = {
      source,
      signal: ending.signal,
      reopen: (): void => {
        ending.abort()
        connect()
      },
    }
    onAbort(
      subscription.signal,
      (): void => {
        ending.abort()
      },
      ending.signal,
    )
    onAbort(ending.signal, (): void => {
      source.close()
    })
    heardStates(generation, listeners)
    heardFailures(generation, listeners)
    heardReturns(generation)
  }
  connect()
  return {
    close: (): void => {
      subscription.abort()
    },
  }
}
