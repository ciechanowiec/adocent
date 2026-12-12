package eu.ciechanowiec.adocent.convert.docx.writer;

/**
 * What the writing of one document draws on beyond its DocBook: the pictures it shows and the
 * highlighting of its code.
 *
 * @param pictures     the pictures the document embeds
 * @param highlighting the highlighting the code of the document is split into tokens with
 */
record Resources(Pictures pictures, Highlighting highlighting) {
}
