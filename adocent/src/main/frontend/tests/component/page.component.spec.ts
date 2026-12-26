import { describe, expect, it } from 'vitest'
import { iconed, type Page, pageOf } from '@/page.js'
import { laidOutPage } from './support.js'

describe('pageOf', () => {
  it('finds every element of the page that holds the preview', () => {
    laidOutPage()
    const page: Page = pageOf(document)
    expect(page.frames.map((frame: HTMLIFrameElement): string => frame.id)).toStrictEqual([
      'adocent-frame-a',
      'adocent-frame-b',
    ])
    expect(page.badge.id).toBe('adocent-badge')
    expect(page.list.id).toBe('adocent-findings')
    expect(page.cardCloser.id).toBe('adocent-diff-close')
  })

  it('refuses a page lacking an element or holding one of another kind', () => {
    document.body.replaceChildren()
    expect(() => pageOf(document)).toThrow('The preview page holds no HTMLIFrameElement with the id adocent-frame-a')
    laidOutPage()
    const impostor: HTMLDivElement = document.createElement('div')
    impostor.setAttribute('id', 'adocent-badge')
    document.querySelector('#adocent-badge')?.replaceWith(impostor)
    expect(() => pageOf(document)).toThrow('The preview page holds no HTMLButtonElement with the id adocent-badge')
  })
})

// A rendering as its own document, with the head the conversion writes.
const renderingWith = (head: string): Document =>
  new DOMParser().parseFromString(`<html><head><title>Guide</title>${head}</head><body></body></html>`, 'text/html')

const tabIcon = (): string | null | undefined => document.querySelector('link[rel~="icon"]')?.getAttribute('href')

describe('iconed', () => {
  it('shows the icon a rendering names, and no icon again once the rendering names none', () => {
    laidOutPage()
    expect(tabIcon()).toBe('data:,')
    iconed(document, renderingWith('<link rel="icon" type="image/png" href="https://example.org/guide.png">'))
    expect(tabIcon()).toBe('https://example.org/guide.png')
    iconed(document, renderingWith('<link rel="shortcut icon" href="https://example.org/other.ico">'))
    expect(tabIcon()).toBe('https://example.org/other.ico')
    iconed(document, renderingWith('<link rel="stylesheet" href="https://example.org/style.css">'))
    expect(tabIcon()).toBe('data:,')
  })

  it('leaves the tab unchanged when it already shows the icon, and writes nothing into a page without one', () => {
    laidOutPage()
    const shown: Element | null = document.querySelector('link[rel~="icon"]')
    iconed(document, renderingWith(''))
    expect(document.querySelector('link[rel~="icon"]')).toBe(shown)
    expect(tabIcon()).toBe('data:,')
    shown?.remove()
    iconed(document, renderingWith('<link rel="icon" href="https://example.org/guide.png">'))
    expect(document.querySelector('link[rel~="icon"]')).toBeNull()
  })
})
