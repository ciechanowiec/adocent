/**
 * The DOCX writer, which turns the DocBook a conversion renders into the raw DOCX the corrections
 * of a conversion then work on.
 *
 * <p>The writer reads the DocBook into blocks and inlines and writes them out against a reference
 * document. Every shape it writes is the shape the corrections expect to find: the styles a paragraph
 * names, where a bookmark stands, how runs are split, which parts the archive carries and in which
 * order. A DocBook element the writer has no reading for stops the conversion with an error naming
 * it, rather than being dropped from the document.
 *
 * <p>This package writes the document as a whole: its head, its sections and its parts. The subpackages
 * hold what that is written from, and none of them depends on this package.
 */
@NullMarked
package eu.ciechanowiec.adocent.convert.docx.writer;

import org.jspecify.annotations.NullMarked;
