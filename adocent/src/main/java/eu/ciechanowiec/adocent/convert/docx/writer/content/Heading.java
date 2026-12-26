package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import java.util.Optional;

/**
 * The heading of one section, at its level.
 *
 * <p>A heading is a paragraph in the heading style of its level and nothing else. The bookmark of
 * its identifier stands around the whole section, which the section writes. A heading opens a
 * passage, so the paragraph after it is a first paragraph.
 *
 * @param level    the level of the section, from one for the outermost
 * @param identity the identifier of the section, or nothing when it carries none
 * @param content  the running text of the heading
 */
public record Heading(int level, Optional<String> identity, Inlines content) implements Block {

    @Override
    public void written(Body body) {
        String properties = ParagraphStyle.properties("Heading%s".formatted(this.level()));
        body.element("<w:p>" + properties + Runs.of(body, this.content()) + "</w:p>");
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return this.content().text();
    }

    /**
     * Gives the same heading one level further in.
     *
     * @return the heading at the next level
     */
    public Heading shifted() {
        return new Heading(this.level() + 1, this.identity(), this.content());
    }
}
