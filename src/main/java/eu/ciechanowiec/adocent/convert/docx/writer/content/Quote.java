package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import java.util.ArrayList;
import java.util.List;

/**
 * Running text inside quotation marks.
 *
 * <p>The marks are written as characters of their own at both ends of the text, so each is joined
 * into the plain characters next to it and stands as a run of its own beside anything else.
 *
 * @param mark    the marks the text stands inside
 * @param content the quoted text
 */
public record Quote(QuoteMark mark, Inlines content) implements Inline {

    @Override
    public void written(Runs runs) {
        List<Inline> quoted = new ArrayList<>();
        quoted.add(new Characters(this.mark().opening()));
        quoted.addAll(this.content().items());
        quoted.add(new Characters(this.mark().closing()));
        runs.written(new Inlines(quoted));
    }

    @Override
    public String text() {
        return this.mark().opening() + this.content().text() + this.mark().closing();
    }
}
