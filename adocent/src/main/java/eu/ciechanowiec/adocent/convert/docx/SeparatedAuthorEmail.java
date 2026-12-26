package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The byline of a converted DOCX, with its author told apart from its address.
 *
 * <p>The converter joins the two with one space, so the byline reads as though the address were part
 * of the name. A bar between them says which half is which.
 */
record SeparatedAuthorEmail() implements PartTransform {

    private static final XmlRewrite BYLINE = new XmlRewrite(
        "<w:p>\\s*<w:pPr>\\s*<w:pStyle w:val=\"Author\"\\s*/>\\s*</w:pPr>.*?</w:p>"
    );

    private static final Pattern ADDRESS = Pattern.compile("(?U) ([\\w.+\\-]+@[\\w.\\-]+)");

    private static final String SEPARATOR = " | ";

    @Override
    public String applied(String xml) {
        return BYLINE.in(xml, byline -> separated(byline.group()));
    }

    /*
     * A byline already carrying the bar is left alone, so that a second run over one document does
     * not write a second bar into it.
     */
    private static String separated(String byline) {
        if (byline.contains(SEPARATOR)) {
            return byline;
        }
        Matcher address = ADDRESS.matcher(byline);
        return address.find()
            ? XmlRewrite.once(byline, address.group(), SEPARATOR + address.group(1))
            : byline;
    }
}
