// What the page asks of nodes and of addresses. A rendering lives in a frame of its own, whose nodes
// belong to another realm than this page's constructors, so a node is told apart by its type rather
// than by instanceof.

/**
 * Tells whether an event target or a node is an element, in whichever document it lives.
 * @param target the target or node.
 * @returns whether it is an element.
 */
export const isElement = (target: EventTarget | Node | null): target is Element =>
  target !== null && 'nodeType' in target && target.nodeType === Node.ELEMENT_NODE

/**
 * Gives the fragment an address needs, which is a lone hash sign when there is none.
 * @param hash the hash of an address, empty or starting with a hash sign.
 * @returns the fragment to write into an address.
 */
export const fragmentOf = (hash: string): string => (hash === '' ? '#' : hash)

/**
 * Gives the class attribute of an element, empty when it has none.
 * @param element the element.
 * @returns its class attribute.
 */
export const classOf = (element: Element): string => element.getAttribute('class') ?? ''
