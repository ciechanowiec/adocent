// The elements of the page that holds the preview, each found once by its id.

/** The elements the preview writes into. */
export interface Page {
  readonly frames: readonly [HTMLIFrameElement, HTMLIFrameElement]
  readonly message: HTMLElement
  readonly badge: HTMLButtonElement
  readonly panel: HTMLElement
  readonly panelTitle: HTMLElement
  readonly list: HTMLOListElement
  readonly closer: HTMLButtonElement
  readonly ruler: HTMLElement
  readonly card: HTMLElement
  readonly cardTitle: HTMLElement
  readonly cardWhere: HTMLElement
  readonly cardLines: HTMLElement
  readonly cardCloser: HTMLButtonElement
}

type Kind<T extends HTMLElement> = abstract new () => T

const found = <T extends HTMLElement>(doc: Document, id: string, kind: Kind<T>): T => {
  const element: Element | null = doc.querySelector(`:scope #${id}`)
  if (element instanceof kind) {
    return element
  }
  throw new Error(`The preview page holds no ${kind.name} with the id ${id}`)
}

/**
 * Finds the elements of the page that holds the preview.
 * @param doc the page.
 * @returns the elements.
 */
export const pageOf = (doc: Document): Page => ({
  frames: [found(doc, 'adocent-frame-a', HTMLIFrameElement), found(doc, 'adocent-frame-b', HTMLIFrameElement)],
  message: found(doc, 'adocent-message', HTMLElement),
  badge: found(doc, 'adocent-badge', HTMLButtonElement),
  panel: found(doc, 'adocent-panel', HTMLElement),
  panelTitle: found(doc, 'adocent-panel-title', HTMLElement),
  list: found(doc, 'adocent-findings', HTMLOListElement),
  closer: found(doc, 'adocent-panel-close', HTMLButtonElement),
  ruler: found(doc, 'adocent-ruler', HTMLElement),
  card: found(doc, 'adocent-diff', HTMLElement),
  cardTitle: found(doc, 'adocent-diff-title', HTMLElement),
  cardWhere: found(doc, 'adocent-diff-where', HTMLElement),
  cardLines: found(doc, 'adocent-diff-lines', HTMLElement),
  cardCloser: found(doc, 'adocent-diff-close', HTMLButtonElement),
})

const ICON: string = 'link[rel~="icon"]'

// The empty address the page names as its icon, so that no browser asks the server for a favicon of its own.
const NO_ICON: string = 'data:,'

/**
 * Shows on the tab the icon of the rendering the page shows, as the tab shows its title, and no icon while the
 * rendering names none. The rendering stands in a frame, whose own icon no browser puts on the tab.
 * @param page the page that holds the preview.
 * @param rendering the document of the rendering shown.
 */
export const iconed = (page: Document, rendering: Document): void => {
  const shown: HTMLLinkElement | null = page.querySelector<HTMLLinkElement>(ICON)
  const named: string = rendering.querySelector<HTMLLinkElement>(ICON)?.href ?? NO_ICON
  if (shown !== null && shown.href !== named) {
    shown.setAttribute('href', named)
  }
}
