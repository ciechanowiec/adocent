package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;

/**
 * The table of contents of a converted document, as a field a word processor fills.
 *
 * <p>The table is a content control holding a paragraph in the heading style of a table of contents,
 * with the title of the table, and a paragraph holding the field. The field gathers headings down to
 * the fifth level as links, and is left empty and marked as needing an update, so the corrections of
 * a conversion fill it.
 *
 * @param title the title of the table
 */
public record TableOfContents(String title) {

    /**
     * Writes the table of contents.
     *
     * @param body the body the table stands in
     * @return its markup
     */
    public String markup(Body body) {
        return "<w:sdt><w:sdtPr><w:docPartObj><w:docPartGallery w:val=\"Table of Contents\" /><w:docPartUnique />"
            + "</w:docPartObj></w:sdtPr><w:sdtContent><w:p>" + ParagraphStyle.properties("TOCHeading")
            + Runs.of(body, TextTokens.of(this.title())) + "</w:p><w:p><w:r>"
            + "<w:fldChar w:fldCharType=\"begin\" w:dirty=\"true\" />"
            + "<w:instrText xml:space=\"preserve\">TOC \\o &quot;1-5&quot; \\h \\z \\u</w:instrText>"
            + "<w:fldChar w:fldCharType=\"separate\" /><w:fldChar w:fldCharType=\"end\" /></w:r></w:p>"
            + "</w:sdtContent></w:sdt>";
    }
}
