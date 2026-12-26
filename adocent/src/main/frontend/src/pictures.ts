// The places a rendering shows an image whose file differs from the last commit. An image is found by
// the file its address names, wherever it stands, so an image inside a paragraph or at the end of an
// included file is found as surely as one in a block of its own. A drawing written into the page rather
// than loaded from its file has no address, so it is found by the blocks of the macros showing it.

import { type Located, markAt } from './marks.js'
import type { Mark, PictureChange } from './state.js'

// The path an address names once resolved and decoded, so two spellings of one file name agree.
const decodedPath = (address: string, base: string): string | undefined => {
  if (!URL.canParse(address, base)) {
    return undefined
  }
  try {
    return decodeURIComponent(new URL(address, base).pathname)
  } catch {
    return undefined
  }
}

const showing = (doc: Document, picture: PictureChange): readonly Element[] => {
  const wanted: string | undefined = decodedPath(picture.now, doc.baseURI)
  return wanted === undefined
    ? []
    : [...doc.querySelectorAll(':scope img[src]')].filter(
        (image: Element): boolean => decodedPath(image.getAttribute('src') ?? '', doc.baseURI) === wanted,
      )
}

/**
 * Finds every place a rendering shows a changed image: each image loaded from its file, or, when none
 * is, each block of a macro showing it.
 * @param doc the shown rendering.
 * @param located the index of the rendering.
 * @param picture the changed image.
 * @returns the places, in the order they stand in the rendering, each once.
 */
export const placesOf = (doc: Document, located: Located, picture: PictureChange): readonly Element[] => {
  const images: readonly Element[] = showing(doc, picture)
  if (images.length > 0) {
    return images
  }
  return picture.uses
    .flatMap((use: Mark): readonly Element[] => {
      const block: Element | null = doc.querySelector(`.adocent-mark-${String(markAt(located, use.path, use.line))}`)
      return block === null ? [] : [block]
    })
    .filter((block: Element, at: number, all: readonly Element[]): boolean => all.indexOf(block) === at)
}
