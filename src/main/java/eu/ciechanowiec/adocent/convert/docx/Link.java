package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;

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
record Link(String target, Inlines content) implements Inline {

    /**
     * The character style the text of a link is set in.
     */
    static final String STYLE = "Hyperlink";

    private static final String INTERNAL = "#";

    @Override
    public void written(Runs runs) {
        List<String> written = new ArrayList<>();
        runs.into(written).styled(STYLE).written(this.content());
        runs.markup(this.opening(runs.body()) + String.join("", written) + "</w:hyperlink>");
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
