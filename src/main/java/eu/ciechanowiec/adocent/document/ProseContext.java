package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParagraphForm;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.TableCell;
import java.util.List;
import java.util.Optional;

/**
 * What every piece of body prose is built with.
 *
 * <p>Prose is built the same way wherever it is written, so the three things that building it needs
 * travel together: where the sources are, what the attributes stand for, and which language the
 * sentences are to be split by.
 *
 * @param spans      the finder of the sources a node was written in
 * @param attributes the attributes to fill into the wording
 * @param language   the language the document is written in
 */
record ProseContext(NodeSpan spans, AttributeText attributes, Language language) {

    /**
     * Builds one paragraph out of the sources it was written in.
     *
     * @param fragment      the stretch of sources the paragraph was written in
     * @param listItem      the list item the paragraph is written in, when it is written in one
     * @param cell          the table cell the paragraph is written in, when it is written in one
     * @param continuations the paragraphs attached to this one by a list continuation
     * @return the paragraph
     */
    Paragraph paragraph(
        SourceFragment fragment,
        Optional<ListItem> listItem,
        Optional<TableCell> cell,
        List<Paragraph> continuations
    ) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), new Sentences(fragment, this).all(),
            listItem, cell, continuations, located(fragment), ParagraphForm.PROSE
        );
    }

    /**
     * Builds one paragraph that neither sits in a list item nor carries a continuation.
     *
     * @param fragment the stretch of sources the paragraph was written in
     * @return the paragraph
     */
    Paragraph paragraph(SourceFragment fragment) {
        return this.paragraph(fragment, Optional.empty(), Optional.empty(), List.of());
    }

    /**
     * Builds one verse, whose source lines are the lines it renders as.
     *
     * @param fragment the stretch of sources the verse was written in
     * @param listItem the list item the verse is written in, when it is written in one
     * @return the verse
     */
    Paragraph verse(SourceFragment fragment, Optional<ListItem> listItem) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), new Sentences(fragment, this).all(),
            listItem, Optional.empty(), List.of(), located(fragment), ParagraphForm.VERSE
        );
    }

    /**
     * Retains the native title role independently of the wording's punctuation or source position.
     *
     * @param fragment the title's own source wording
     * @return the title as authored prose with explicit ownership
     */
    Paragraph title(SourceFragment fragment) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), new Sentences(fragment, this).all(),
            Optional.empty(), Optional.empty(), List.of(),
            located(fragment), ParagraphForm.BLOCK_TITLE
        );
    }

    private static ParagraphLocation located(SourceFragment fragment) {
        return new ParagraphLocation(
            fragment.span(), fragment.firstLine(), fragment.lineCount(), fragment.lastColumn()
        );
    }
}
