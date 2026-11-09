// The outer page owns fragment history because renderings move between disposable frames.
// Replacing a frame's location follows native anchors without adding a second history entry.
//
// The links clicked belong to a frame's document, which is a realm of its own, so they are told
// apart by what they are rather than by the constructors of this page.

import { fragmentOf, isElement } from './nodes.js'

const XHTML: string = 'http://www.w3.org/1999/xhtml'

type Address = Pick<Location, 'origin' | 'pathname' | 'search'>

// The state of a history entry, which the DOM types as any, read as the unknown value it is.
const keptState = (history: History): unknown => Reflect.get(history, 'state')

const isAnchor = (element: Element): element is HTMLAnchorElement =>
  element.namespaceURI === XHTML && element.localName === 'a'

const shownWindow = (): Window | null => {
  const frame: Element | null = document.querySelector('.adocent-shown')
  return frame instanceof HTMLIFrameElement ? frame.contentWindow : null
}

/** Moves the shown rendering to the fragment the address of this page names. */
export const followedFragment = (): void => {
  const view: Window | null = shownWindow()
  if (view !== null) {
    view.location.replace(new URL(fragmentOf(globalThis.location.hash), view.location.href).href)
  }
}

const isOrdinaryClick = (event: MouseEvent): boolean => {
  const isModified: boolean = event.metaKey || event.ctrlKey || event.shiftKey || event.altKey
  return !event.defaultPrevented && event.button === 0 && !isModified
}

const isOwnContext = (link: HTMLAnchorElement): boolean => {
  const base: Element | null = link.ownerDocument.querySelector('base[target]')
  const target: string = link.target === '' ? (base?.getAttribute('target') ?? '') : link.target
  return target === '' || target === '_self'
}

const isSameDocument = (address: Address, current: Address): boolean => {
  const isSamePage: boolean = address.origin === current.origin && address.pathname === current.pathname
  const isSameQuery: boolean = address.search === '' || address.search === current.search
  return isSamePage && isSameQuery
}

const clickedLink = (event: MouseEvent): HTMLAnchorElement | null => {
  const { target }: { readonly target: EventTarget | null } = event
  const link: Element | null = isElement(target) ? target.closest('a[href]') : null
  return link !== null && isAnchor(link) && !link.hasAttribute('download') && isOwnContext(link) ? link : null
}

const localLink = (event: MouseEvent): HTMLAnchorElement | null => {
  const link: HTMLAnchorElement | null = isOrdinaryClick(event) ? clickedLink(event) : null
  return link !== null && isSameDocument(link, link.ownerDocument.location) && link.href.includes('#') ? link : null
}

const followed = (event: MouseEvent): void => {
  const address: HTMLAnchorElement | null = localLink(event)
  if (address === null) {
    return
  }
  // Capture before document scripts turn this click into an iframe-only smooth-scroll action.
  event.preventDefault()
  event.stopImmediatePropagation()
  if (globalThis.location.hash !== address.hash) {
    globalThis.history.pushState(null, '', fragmentOf(address.hash))
  }
  followedFragment()
}

/**
 * Hands the fragment history of a frame that is about to be shown to this page.
 * @param frame the frame holding the new rendering.
 */
export const linked = (frame: HTMLIFrameElement): void => {
  const view: Window | null = frame.contentWindow
  const doc: Document | null = frame.contentDocument
  if (view === null || doc === null) {
    return
  }
  // Keep the current fragment without scrolling a new rendering away from its preserved reading position.
  view.history.replaceState(
    keptState(view.history),
    '',
    view.location.pathname + view.location.search + globalThis.location.hash,
  )
  doc.addEventListener('click', followed, { capture: true })
  view.addEventListener('hashchange', (): void => {
    if (frame.classList.contains('adocent-shown') && globalThis.location.hash !== view.location.hash) {
      globalThis.history.replaceState(keptState(globalThis.history), '', fragmentOf(view.location.hash))
    }
  })
}

/** Lets the address of this page move the shown rendering, as the browser's back and forward do. */
export const followingFragments = (): void => {
  globalThis.addEventListener('hashchange', followedFragment)
}
