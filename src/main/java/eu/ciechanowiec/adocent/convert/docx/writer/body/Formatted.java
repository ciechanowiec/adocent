package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;

/**
 * Running text inside one kind of character formatting.
 *
 * <p>The formatting is added to whatever formatting the text already stands inside, so that nested
 * formatting is written as the properties of every level together.
 *
 * @param formatting the formatting the text stands inside
 * @param content    the text
 */
public record Formatted(Formatting formatting, Inlines content) implements Inline {

    @Override
    public void written(Runs runs) {
        runs.formatted(this.formatting()).written(this.content());
    }

    @Override
    public String text() {
        return this.content().text();
    }
}
