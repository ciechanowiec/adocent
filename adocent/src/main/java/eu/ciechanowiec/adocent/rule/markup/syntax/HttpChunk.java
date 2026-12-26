package eu.ciechanowiec.adocent.rule.markup.syntax;

/**
 * One chunk of a chunked body: its declared size, where its data starts and where the next line starts.
 *
 * @param size  the declared size, zero for the last chunk
 * @param data  the offset of the chunk data, or of the trailer section after the last chunk
 * @param after the offset after the data and its terminator, equal to the data offset for the last chunk
 */
record HttpChunk(long size, int data, int after) {
}
