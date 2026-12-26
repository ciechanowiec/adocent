package eu.ciechanowiec.adocent.convert.pdf;

/**
 * What the PDF holds for one PNG picture, its bytes in hexadecimal.
 *
 * @param stored  the bytes the stream stores
 * @param decoded the samples a reader decodes from the stream
 * @param mask    the samples a reader decodes from the mask of a split picture, or nothing
 * @param key     the range of each component the picture masks as transparent, or nothing
 */
record EmbeddedPicture(String stored, String decoded, String mask, String key) {
}
