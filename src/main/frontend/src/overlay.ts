// The badge and the panel go into a shadow root that follows the shown rendering, where the fonts the
// document loads are at hand and the document's own rules don't apply. The shadow root carries the
// stylesheet of this page, of which only the overlay rules match anything there. The sheet is read as
// written: rules serialized back from a loaded sheet lose a shorthand holding a variable when a longhand
// follows it. The overlay stays hidden until then.

import type { Page } from './page.js'

/** Reads the text served at an address of the preview. */
export type Fetcher = (url: string) => Promise<string>

/** The address of the stylesheet of the page and of its overlay. */
export const PAGE_RULES: string = '/_adocent/preview.css'

/** The address of the stylesheet each rendering is given for the marks drawn on it. */
export const FRAME_RULES: string = '/_adocent/frame.css'

// The element holding the badge and the panel is placed in a rendering, whose stylesheet could
// otherwise move or hide it; inline important declarations outrank every rule of that sheet.
const OVERLAY_STYLE: string =
  'all: initial !important; position: fixed !important; top: 0 !important;' +
  ' left: 0 !important; width: 0 !important; height: 0 !important; z-index: 2147483647 !important;'

const FRAME_STYLE_ID: string = 'adocent-frame-style'

const TRANSPARENT: RegExp = /^(?:transparent|rgba\(.*,\s*0\))$/u

const PLAIN_CANVAS: string = '#ffffff'

// Only the shape of the figures is taken from a rendering; their spacing is the overlay's own.
const FIGURES: RegExp = /\b(?:lining|oldstyle)-nums\b/u

const loaded = async (style: HTMLStyleElement, fetched: Fetcher): Promise<void> => {
  style.replaceChildren(await fetched(PAGE_RULES))
}

/**
 * Builds the overlay holding the badge, the panel, the ruler, and the card, and starts loading its rules.
 * @param page the elements of the page.
 * @param fetched how the rules are read.
 * @returns the element hosting the overlay, which follows the shown rendering.
 */
export const overlaid = (page: Page, fetched: Fetcher): HTMLElement => {
  const doc: Document = page.badge.ownerDocument
  const host: HTMLElement = doc.createElement('adocent-overlay')
  host.setAttribute('style', OVERLAY_STYLE)
  const root: ShadowRoot = host.attachShadow({ mode: 'open' })
  const style: HTMLStyleElement = doc.createElement('style')
  style.replaceChildren('* { visibility: hidden; }')
  // One surface: the panel opens above the badge, which then closes it as the panel's foot.
  const dock: HTMLDivElement = doc.createElement('div')
  dock.setAttribute('class', 'adocent-dock')
  dock.append(page.panel, page.badge)
  root.append(style, page.ruler, page.card, dock)
  doc.body.append(host)
  void loaded(style, fetched)
  return host
}

/**
 * Gives the color a rendering is painted on, read from what it shows.
 * @param doc the rendering.
 * @returns the background color of its body or of its root, white when both are transparent.
 */
export const canvasOf = (doc: Document): string => {
  const view: Window | null = doc.defaultView
  if (view === null) {
    return PLAIN_CANVAS
  }
  const painted: string | undefined = [doc.body, doc.documentElement]
    .map((element: Element): string => view.getComputedStyle(element).backgroundColor)
    .find((color: string): boolean => !TRANSPARENT.test(color))
  return painted ?? PLAIN_CANVAS
}

// The first element matching the earliest selector that matches any, unlike a selector list, which
// yields whichever match comes first in the document, such as a link in the header.
const preferred = (doc: Document, selectors: readonly string[]): Element | undefined =>
  selectors
    .map((selector: string): Element | null => doc.querySelector(selector))
    .find((element: Element | null): element is Element => element !== null)

const styleOf = (view: Window, element: Element | undefined, read: (style: CSSStyleDeclaration) => string): string =>
  element === undefined ? '' : read(view.getComputedStyle(element))

const tokensOf = (doc: Document, view: Window): ReadonlyMap<string, string> => {
  const body: CSSStyleDeclaration = view.getComputedStyle(doc.body)
  const heading: Element | undefined = preferred(doc, ['#content h2', '#content h3', 'h1'])
  const code: Element | undefined = preferred(doc, ['#content code', 'code'])
  const link: Element | undefined = preferred(doc, ['#content p a[href]:not(.anchor)', '#content a[href]:not(.anchor)'])
  const family = (style: CSSStyleDeclaration): string => style.fontFamily
  return new Map([
    ['--adocent-doc-font', body.fontFamily],
    ['--adocent-doc-figures', FIGURES.exec(body.fontVariantNumeric)?.[0] ?? ''],
    ['--adocent-doc-heading-font', styleOf(view, heading, family)],
    ['--adocent-doc-mono-font', styleOf(view, code, family)],
    ['--adocent-doc-ink', body.color],
    ['--adocent-doc-canvas', canvasOf(doc)],
    ['--adocent-doc-accent', styleOf(view, link, (style: CSSStyleDeclaration): string => style.color)],
  ])
}

/**
 * Moves the overlay into a rendering and hands it the fonts and colors of that rendering, read from what
 * it shows rather than from how its stylesheet names them, since every project brings its own sheet.
 * @param overlay the element hosting the overlay.
 * @param doc the rendering.
 */
export const homed = (overlay: HTMLElement, doc: Document): void => {
  doc.body.append(overlay)
  const view: Window | null = doc.defaultView
  if (view === null) {
    return
  }
  tokensOf(doc, view).forEach((value: string, name: string): void => {
    if (value === '') {
      overlay.style.removeProperty(name)
    } else {
      overlay.style.setProperty(name, value)
    }
  })
}

/**
 * Gives a rendering the rules of the marks drawn on it, once.
 * @param doc the rendering.
 * @param rules the stylesheet text.
 */
export const styled = (doc: Document, rules: string): void => {
  if (doc.querySelector(`:scope #${FRAME_STYLE_ID}`) !== null) {
    return
  }
  const style: HTMLStyleElement = doc.createElement('style')
  style.setAttribute('id', FRAME_STYLE_ID)
  style.replaceChildren(rules)
  doc.head.append(style)
}
