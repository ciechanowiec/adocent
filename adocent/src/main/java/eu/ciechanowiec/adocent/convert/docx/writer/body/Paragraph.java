package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import java.util.ArrayList;
import java.util.List;

/**
 * One paragraph of running text.
 *
 * <p>A paragraph standing inside a block that sets its paragraphs in a style is written in that
 * style. Any other paragraph is body text: the first paragraph after a heading or after a block that
 * is not a paragraph is set in the first paragraph style, and every other one in the body text style.
 * A plain paragraph is a paragraph without paragraph semantics, such as the title of a formal
 * paragraph, and differs from a paragraph only inside a list or a table, where it is set compact.
 * Whether a paragraph stands inside a table is what the writing of the document remembers.
 *
 * @param content the running text of the paragraph
 * @param plain   whether the paragraph carries no paragraph semantics
 */
public record Paragraph(Inlines content, boolean plain) implements Block {

    @Override
    public void written(Body body) {
        boolean opening = body.writing().opening();
        boolean compact = body.look().compact() || body.writing().tabulating();
        ParagraphLook look = this.plain() && compact ? body.look().styled(ParagraphStyle.COMPACT) : body.look();
        List<String> properties = look.properties();
        String written = properties.isEmpty() ? bodyText(opening)
            : "<w:pPr>" + String.join("", properties) + "</w:pPr>";
        String runs = Runs.of(body, this.content());
        body.writing().paragraphWritten();
        body.element("<w:p>" + written + runs + "</w:p>");
    }

    @Override
    public String text() {
        return this.content().text();
    }

    private static String bodyText(boolean opening) {
        return ParagraphStyle.properties(opening ? ParagraphStyle.FIRST : ParagraphStyle.BODY);
    }

    /**
     * Gives the same paragraph, opening with more running text.
     *
     * @param opening the running text the paragraph opens with
     * @return the paragraph opening with it
     */
    public Paragraph opened(Inlines opening) {
        List<Inline> items = new ArrayList<>(opening.items());
        items.addAll(this.content().items());
        return new Paragraph(new Inlines(items), this.plain());
    }
}
