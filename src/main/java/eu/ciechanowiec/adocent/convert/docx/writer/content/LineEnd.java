package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;

/**
 * The end of a line of text read as it stands, such as a line of a verse.
 *
 * <p>The line end is written as a line break, a run of its own that carries no formatting. Unlike a
 * line break the author asks for in running text, it stands for nothing in plain text, so the lines
 * of a verse meet there in the text document properties carry.
 */
record LineEnd() implements Inline {

    @Override
    public void written(Runs runs) {
        runs.markup("<w:r><w:br /></w:r>");
    }

    @Override
    public String text() {
        return "";
    }
}
