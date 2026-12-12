package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Bookmark;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.LineBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Text laid out in a monospaced font line by line, as a literal block of the source is.
 *
 * <p>The text is one paragraph in the source code style, each line a run in the verbatim character
 * style, with a line break between every two lines and nothing for a line that holds nothing. A
 * layout that carries an identifier stands inside its bookmark. The layout is not a paragraph, so
 * it opens a passage and the paragraph after it is a first paragraph. Like any block of code, it has
 * no part in the plain text document properties carry.
 *
 * @param identity the identifier of the layout, or nothing when it carries none
 * @param lines    the lines of the text
 */
public record MonospacedLayout(Optional<String> identity, List<String> lines) implements Block {

    private static final String STYLE = "SourceCode";

    /**
     * Copies the lines so that the layout holds what it was given and nothing reaches them after.
     */
    public MonospacedLayout {
        lines = List.copyOf(lines);
    }

    @Override
    public void written(Body body) {
        Bookmark.around(
            this.identity(), body, inner -> inner.element(
                "<w:p><w:pPr>" + String.join("", inner.look().styled(STYLE).properties()) + "</w:pPr>"
                    + Runs.of(inner, this.content()) + "</w:p>"
            )
        );
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return "";
    }

    private Inlines content() {
        List<Inline> items = new ArrayList<>();
        for (int index = 0; index < this.lines().size(); index++) {
            if (index > 0) {
                items.add(new LineBreak());
            }
            items.add(new Code(this.lines().get(index)));
        }
        return new Inlines(items);
    }
}
