import { describe, expect, it } from 'vitest'
import { anchored, flashed, type Signed, signed, tinted } from '@/blocks.js'
import { bodyOf } from './support.js'

const rendering = (body: string): Document =>
  new DOMParser().parseFromString(`<html><body>${body}</body></html>`, 'text/html')

const signatures = (doc: Document): readonly string[] => signed(doc).map((entry: Signed): string => entry.signature)

const shownWindow = (): Window => {
  const view: Window | null = document.defaultView
  if (view === null) {
    throw new Error('The document has no window')
  }
  return view
}

const entry = (signature: string): Signed => ({ element: document.createElement('p'), signature })

describe('signed', () => {
  it('reads the mark a block carries among its other classes', () => {
    const doc: Document = rendering(
      '<div class="paragraph adocent-mark-12 other">Marked</div><div class="adocent-marker adocent-mark-x">Not</div>',
    )
    expect(signatures(doc)).toStrictEqual(['DIV|Marked'])
  })

  it('tells blocks apart by their tag and their own text', () => {
    const doc: Document = rendering(
      '<div class="paragraph adocent-mark-0"><p>One  <em>two</em>\n three</p></div>' +
        '<div class="ulist adocent-mark-1"><ul><li class="adocent-mark-2"><p>Item</p></li></ul></div>',
    )
    expect(signatures(doc)).toStrictEqual(['DIV|One two three', 'LI|Item'])
  })

  it('reads a cross-reference by its target, an image by its source, and a heading without its number', () => {
    const doc: Document = rendering(
      '<h2 class="adocent-mark-0">See <a href="#part">2. Part</a> and <a href="other.html">there</a></h2>' +
        '<div class="adocent-mark-1"><img src="images/a.png" alt="A"></div>' +
        '<div class="adocent-mark-2"><h3>1.2. Section</h3></div>',
    )
    expect(signatures(doc)).toStrictEqual(['H2|See #part and there', 'DIV|images/a.png', 'DIV|Section'])
  })

  it('leaves out generated numbers, the marks the preview draws, and blocks with a mark of their own', () => {
    const doc: Document = rendering(
      '<div class="adocent-mark-0">Text<sup class="footnote">[1]</sup><span class="adnum">3.</span>' +
        '<adocent-overlay>Badge</adocent-overlay><div class="adocent-mark-1">Inner</div><!-- note --></div>',
    )
    expect(signatures(doc)).toStrictEqual(['DIV|Text', 'DIV|Inner'])
  })

  it('leaves out blocks without text and elements whose mark is not a number', () => {
    const doc: Document = rendering('<div class="adocent-mark-0"> </div><div class="adocent-mark-x">Text</div>')
    expect(signatures(doc)).toStrictEqual([])
  })
})

describe('anchored', () => {
  it('keeps a new rendering at the top when the one it replaces was at the top', () => {
    const view: Window = shownWindow()
    view.scrollTo(0, 0)
    anchored(view, view, [entry('a')], [entry('a')])
    expect(view.scrollY).toBe(0)
  })

  it('keeps the reading position when no block can be matched', () => {
    const view: Window = shownWindow()
    view.scrollTo(0, 200)
    anchored(view, view, [entry('a')], [entry('b')])
    expect(view.scrollY).toBe(200)
    view.scrollTo(0, 0)
  })

  it('keeps the table of contents scrolled where it was', () => {
    bodyOf('<div id="toc"></div>')
    const toc: HTMLElement | null = document.querySelector('#toc')
    toc?.scrollTo({ top: 40 })
    anchored(shownWindow(), shownWindow(), [], [])
    expect(toc?.scrollTop).toBe(40)
  })
})

describe('flashed and tinted', () => {
  it('tints a block until its tint ends', () => {
    const element: HTMLParagraphElement = document.createElement('p')
    flashed(element)
    expect(element.classList.contains('adocent-changed')).toBe(true)
    element.dispatchEvent(new Event('animationend'))
    expect(element.classList.contains('adocent-changed')).toBe(false)
  })

  it('tints only the blocks whose text the replaced rendering lacked, counting repeated texts', () => {
    const next: readonly Signed[] = [entry('kept'), entry('new'), entry('twice'), entry('twice'), entry('twice')]
    tinted([entry('twice'), entry('kept'), entry('twice'), entry('removed')], next)
    expect(next.map((found: Signed): boolean => found.element.classList.contains('adocent-changed'))).toStrictEqual([
      false,
      true,
      false,
      false,
      true,
    ])
  })
})
