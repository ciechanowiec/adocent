import { describe, expect, it } from 'vitest'
import type { Drawn } from '@/changes.js'
import { indexed, type Located } from '@/marks.js'
import {
  type Chosen,
  changesPlaced,
  changesRemoved,
  markedElement,
  markersPlaced,
  markersRemoved,
  markFor,
  measuredChanges,
  targetOf,
  viewMarked,
} from '@/rails.js'
import type { Change, Finding, PictureChange } from '@/state.js'
import { bodyOf, ignored, type Log, logged } from './support.js'

const located: Located = indexed([
  { path: 'guide.adoc', line: 1 },
  { path: 'guide.adoc', line: 3 },
  { path: 'guide.adoc', line: 6 },
  { path: 'guide.adoc', line: 7 },
])

const shown = (): Document =>
  bodyOf(
    '<div id="content">' +
      '<div class="sect1 adocent-mark-0"><h2>Heading</h2>' +
      '<div class="paragraph adocent-mark-1"><p>Paragraph</p></div>' +
      '<div class="ulist adocent-mark-2"><ul><li class="adocent-mark-3"><p>Item</p><div>Attached</div></li></ul></div>' +
      '</div></div>',
  )

const finding = (line: number, severity: string): Finding => ({
  path: 'guide.adoc',
  line,
  column: 1,
  severity,
  rule: 'Rule.Id',
  message: `Message ${String(line)}`,
})

const change = (line: number, count: number): Change => ({
  path: 'guide.adoc',
  line,
  count,
  removed: 1,
  was: [],
  now: [],
})

const drawn = (top: number, bottom: number, isDeleted: boolean): Drawn => ({
  top,
  bottom,
  deleted: isDeleted,
  changes: [change(top, isDeleted ? 0 : 1)],
  pictures: [],
  key: `guide.adoc:${String(top)}`,
})

describe('markFor and markedElement', () => {
  it('finds the block holding the line of a finding', () => {
    const doc: Document = shown()
    expect(markFor(located, finding(4, 'error'))).toBe(1)
    expect(markedElement(doc, 1)?.className).toBe('paragraph adocent-mark-1')
  })

  it('finds no block for a line no block holds or a mark the rendering lacks', () => {
    const doc: Document = shown()
    expect(markFor(located, { ...finding(4, 'error'), path: 'other.adoc' })).toBe(-1)
    expect(markedElement(doc, -1)).toBeNull()
    expect(markedElement(doc, 99)).toBeNull()
  })
})

describe('targetOf', () => {
  it('takes the heading of a section, the text of a list item, and any other block whole', () => {
    const doc: Document = shown()
    expect(targetOf(markedElement(doc, 0) ?? doc.body).tagName).toBe('H2')
    expect(targetOf(markedElement(doc, 3) ?? doc.body).tagName).toBe('P')
    expect(targetOf(markedElement(doc, 1) ?? doc.body).className).toBe('paragraph adocent-mark-1')
  })

  it('takes a section without a heading and an item without text whole', () => {
    bodyOf('<div class="sect2 adocent-mark-0"></div><ul><li class="adocent-mark-1"></li></ul>')
    expect(targetOf(markedElement(document, 0) ?? document.body).className).toBe('sect2 adocent-mark-0')
    expect(targetOf(markedElement(document, 1) ?? document.body).tagName).toBe('LI')
  })
})

describe('markersPlaced', () => {
  it('draws one dot per block holding findings, in the color of its worst finding', () => {
    const doc: Document = shown()
    const clicked: Log = logged()
    const marks: readonly number[] = markersPlaced(
      doc,
      {
        findings: [
          finding(4, 'warning'),
          finding(1, 'warning'),
          finding(5, 'error'),
          { ...finding(2, 'error'), path: 'x.adoc' },
        ],
        located,
        stale: false,
        active: 0,
      },
      (mark: number): void => {
        clicked.record(String(mark))
      },
    )
    expect(marks).toStrictEqual([1, 0])
    const dots: readonly Element[] = [...doc.querySelectorAll(':scope #adocent-markers button')]
    expect(dots.map((dot: Element): string => dot.className)).toStrictEqual([
      'adocent-marker adocent-marker-error',
      'adocent-marker adocent-marker-warning adocent-active',
    ])
    expect(dots[0]?.getAttribute('title')).toBe('warning Rule.Id: Message 4\nerror Rule.Id: Message 5')
    expect(doc.querySelector(':scope #adocent-markers')?.classList.contains('adocent-stale')).toBe(false)
    for (const dot of dots) {
      dot.dispatchEvent(new MouseEvent('click'))
    }
    expect(clicked.entries()).toStrictEqual(['1', '0'])
  })

  it('draws the dots of stale findings anew in place of those drawn before', () => {
    const doc: Document = shown()
    markersPlaced(doc, { findings: [finding(1, 'error')], located, stale: false, active: undefined }, ignored)
    markersPlaced(doc, { findings: [finding(3, 'error')], located, stale: true, active: undefined }, ignored)
    expect(doc.querySelectorAll(':scope [id="adocent-markers"]')).toHaveLength(1)
    expect(doc.querySelector(':scope #adocent-markers')?.classList.contains('adocent-stale')).toBe(true)
    markersRemoved(doc)
    expect(doc.querySelector(':scope #adocent-markers')).toBeNull()
  })

  it('draws nothing in a document no window shows', () => {
    const doc: Document = document.implementation.createHTMLDocument('Rendering')
    expect(
      markersPlaced(doc, { findings: [finding(1, 'error')], located, stale: false, active: undefined }, ignored),
    ).toStrictEqual([])
  })
})

