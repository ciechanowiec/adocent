package eu.ciechanowiec.adocent.convert.docx.writer;

import lombok.experimental.UtilityClass;

/**
 * The paragraph styles the writer names, and how a paragraph names one.
 */
@UtilityClass
final class ParagraphStyle {

    /**
     * The style of the first paragraph after a heading or after a block that is not a paragraph.
     */
    static final String FIRST = "FirstParagraph";

    /**
     * The style of every other paragraph of body text.
     */
    static final String BODY = "BodyText";

    /**
     * The style of a paragraph without paragraph semantics inside a list or a table.
     */
    static final String COMPACT = "Compact";

    /**
     * The style of the paragraphs of a block quotation.
     */
    static final String QUOTATION = "BlockText";

    /**
     * The style of the paragraphs of a footnote.
     */
    static final String NOTE = "FootnoteText";

    /**
     * Writes the element by which a paragraph names its style.
     *
     * @param style the style
     * @return the element naming it
     */
    static String markup(String style) {
        return "<w:pStyle w:val=\"%s\" />".formatted(style);
    }

    /**
     * Writes the paragraph properties that consist of a style alone.
     *
     * @param style the style
     * @return the paragraph properties naming it
     */
    static String properties(String style) {
        return "<w:pPr>" + markup(style) + "</w:pPr>";
    }
}
