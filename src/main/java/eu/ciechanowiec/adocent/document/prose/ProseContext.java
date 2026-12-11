package eu.ciechanowiec.adocent.document.prose;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParagraphForm;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.TableCell;
import java.util.List;
import java.util.Optional;

/**
 * What every piece of body prose is built with.
 *
 * <p>Prose is built the same way wherever it is written, so the three things that building it needs
 * travel together: where the sources are, what the attributes stand for, and which language the
 * sentences are to be split by. The sentences the reading has already split travel with them, so a
 * stretch of prose built more than once is split once.
 *
 * @param spans      the finder of the sources a node was written in
 * @param attributes the attributes to fill into the wording
 * @param language   the language the document is written in
 * @param split      the sentences the reading has already split its prose into
 */
public record ProseContext(NodeSpan spans, AttributeText attributes, Language language, SplitSentences split) {

    /**
     * Starts the context of a reading that has split no prose yet.
     *
     * @param spans      the finder of the sources a node was written in
     * @param attributes the attributes to fill into the wording
     * @param language   the language the document is written in
     */
    public ProseContext(NodeSpan spans, AttributeText attributes, Language language) {
        this(spans, attributes, language, new SplitSentences());
    }

    /**
     * Gives the context of a stretch of the same reading whose nodes are found by other spans.
     *
     * @param narrowed the finder of the sources the nodes of the stretch were written in
     * @return the context, sharing the sentences this one has already split
     */
    public ProseContext within(NodeSpan narrowed) {
        return new ProseContext(narrowed, this.attributes(), this.language(), this.split());
    }

    /**
     * Builds one paragraph out of the sources it was written in.
     *
     * @param fragment      the stretch of sources the paragraph was written in
     * @param listItem      the list item the paragraph is written in, when it is written in one
     * @param cell          the table cell the paragraph is written in, when it is written in one
     * @param continuations the paragraphs attached to this one by a list continuation
     * @return the paragraph
     */
    public Paragraph paragraph(
        SourceFragment fragment,
        Optional<ListItem> listItem,
        Optional<TableCell> cell,
        List<Paragraph> continuations
    ) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), this.sentences(fragment),
            listItem, cell, continuations, located(fragment), ParagraphForm.PROSE
        );
    }

    /**
     * Builds one paragraph that neither sits in a list item nor carries a continuation.
     *
     * @param fragment the stretch of sources the paragraph was written in
     * @return the paragraph
     */
    public Paragraph paragraph(SourceFragment fragment) {
        return this.paragraph(fragment, Optional.empty(), Optional.empty(), List.of());
    }

    /**
     * Builds one verse, whose source lines are the lines it renders as.
     *
     * @param fragment the stretch of sources the verse was written in
     * @param listItem the list item the verse is written in, when it is written in one
     * @return the verse
     */
    public Paragraph verse(SourceFragment fragment, Optional<ListItem> listItem) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), this.sentences(fragment),
            listItem, Optional.empty(), List.of(), located(fragment), ParagraphForm.VERSE
        );
    }

    /**
     * Retains the native title role independently of the wording's punctuation or source position.
     *
     * @param fragment the title's own source wording
     * @return the title as authored prose with explicit ownership
     */
    public Paragraph title(SourceFragment fragment) {
        return new Paragraph(
            this.attributes().filled(fragment.raw()), this.sentences(fragment),
            Optional.empty(), Optional.empty(), List.of(),
            located(fragment), ParagraphForm.BLOCK_TITLE
        );
    }

    private List<Sentence> sentences(SourceFragment fragment) {
        return this.split().of(new Sentences(fragment, this));
    }

    private static ParagraphLocation located(SourceFragment fragment) {
        return new ParagraphLocation(
            fragment.span(), fragment.firstLine(), fragment.lineCount(), fragment.lastColumn()
        );
    }
}
