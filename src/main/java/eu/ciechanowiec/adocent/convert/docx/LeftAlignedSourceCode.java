package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleProperties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The source-code style of a converted DOCX, aligned left rather than justified.
 *
 * <p>The style the body text is written in is justified, and the converter builds the source-code
 * style on it without saying otherwise, so a code block inherits the justification and a word
 * processor spreads its tokens across the line. Code is read column by column, so the alignment it
 * was written with is the alignment it has to keep.
 */
record LeftAlignedSourceCode() implements PartTransform {

    private static final Pattern STYLE = Pattern.compile(
        "(?U)(<w:style\\b[^>]*w:styleId=\"SourceCode\"[^>]*>)(.*?)(</w:style>)", Pattern.DOTALL
    );

    private static final Pattern PROPERTIES = Pattern.compile("(?U)<w:pPr\\b[^>]*>(.*?)</w:pPr>", Pattern.DOTALL);

    private static final String CLOSING = "</w:pPr>";

    private static final String ALIGNMENT = "<w:jc ";

    private static final String ALIGNED = "<w:jc w:val=\"left\" />";

    @Override
    public String applied(String xml) {
        Matcher style = STYLE.matcher(xml);
        if (!style.find()) {
            return xml;
        }
        return xml.substring(0, style.start()) + style.group(1) + aligned(style.group(2))
            + style.group(3) + xml.substring(style.end());
    }

    /*
     * A style that already says how it is aligned is left as it is, so that an alignment a later
     * reference document declares is the one the code keeps.
     */
    private static String aligned(String body) {
        if (body.contains(ALIGNMENT)) {
            return body;
        }
        Matcher properties = PROPERTIES.matcher(body);
        return properties.find()
            ? body.substring(0, properties.start())
                + StyleProperties.closing(properties.group()) + ALIGNED + CLOSING
                + body.substring(properties.end())
            : "<w:pPr>" + ALIGNED + CLOSING + body;
    }
}
