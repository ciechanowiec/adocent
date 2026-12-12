package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;

/**
 * A piece of code set in running text.
 *
 * <p>The code is written as one run in the verbatim character style, which takes the place of any
 * character style around it, such as the one of a link. A piece of code that holds nothing writes
 * nothing, though it still keeps the text around it from being joined across it.
 *
 * @param value the code
 */
public record Code(String value) implements Inline {

    /**
     * The character style code is set in.
     */
    public static final String STYLE = "VerbatimChar";

    @Override
    public void written(Runs runs) {
        if (!this.value().isEmpty()) {
            runs.styled(STYLE).text(this.value());
        }
    }

    @Override
    public String text() {
        return this.value();
    }
}
