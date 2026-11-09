import { describe, expect, it } from 'vitest'
import { classOf, fragmentOf, isElement } from '@/nodes.js'

describe('isElement', () => {
  it('tells an element from other nodes and targets', () => {
    expect(isElement(document.createElement('p'))).toBe(true)
    expect(isElement(document.createTextNode('text'))).toBe(false)
    expect(isElement(document)).toBe(false)
    expect(isElement(new EventTarget())).toBe(false)
    expect(isElement(null)).toBe(false)
  })
})

describe('fragmentOf', () => {
  it('keeps a fragment and writes a lone hash sign for none', () => {
    expect(fragmentOf('#part')).toBe('#part')
    expect(fragmentOf('')).toBe('#')
  })
})

describe('classOf', () => {
  it('reads the class attribute, empty when there is none', () => {
    const element: HTMLParagraphElement = document.createElement('p')
    expect(classOf(element)).toBe('')
    element.classList.add('one', 'two')
    expect(classOf(element)).toBe('one two')
  })
})
