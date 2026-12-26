package eu.ciechanowiec.adocent.convert.docx.writer.body;

import java.util.List;

/**
 * A footnote, standing where its reference mark stands in running text.
 *
 * <p>The note is numbered before anything inside it, and its blocks are written into the notes of
 * the document at that moment, so whatever they hold is numbered right after the note. The mark in
 * the text is a run of its own in the footnote reference character style, whatever formatting it
 * stands inside.
 *
 * @param blocks the blocks of the note
 */
public record Footnote(List<Block> blocks) implements Inline {

    /**
     * The character style the reference mark of a footnote is set in.
     */
    static final String STYLE = "FootnoteReference";

    /**
     * Copies the blocks so that the note holds what it was given and nothing reaches them after.
     */
    public Footnote {
        blocks = List.copyOf(blocks);
    }

    @Override
    public void written(Runs runs) {
        Writing writing = runs.body().writing();
        int number = writing.identity();
        writing.notes().written(number, this.blocks(), writing, runs.body().look().compact());
        runs.markup(
            "<w:r><w:rPr><w:rStyle w:val=\"%s\" /></w:rPr><w:footnoteReference w:id=\"%d\" /></w:r>"
                .formatted(STYLE, number)
        );
    }

    @Override
    public String text() {
        return "";
    }
}
