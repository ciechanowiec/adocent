package eu.ciechanowiec.adocent.convert;

import java.util.regex.MatchResult;

/**
 * Every footnote of a converted DOCX, separated from its own number by exactly one space.
 *
 * <p>The hanging indent {@link CompactFootnotes} gives the footnote style is the width of a
 * superscript number and one word space, so a footnote sits on the line the style draws only when it
 * reads number, space, text, which is also how a footnote written by hand afterwards reads. The
 * converter already writes that space, and every other shape is written back as it: a tab an older
 * adocent left behind is dropped, and a space the following text opens with is folded into the
 * separator instead of being counted twice.
 */
record SpacedFootnoteNumbers() implements PartTransform {

    private static final String PROPERTIES = "(?:<w:rPr>(?:(?!</w:rPr>).)*?</w:rPr>)?";

    private static final String SEPARATOR = "<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>";

    private static final XmlRewrite NUMBERS = new XmlRewrite(
        "(<w:r\\b[^>]*>(?:(?!</w:r>).)*?<w:footnoteRef\\s*/>\\s*</w:r>)"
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
