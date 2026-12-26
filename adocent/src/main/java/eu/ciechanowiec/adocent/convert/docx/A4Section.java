package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PageArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every section of a converted DOCX, pinned to the page {@link PageArea} describes.
 *
 * <p>A section that already declares a size or margins of its own has them replaced rather than
 * added to, because a word processor reads the first of each that a section declares. A section
 * declaring neither has the size written before the margins, which is the order the format states
 * the properties of a section in.
 */
record A4Section() implements PartTransform {

    private static final XmlRewrite SECTIONS = new XmlRewrite("(?U)(<w:sectPr\\b[^>]*>)(.*?)(</w:sectPr>)");

    private static final Pattern SIZE = Pattern.compile("(?U)<w:pgSz\\b[^/]*/?>");

    private static final Pattern MARGINS = Pattern.compile("(?U)<w:pgMar\\b[^/]*/?>");

    @Override
    public String applied(String xml) {
        return SECTIONS.in(
            xml,
            section -> section.group(1)
                + written(written(section.group(2), SIZE, PageArea.size()), MARGINS, PageArea.margins())
                + section.group(3)
        );
    }

    private static String written(String section, Pattern declared, String property) {
        Matcher found = declared.matcher(section);
        return found.find() ? XmlRewrite.once(section, found.group(), property) : section + property;
    }
}
