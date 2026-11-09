import { describe, expect, it, vi } from 'vitest'
import { canvasOf, FRAME_RULES, homed, overlaid, PAGE_RULES, styled } from '@/overlay.js'
import { type Page, pageOf } from '@/page.js'
import { laidOutPage } from './support.js'

const blankDocument = (): Document => document.implementation.createHTMLDocument('Rendering')

describe('overlaid', () => {
  it('moves the badge, the panel, the ruler and the card into a shadow root and loads its rules', async () => {
    laidOutPage()
    const page: Page = pageOf(document)
    const host: HTMLElement = overlaid(page, async (url: string): Promise<string> => {
      await Promise.resolve()
      return `/* rules of ${url} */`
    })
    expect(host.parentElement).toBe(document.body)
    expect(host.getAttribute('style')).toContain('position: fixed !important')
    expect(host.shadowRoot?.querySelector('.adocent-dock')?.children).toStrictEqual(
      expect.objectContaining({ length: 2 }),
    )
    expect(page.badge.parentElement?.className).toBe('adocent-dock')
    expect(page.panel.parentElement?.className).toBe('adocent-dock')
    expect(page.ruler.parentNode).toBe(host.shadowRoot)
    expect(page.card.parentNode).toBe(host.shadowRoot)
    expect(host.shadowRoot?.querySelector('style')?.textContent).toBe('* { visibility: hidden; }')
    await vi.waitFor(() => {
      expect(host.shadowRoot?.querySelector('style')?.textContent).toBe(`/* rules of ${PAGE_RULES} */`)
    })
  })
})

describe('canvasOf', () => {
  it('reads the background of the body of a rendering', () => {
    document.body.setAttribute('style', 'background-color: rgb(1, 2, 3)')
    expect(canvasOf(document)).toBe('rgb(1, 2, 3)')
    document.body.removeAttribute('style')
  })

  it('reads white when the rendering is painted on nothing', () => {
    document.documentElement.setAttribute('style', 'background-color: transparent')
    document.body.setAttribute('style', 'background-color: rgba(0, 0, 0, 0)')
    expect(canvasOf(document)).toBe('#ffffff')
    document.documentElement.removeAttribute('style')
    document.body.removeAttribute('style')
  })

  it('reads white for a document no window shows', () => {
    expect(canvasOf(blankDocument())).toBe('#ffffff')
  })
})

describe('homed', () => {
  it('moves the overlay into a rendering and hands it the fonts and colors of that rendering', () => {
    const host: HTMLElement = document.createElement('adocent-overlay')
    host.style.setProperty('--adocent-doc-mono-font', 'stale')
    document.body.replaceChildren()
    const content: HTMLDivElement = document.createElement('div')
    content.setAttribute('id', 'content')
    const heading: HTMLHeadingElement = document.createElement('h2')
    heading.setAttribute('style', 'font-family: Georgia')
    const link: HTMLAnchorElement = document.createElement('a')
    link.setAttribute('href', '#there')
    link.setAttribute('style', 'color: rgb(9, 8, 7)')
    const paragraph: HTMLParagraphElement = document.createElement('p')
    paragraph.append(link)
    content.append(heading, paragraph)
    document.body.append(content)
    document.body.setAttribute('style', 'font-family: Palatino; color: rgb(4, 5, 6)')
    homed(host, document)
    expect(host.parentElement).toBe(document.body)
    expect(host.style.getPropertyValue('--adocent-doc-font')).toBe('Palatino')
    expect(host.style.getPropertyValue('--adocent-doc-heading-font')).toBe('Georgia')
    expect(host.style.getPropertyValue('--adocent-doc-ink')).toBe('rgb(4, 5, 6)')
    expect(host.style.getPropertyValue('--adocent-doc-accent')).toBe('rgb(9, 8, 7)')
    expect(host.style.getPropertyValue('--adocent-doc-mono-font')).toBe('')
    document.body.removeAttribute('style')
  })

  it('moves the overlay into a document no window shows without reading its styles', () => {
    const host: HTMLElement = document.createElement('adocent-overlay')
    const doc: Document = blankDocument()
    homed(host, doc)
    expect(host.parentElement).toBe(doc.body)
    expect(host.style.getPropertyValue('--adocent-doc-font')).toBe('')
  })
})

describe('styled', () => {
  it('gives a rendering the rules of its marks once', () => {
    const doc: Document = blankDocument()
    styled(doc, '.one {}')
    styled(doc, '.two {}')
    const styles: readonly HTMLStyleElement[] = [...doc.head.querySelectorAll('style')]
    expect(styles.map((style: HTMLStyleElement): string => style.textContent)).toStrictEqual(['.one {}'])
    expect(styles[0]?.id).toBe('adocent-frame-style')
    expect(FRAME_RULES).toBe('/_adocent/frame.css')
  })
})
