// What the component specs share: the page the preview runs in, streams standing in for the watch run, a log
// kept in the document, since a spec holds no mutable value of its own, and a callback that does nothing.

import { readFileSync } from 'node:fs'
import { URL as FileAddress, fileURLToPath } from 'node:url'
import type { StreamOpener } from '@/connection.js'

// Resolved by Node's own URL, since the document's one leaves the file scheme to the browser.
const PAGE: string = fileURLToPath(new FileAddress('../../src/preview.html', import.meta.url))

// The ready state of an event source that has given up.
const GAVE_UP: number = 2

const OPEN: number = 1

/** Lays the page that holds the preview out in the document, without the module that would start it. */
export const laidOutPage = (): void => {
  const parsed: Document = new DOMParser().parseFromString(readFileSync(PAGE, 'utf8'), 'text/html')
  // The module and the stylesheet the browser would load are left out: the spec starts what it tests.
  for (const loaded of parsed.querySelectorAll('script, link[rel="stylesheet"]')) {
    loaded.remove()
  }
  document.head.replaceChildren(...parsed.head.childNodes)
  document.body.replaceChildren(...parsed.body.childNodes)
}

/**
 * Replaces what the body of the document holds with the markup of a spec.
 * @param markup the markup of the body.
 * @returns the document.
 */
export const bodyOf = (markup: string): Document => {
  const parsed: Document = new DOMParser().parseFromString(
    `<!DOCTYPE html><html><body>${markup}</body></html>`,
    'text/html',
  )
  document.body.replaceChildren(...parsed.body.childNodes)
  return document
}

/** Does nothing, for a callback the spec does not watch. */
export const ignored = (): void => {
  // Nothing happens.
}

/** A log of the texts a spec records, in the order it records them. */
export interface Log {
  readonly record: (text: string) => void
  readonly entries: () => readonly string[]
}

/**
 * Starts an empty log.
 * @returns the log.
 */
export const logged = (): Log => {
  const list: HTMLOListElement = document.createElement('ol')
  return {
    record: (text: string): void => {
      const entry: HTMLLIElement = document.createElement('li')
      entry.append(text)
      list.append(entry)
    },
    entries: (): readonly string[] => [...list.children].map((entry: Element): string => entry.textContent),
  }
}

/**
 * The streams a subscription opened, each kept as an element its events are dispatched on. The element
 * holds the address the stream was opened at, carries the class gave-up while its source has given up,
 * and the class closed once the subscription closed it.
 */
export interface Streams {
  readonly opened: StreamOpener
  readonly all: () => readonly HTMLElement[]
  readonly latest: () => HTMLElement
}

/**
 * Starts a record of the streams a subscription opens.
 * @returns the record.
 */
export const streams = (): Streams => {
  const holder: HTMLDivElement = document.createElement('div')
  const all = (): readonly HTMLElement[] =>
    [...holder.children].filter((element: Element): element is HTMLElement => element instanceof HTMLElement)
  return {
    opened: (url: string): ReturnType<StreamOpener> => {
      const element: HTMLDivElement = document.createElement('div')
      element.append(url)
      holder.append(element)
      return {
        get readyState(): number {
          return element.classList.contains('gave-up') ? GAVE_UP : OPEN
        },
        close: (): void => {
          element.classList.add('closed')
        },
        addEventListener: (type: string, listener: (event: Event) => void, options: AddEventListenerOptions): void => {
          element.addEventListener(type, listener, options)
        },
      }
    },
    all,
    latest: (): HTMLElement => {
      const last: HTMLElement | undefined = all().at(-1)
      if (last === undefined) {
        throw new Error('No stream was opened')
      }
      return last
    },
  }
}

/**
 * Sends a state over a stream, as the watch run would.
 * @param stream the stream.
 * @param state the state.
 */
export const sent = (stream: Element, state: unknown): void => {
  stream.dispatchEvent(new MessageEvent('state', { data: JSON.stringify(state) }))
}
