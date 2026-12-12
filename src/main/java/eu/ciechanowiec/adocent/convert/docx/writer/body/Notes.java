package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The footnotes of one document, each written once it is numbered.
 *
 * <p>The blocks of a note are set in the footnote text style, whatever they stand inside in the body,
 * and only a note referred to from inside a list or a table sets its paragraphs without paragraph
 * semantics compact, as the paragraphs around the reference are.
 * A note that opens with a paragraph opens that paragraph with its number and a space. A note that
 * opens with anything else, or holds nothing, opens with a paragraph of its own holding the number
 * alone. The notes are kept in the order of their numbers.
 */
public final class Notes {

    private final SortedMap<Integer, String> written;

    /**
     * Starts the notes of a document, which holds none yet.
     */
    Notes() {
        this.written = new TreeMap<>();
    }

    /**
     * Writes one note.
     *
     * @param number  the number of the note
     * @param blocks  the blocks of the note
     * @param writing the writing of the document the note belongs to
     * @param compact whether the paragraphs without paragraph semantics of the note are set compact,
     *                as they are when the note is referred to from inside a list or a table
     */
    void written(int number, List<Block> blocks, Writing writing, boolean compact) {
        WrittenMarkup elements = new WrittenMarkup();
        Body body = new Body(writing, elements, new ParagraphLook(Optional.of(ParagraphStyle.NOTE), compact));
        body.written(marked(blocks));
        this.written.put(
            number, "<w:footnote w:id=\"%d\">%s</w:footnote>".formatted(number, elements.joined())
        );
    }

    /**
     * Gives every note written, in the order of their numbers.
     *
     * @return the notes, one element of the notes part each
     */
    public List<String> markup() {
        return List.copyOf(this.written.values());
    }

    private static List<Block> marked(List<Block> blocks) {
        List<Block> marked = new ArrayList<>(blocks);
        if (!blocks.isEmpty() && blocks.getFirst() instanceof Paragraph paragraph) {
            marked.set(0, paragraph.opened(new Inlines(List.of(new FootnoteMark(), new Space()))));
        } else {
            marked.addFirst(new Paragraph(Inlines.of(new FootnoteMark()), false));
        }
        return marked;
    }
}
