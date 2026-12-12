package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The paragraphs a footnote of a converted DOCX carries beyond its first, set on the line it draws.
 *
 * <p>A footnote of more than one paragraph writes its number on the first of them alone, so every
 * paragraph after it inherits the hanging indent of the footnote style with nothing to hang. Its first
 * line would then begin left of every other line of the footnote. Canceling the hang on such a
 * paragraph puts its first line where the rest of the footnote already is.
 */
public record AlignedFootnoteContinuations() implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    private static final Pattern STYLED = Pattern.compile("<w:pStyle w:val=\"FootnoteText\"\\s*/?>");

    private static final String ALIGNED = "<w:pStyle w:val=\"FootnoteText\" /><w:ind w:left=\""
        + CompactFootnotes.hanging() + "\" w:hanging=\"0\" />";

    private static final String NUMBERED = "<w:footnoteRef";

    private static final String INDENTED = "<w:ind ";

    @Override
    public String applied(String xml) {
        return PARAGRAPHS.in(xml, paragraph -> aligned(paragraph.group()));
    }

    /*
     * A paragraph carrying the number of its own footnote is the one the hang was meant for, and a
     * paragraph already saying how it is indented is one nothing here has to say anything about.
     */
    private static String aligned(String paragraph) {
        if (paragraph.contains(NUMBERED) || paragraph.contains(INDENTED)) {
            return paragraph;
        }
        Matcher styled = STYLED.matcher(paragraph);
        return styled.find() ? XmlRewrite.once(paragraph, styled.group(), ALIGNED) : paragraph;
    }
}
