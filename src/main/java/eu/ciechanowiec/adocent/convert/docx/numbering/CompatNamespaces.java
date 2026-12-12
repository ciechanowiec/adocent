package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The numbering part of a converted DOCX, told which namespaces its markup speaks.
 *
 * <p>The converter declares the one namespace it writes in, but the Greek level of
 * {@link OrderedLevels} is written twice over in the markup a word processor uses for a scheme the
 * format does not name, and that markup speaks two namespaces more. Both are declared on the root
 * element, and the newer of the two is named as one a reader may skip, so a reader that does not know
 * it passes it by instead of refusing the part.
 */
record CompatNamespaces() implements PartTransform {

    private static final Pattern ROOT = Pattern.compile("(?U)<w:numbering\\b[^>]*>");

    private static final Pattern IGNORABLE = Pattern.compile("mc:Ignorable=\"([^\"]*)\"");

    private static final String COMPAT
        = "xmlns:mc=\"http://schemas.openxmlformats.org/markup-compatibility/2006\"";

    private static final String EXTENDED
        = "xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\"";

    private static final String COMPAT_PREFIX = "xmlns:mc=";

    private static final String EXTENDED_PREFIX = "xmlns:w14=";

    private static final String SKIPPABLE = "w14";

    @Override
    public String applied(String xml) {
        Matcher root = ROOT.matcher(xml);
        if (!root.find()) {
            return xml;
        }
        String tag = root.group();
        return XmlRewrite.once(xml, tag, skippable(declared(tag)));
    }

    private static String declared(String tag) {
        String written = tag;
        if (!written.contains(COMPAT_PREFIX)) {
            written = opened(written) + " " + COMPAT + ">";
        }
        if (!written.contains(EXTENDED_PREFIX)) {
            written = opened(written) + " " + EXTENDED + ">";
        }
        return written;
    }

    private static String skippable(String tag) {
        Matcher ignorable = IGNORABLE.matcher(tag);
        if (!ignorable.find()) {
            return opened(tag) + " mc:Ignorable=\"" + SKIPPABLE + "\">";
        }
        String named = ignorable.group(1);
        return List.of(named.split("\\s+")).contains(SKIPPABLE)
            ? tag
            : XmlRewrite.once(tag, ignorable.group(), "mc:Ignorable=\"" + named + " " + SKIPPABLE + "\"");
    }

    /*
     * The tag without the bracket that ends it, which is where another attribute is written.
     */
    private static String opened(String tag) {
        return tag.substring(0, tag.length() - 1);
    }
}
