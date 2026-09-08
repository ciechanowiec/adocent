package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.Sentence;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * The prose an author wrote under a list item and the renderer read as part of that item.
 *
 * <p>A blank line ends a list item. Prose written on the line directly below one therefore reaches
 * the reader inside that item rather than as the paragraph it was written as, and Asciidoctor
 * reports nothing about it. It is the mirror of a marker glued to the paragraph above it, and it is
 * silent for the same reason.
 *
 * <p>What separates it from an item wrapped over two lines is where a sentence begins. A wrapped
 * item runs one sentence across the break, while absorbed prose begins a sentence of its own at the
 * start of the line below. The writing guideline asks for a paragraph to be written as continuous
 * prose rather than a line per sentence, so a sentence opening a line under an item is an author
 * writing the next paragraph, not the same one.
 *
 * @param document the parsed document to read
 */
record AbsorbedProse(Document document) {

    private static final int FIRST_COLUMN = 1;

    /**
     * Gives the place the absorbed prose of every list item begins at.
     *
     * @return the place of the first line of prose each item swallowed, and nothing for an item that
     *         swallowed none
     */
    Set<LinePlace> all() {
        Collection<LinePlace> found = new HashSet<>();
        this.document()
            .body()
            .paragraphs()
            .stream()
            .filter(AbsorbedProse::header)
            .forEach(paragraph -> absorbed(paragraph).ifPresent(found::add));
        return Set.copyOf(found);
    }

    /*
     * The paragraph written on the line of an item, rather than one attached below it with a
     * continuation, which is a paragraph of its own and reaches the reader as one.
     */
    private static boolean header(Paragraph paragraph) {
        return paragraph.listItem()
            .filter(item -> item.span().startLine() == paragraph.span().startLine())
            .isPresent();
    }

    private static Optional<LinePlace> absorbed(Paragraph paragraph) {
        return paragraph.sentences()
            .stream()
            .filter(sentence -> opens(sentence, paragraph))
            .findFirst()
            .map(sentence -> LinePlace.opening(sentence.span()));
    }

    /*
     * A sentence that opens a line of its own below the line the item was written on. A sentence
     * beginning further along a line continues the wording the line above carries, wherever the
     * author broke it.
     */
    private static boolean opens(Sentence sentence, Paragraph paragraph) {
        return sentence.span().startLine() > paragraph.span().startLine()
            && sentence.span().startColumn() == FIRST_COLUMN;
    }
}
