package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import java.util.List;

/**
 * What the head of a document says about it: its title, subtitle, authors, date, abstract and
 * copyright.
 *
 * <p>Each of them is written above the table of contents when the document says it, and carried in
 * the properties of the document.
 *
 * @param title     the title, empty when the document has none
 * @param subtitle  the subtitle, empty when the document has none
 * @param authors   the authors, each as the byline of one author
 * @param date      the date, empty when the document has none
 * @param summary   the blocks of the abstract, empty when the document has none
 * @param copyright the copyright statement, empty when the document has none
 */
record Head(
    Inlines title, Inlines subtitle, List<Inlines> authors, Inlines date, List<Block> summary,
    Inlines copyright
) {

    /**
     * Copies the authors and the abstract so that the head holds what it was given and nothing reaches
     * them after.
     */
    Head {
        authors = List.copyOf(authors);
        summary = List.copyOf(summary);
    }

    /**
     * Gives the head of a document that says nothing about itself.
     *
     * @return the empty head
     */
    static Head empty() {
        return new Head(Inlines.empty(), Inlines.empty(), List.of(), Inlines.empty(), List.of(), Inlines.empty());
    }

    /**
     * Gives the same head with an abstract, unless it already has one.
     *
     * @param blocks the blocks of the abstract
     * @return the head with its abstract
     */
    Head summarized(List<Block> blocks) {
        return this.summary().isEmpty()
            ? new Head(this.title(), this.subtitle(), this.authors(), this.date(), blocks, this.copyright())
            : this;
    }
}
