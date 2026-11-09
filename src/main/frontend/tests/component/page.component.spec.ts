import { describe, expect, it } from 'vitest'
import { type Page, pageOf } from '@/page.js'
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
