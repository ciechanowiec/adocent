package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.look.BookmarkName;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;

/**
 * Running text that links somewhere.
 *
 * <p>A target that opens with a number sign names a place in the document and is written as a link
 * to the bookmark of that name. Every other target is an address outside the document and is
 * written as a link through a relationship, one relationship to each address however often it is
 * linked to. The text of a link is set in the hyperlink character style. The relationship of a new
 * address is numbered only once the text is written, so a note inside the text is numbered first.
 *
 * @param target  where the link leads
 * @param content the text of the link
 */
public record Link(String target, Inlines content) implements Inline {

    /**
     * The character style the text of a link is set in.
     */
    public static final String STYLE = "Hyperlink";

    private static final String INTERNAL = "#";

    @Override
    public void written(Runs runs) {
        WrittenMarkup written = new WrittenMarkup();
        runs.into(written).styled(STYLE).written(this.content());
        runs.markup(this.opening(runs.body()) + written.joined() + "</w:hyperlink>");
    }

    private String opening(Body body) {
        return this.target().startsWith(INTERNAL)
            ? "<w:hyperlink w:anchor=\"%s\">".formatted(
                XmlText.escaped(BookmarkName.of(this.target().substring(INTERNAL.length())))
            )
            : "<w:hyperlink r:id=\"rId%d\">".formatted(body.writing().hyperlink(this.target()));
    }

    @Override
    public String text() {
        return this.content().text();
    }
}