describe('measuredChanges', () => {
  it('measures no mark for blocks that show nothing', () => {
    const doc: Document = shown()
    expect(measuredChanges(doc, located, [change(3, 1), change(4, 0), change(99, 0)], [])).toStrictEqual([])
  })

  it('measures a list by its first item, and a list without marked items whole', () => {
    expect(measuredChanges(shown(), located, [change(6, 1), change(1, 0)], [])).toStrictEqual([])
    bodyOf('<div class="olist adocent-mark-2"><ol><li>Unmarked</li></ol></div>')
    expect(measuredChanges(document, located, [change(6, 1), change(5, 0)], [])).toStrictEqual([])
  })

  it('measures no mark for an image shown in a block that shows nothing', () => {
    const doc: Document = bodyOf('<div class="imageblock adocent-mark-1"><img src="plan.png" alt="Plan"></div>')
    const image: PictureChange = {
      path: 'plan.png',
      now: '/plan.png?update=1',
      was: undefined,
      added: true,
      uses: [{ path: 'guide.adoc', line: 3 }],
    }
    expect(measuredChanges(doc, located, [], [image])).toStrictEqual([])
  })
})

const styled = (element: HTMLElement | undefined, property: string): string =>
  element === undefined ? 'missing' : element.style.getPropertyValue(property)

describe('changesPlaced', () => {
  it('draws a stretch for changed lines and a cut for deleted ones, beside the text and on the ruler', () => {
    const doc: Document = shown()
    const ruler: HTMLDivElement = document.createElement('div')
    const chosen: Log = logged()
    const keys: readonly string[] = changesPlaced(
      doc,
      ruler,
      { marks: [drawn(10, 40, false), drawn(60, 60, true)], update: 4, active: 'guide.adoc:60|4' },
      (mark: Chosen): void => {
        chosen.record(mark.key)
      },
    )
    expect(keys).toStrictEqual(['guide.adoc:10|4', 'guide.adoc:60|4'])
    const marks: readonly HTMLElement[] = [...doc.querySelectorAll<HTMLElement>(':scope #adocent-changes button')]
    expect(marks.map((mark: HTMLElement): string => mark.className)).toStrictEqual([
      'adocent-stretch',
      'adocent-cut adocent-active',
    ])
    expect([styled(marks[0], 'top'), styled(marks[0], 'height'), styled(marks[1], 'height')]).toStrictEqual([
      '10px',
      '30px',
      '',
    ])
    expect(marks.map((mark: HTMLElement): string | null => mark.getAttribute('title'))).toStrictEqual([
      'Show what changed since the last commit',
      'Show what was deleted since the last commit',
    ])
    for (const mark of marks) {
      mark.dispatchEvent(new MouseEvent('click'))
    }
    expect(chosen.entries()).toStrictEqual(['guide.adoc:10|4', 'guide.adoc:60|4'])
    const ticks: readonly HTMLElement[] = [...ruler.querySelectorAll<HTMLElement>('button')]
    expect(ticks.map((tick: HTMLElement): string => tick.className)).toStrictEqual([
      'adocent-tick adocent-tick-changed',
      'adocent-tick adocent-tick-deleted',
    ])
    expect(styled(ticks[0], 'height')).toMatch(/px$/u)
    expect(styled(ticks[1], 'height')).toBe('')
    const band: Element | null = ruler.firstElementChild
    expect([band?.className, band?.getAttribute('aria-hidden')]).toStrictEqual(['adocent-view', 'true'])
    changesRemoved(doc)
    expect(doc.querySelector(':scope #adocent-changes')).toBeNull()
    changesRemoved(null)
  })

  it('scrolls the start of a change to the top of the screen, wherever its tick is clicked', () => {
    const doc: Document = shown()
    const ruler: HTMLDivElement = document.createElement('div')
    globalThis.scrollTo(0, 100)
    changesPlaced(
      doc,
      ruler,
      {
        marks: [drawn(300, 900, false), drawn(1200, 1200, true), drawn(-95, -60, false)],
        update: 1,
        active: undefined,
      },
      ignored,
    )
    const positions: readonly number[] = [...ruler.querySelectorAll('button')].flatMap(
      (tick: HTMLButtonElement): readonly number[] =>
        [0, 40].map((clientY: number): number => {
          tick.dispatchEvent(new MouseEvent('click', { clientY }))
          return globalThis.scrollY
        }),
    )
    globalThis.scrollTo(0, 0)
    expect(positions.map((position: number): number => Math.max(position, 0))).toStrictEqual([
      384, 384, 1284, 1284, 0, 0,
    ])
  })

  it('draws one band for the part of the document on the screen, behind the ticks', () => {
    const view: Window | null = document.defaultView
    if (view === null) {
      throw new Error('The document has no window')
    }
    const ruler: HTMLDivElement = document.createElement('div')
    ruler.append(document.createElement('button'))
    viewMarked(ruler, view)
    viewMarked(ruler, view)
    const bands: readonly HTMLElement[] = [...ruler.querySelectorAll<HTMLElement>(':scope > .adocent-view')]
    expect(bands).toHaveLength(1)
    expect(ruler.firstElementChild).toBe(bands[0])
    expect([styled(bands[0], 'top'), styled(bands[0], 'height')]).toStrictEqual([
      '0px',
      `${String(view.innerHeight)}px`,
    ])
  })

  it('draws nothing in a document no window shows', () => {
    const doc: Document = document.implementation.createHTMLDocument('Rendering')
    const ruler: HTMLDivElement = document.createElement('div')
    expect(
      changesPlaced(doc, ruler, { marks: [drawn(1, 2, false)], update: 1, active: undefined }, ignored),
    ).toStrictEqual([])
    expect(ruler.children).toHaveLength(0)
  })
})
