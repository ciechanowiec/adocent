package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.Placement;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.TableCell;
import java.util.List;
import java.util.Optional;

/**
 * What every piece of body prose is built with.
 *
 * <p>Prose is built the same way wherever it is written, so the four things that building it needs
 * travel together: where the sources are, what the attributes stand for, which language the
 * sentences are to be split by, and which of the written characters are author wording.
 *
 * @param spans      the finder of the sources a node was written in
 * @param attributes the attributes to fill into the wording
 * @param language   the language the document is written in
 * @param wording    the author wording of the document
 */
record ProseContext(NodeSpan spans, AttributeText attributes, Language language, ProseWording wording) {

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
            this.attributes().filled(fragment.raw()),
            new Sentences(fragment, placement(listItem, cell), this).all(),
            listItem,
            cell,
            continuations,
            fragment.span()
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
     * Gives the heading one fragment holds, read as one sentence of author wording.
     *
     * @param fragment the stretch of the heading line the heading wording is written on
     * @param text     the heading, attribute references filled in
     * @return the heading as a sentence placed as a heading, spanning the whole fragment
     */
    Sentence heading(SourceFragment fragment, String text) {
        String raw = fragment.raw();
        return this.wording().sentence(
            fragment, this.wording().of(fragment, Placement.HEADING), new WrittenSentence(0, raw.length(), text),
            Placement.HEADING
        );
    }

    /*
     * A list may be written in a table cell, and prose of an item of such a list is read as prose of
     * the item, because the item is the nearer of the two.
     */
    private static Placement placement(Optional<ListItem> listItem, Optional<TableCell> cell) {
        if (listItem.isPresent()) {
            return Placement.LIST_ITEM;
        }
        return cell.isPresent() ? Placement.TABLE_CELL : Placement.BODY;
    }
}
