package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.code.Highlighting;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.Pictures;

/**
 * What the writing of one document draws on beyond its DocBook: the pictures it shows and the
 * highlighting of its code.
 *
 * @param pictures     the pictures the document embeds
 * @param highlighting the highlighting the code of the document is split into tokens with
 */
record Resources(Pictures pictures, Highlighting highlighting) {
}
