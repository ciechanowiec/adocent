// The comparison of an image as it was with the image as it is, one laid over the other on one scale, with a
// slider that fades between the two.

import { type Overlaid, overlaidSizes, type Size } from './geometry.js'

/** The words naming an image as it is. */
export const AS_IT_IS: string = 'As it is'

const AS_IT_WAS: string = 'As it was'

const WHOLE_PERCENT: number = 100

const FADE_END: number = 100

// Both images show when the comparison opens, so what differs stands out before the slider is moved.
const FADE_START: number = 50

const percent = (share: number): string => `${String(share * WHOLE_PERCENT)}%`

const picture = (doc: Document, kind: string, caption: string, address: string): HTMLImageElement => {
  const image: HTMLImageElement = doc.createElement('img')
  image.setAttribute('class', kind)
  image.setAttribute('src', address)
  image.setAttribute('alt', caption)
  return image
}

const side = (doc: Document, caption: string): HTMLSpanElement => {
  const label: HTMLSpanElement = doc.createElement('span')
  label.replaceChildren(caption)
  return label
}

const sizeOf = (image: HTMLImageElement): Size => ({ width: image.naturalWidth, height: image.naturalHeight })

// Sets both images to one scale, once the size of each is known. Until then each fits the stage by itself.
const scaled = (stage: HTMLElement, was: HTMLImageElement, now: HTMLImageElement): void => {
  const sizes: Overlaid | undefined = overlaidSizes(sizeOf(was), sizeOf(now))
  if (sizes === undefined) {
    return
  }
  stage.style.setProperty('--adocent-onion-ratio', String(sizes.ratio))
  was.style.setProperty('width', percent(sizes.was))
  now.style.setProperty('width', percent(sizes.now))
  stage.classList.add('adocent-onion-scaled')
}

const slider = (doc: Document, stage: HTMLElement): HTMLInputElement => {
  const input: HTMLInputElement = doc.createElement('input')
  input.setAttribute('type', 'range')
  input.setAttribute('min', '0')
  input.setAttribute('max', String(FADE_END))
  input.setAttribute('value', String(FADE_START))
  input.setAttribute('aria-label', 'Fade from the image as it was to the image as it is')
  const faded = (): void => {
    stage.style.setProperty('--adocent-onion-fade', String(Number(input.value) / FADE_END))
  }
  input.addEventListener('input', faded)
  faded()
  return input
}

/** The addresses an image is served at as it was and as it is. */
export interface Versions {
  readonly was: string
  readonly now: string
}

/**
 * Lays an image as it was under the image as it is, with the slider that fades between them.
 * @param doc the document the comparison stands in.
 * @param versions the addresses of the two images.
 * @param onUnreadable what happens when the browser can't show the image as it was.
 * @returns the elements of the comparison.
 */
export const onionSkin = (doc: Document, versions: Versions, onUnreadable: () => void): readonly HTMLElement[] => {
  const stage: HTMLDivElement = doc.createElement('div')
  stage.setAttribute('class', 'adocent-onion')
  const was: HTMLImageElement = picture(doc, 'adocent-onion-was', AS_IT_WAS, versions.was)
  const now: HTMLImageElement = picture(doc, 'adocent-onion-now', AS_IT_IS, versions.now)
  for (const image of [was, now]) {
    image.addEventListener('load', (): void => {
      scaled(stage, was, now)
    })
  }
  was.addEventListener('error', onUnreadable)
  stage.append(was, now)
  const box: HTMLDivElement = doc.createElement('div')
  box.setAttribute('class', 'adocent-onion-box')
  box.append(stage)
  const fade: HTMLDivElement = doc.createElement('div')
  fade.setAttribute('class', 'adocent-onion-fade')
  fade.append(side(doc, AS_IT_WAS), slider(doc, stage), side(doc, AS_IT_IS))
  return [box, fade]
}
