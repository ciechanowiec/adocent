package eu.ciechanowiec.adocent.document;

/**
 * One sentence of a stretch of written prose, before its author wording is read.
 *
 * @param start the offset of the first character of the sentence in the stretch
 * @param end   the offset just past the last character of the sentence
 * @param text  the text of the sentence, attribute references filled in
 */
record WrittenSentence(int start, int end, String text) {
}
