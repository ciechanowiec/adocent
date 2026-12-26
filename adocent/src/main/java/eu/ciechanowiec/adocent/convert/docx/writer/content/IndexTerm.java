package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;

/**
 * An entry for an index, standing in running text.
 *
 * <p>No index is written, so the entry writes nothing. It still stands between the text on its two
 * sides, which are therefore never joined into one run across it.
 */
public record IndexTerm() implements Inline {

    @Override
    public void written(Runs runs) {
        runs.markup("");
    }

    @Override
    public String text() {
        return "";
    }
}
