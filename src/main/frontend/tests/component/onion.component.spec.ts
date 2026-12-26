import { describe, expect, it } from 'vitest'
import { onionSkin } from '@/onion.js'
import { bodyOf, ignored, type Log, logged } from './support.js'

const laid = (onUnreadable: () => void): Document => {
  const doc: Document = bodyOf('')
  doc.body.append(...onionSkin(doc, { was: '/was.png', now: '/now.png' }, onUnreadable))
  return doc
}

const found = (doc: Document, selector: string): HTMLElement => {
  const element: HTMLElement | null = doc.querySelector<HTMLElement>(selector)
  if (element === null) {
    throw new Error(`Nothing matches ${selector}`)
  }
  return element
}

// Loads an image as a browser does, which the test DOM leaves out.
const loaded = (image: HTMLElement, width: number, height: number): void => {
  Reflect.defineProperty(image, 'naturalWidth', { value: width })
  Reflect.defineProperty(image, 'naturalHeight', { value: height })
  image.dispatchEvent(new Event('load'))
}

const fade = (doc: Document): string => found(doc, '.adocent-onion').style.getPropertyValue('--adocent-onion-fade')

describe('onionSkin', () => {
  it('opens half way between the images and follows the slider to either end', () => {
    const doc: Document = laid(ignored)
    const slider: HTMLElement = found(doc, 'input')
    expect(fade(doc)).toBe('0.5')
    const fades: readonly string[] = ['0', '100', '25'].map((value: string): string => {
      Reflect.set(slider, 'value', value)
      slider.dispatchEvent(new Event('input'))
      return fade(doc)
    })
    expect(fades).toStrictEqual(['0', '1', '0.25'])
  })

  it('sets the images to one scale once both are loaded', () => {
    const doc: Document = laid(ignored)
    const stage: HTMLElement = found(doc, '.adocent-onion')
    const was: HTMLElement = found(doc, '.adocent-onion-was')
    const now: HTMLElement = found(doc, '.adocent-onion-now')
    loaded(was, 200, 400)
    expect(stage.className).toBe('adocent-onion')
    loaded(now, 800, 100)
    expect(stage.className).toBe('adocent-onion adocent-onion-scaled')
    expect(stage.style.getPropertyValue('--adocent-onion-ratio')).toBe('2')
    expect([was.style.getPropertyValue('width'), now.style.getPropertyValue('width')]).toStrictEqual(['25%', '100%'])
  })

  it('reports an image as it was that the browser cannot show, and no other failure', () => {
    const failures: Log = logged()
    const doc: Document = laid((): void => {
      failures.record('unreadable')
    })
    found(doc, '.adocent-onion-now').dispatchEvent(new Event('error'))
    expect(failures.entries()).toStrictEqual([])
    found(doc, '.adocent-onion-was').dispatchEvent(new Event('error'))
    expect(failures.entries()).toStrictEqual(['unreadable'])
  })
})
