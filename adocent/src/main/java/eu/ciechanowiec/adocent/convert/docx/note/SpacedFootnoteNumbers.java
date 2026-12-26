package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.MatchResult;

/**
 * Every footnote of a converted DOCX, separated from its own number by exactly one tab.
 *
 * <p>The footnote style {@link CompactFootnotes} writes hangs its number and sets its text from a
 * tab stop on the line the rest of the footnote shares, so a footnote sits on that line when it
 * reads number, tab, text. A number is as wide as it has digits, and a word space after it would put
 * the text of every footnote in a different place and the second line of each in a third. The tab
 * puts all of them on the stop. The space the converter writes is therefore written back as the tab,
 * and a space the following text opens with is folded into the separator rather than counted twice.
 */
public record SpacedFootnoteNumbers() implements PartTransform {

    private static final String PROPERTIES = "(?:<w:rPr>(?:(?!</w:rPr>).)*?</w:rPr>)?";

    private static final String SEPARATOR = "<w:r><w:tab /></w:r>";

    private static final XmlRewrite NUMBERS = new XmlRewrite(
        "(?U)(<w:r\\b[^>]*>(?:(?!</w:r>).)*?<w:footnoteRef\\s*/>\\s*</w:r>)"
            + "(?:<w:r\\b[^>]*>" + PROPERTIES + "<w:t(?: [^>]*)?> </w:t></w:r>)?"
            + "(?:<w:r\\b[^>]*>" + PROPERTIES + "\\s*<w:tab\\s*/>\\s*</w:r>)?"
            + "((?:<w:r\\b[^>]*>" + PROPERTIES + "<w:t(?: [^>]*)?> ?)?)"
    );

    @Override
    public String applied(String xml) {
        return NUMBERS.in(xml, SpacedFootnoteNumbers::separated);
    }

    private static String separated(MatchResult footnote) {
        String opened = footnote.group(2);
        String text = opened.endsWith(" ") ? opened.substring(0, opened.length() - 1) : opened;
        return footnote.group(1) + SEPARATOR + text;
    }
}
