package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The minimum automatic leading of a table paragraph carrying a framed code link.
 *
 * <p>A character border extends beyond the glyphs without reserving another line's space. The heavier
 * link frame needs a quarter line of leading to keep wrapped fragments apart. Larger automatic
 * leading and explicit fixed-height choices from a custom reference remain the author's choices.
 */
record CodeLinkSpacing() implements PartTransform {

    private static final int MINIMUM = 300;

    private static final Pattern SPACING = Pattern.compile("(?U)<w:spacing\\b[^>]*/>");

    private static final Pattern LINE = Pattern.compile("w:line=\"(\\d+)\"");

    private static final String RULE = "w:lineRule=";

    private static final String AUTOMATIC = "w:lineRule=\"auto\"";

    @Override
    public String applied(String xml) {
        String properties = ParagraphProperties.in(xml).orElse("");
        Matcher spacing = SPACING.matcher(properties);
        if (spacing.find() && keeps(spacing.group())) {
            return xml;
        }
        return EdgeSpacing.set(EdgeSpacing.set(xml, "line", String.valueOf(MINIMUM)), "lineRule", "auto");
    }

    private static boolean keeps(String spacing) {
        if (spacing.contains(RULE) && !spacing.contains(AUTOMATIC)) {
            return true;
        }
        Matcher line = LINE.matcher(spacing);
        return line.find() && Integer.parseInt(line.group(1)) >= MINIMUM;
    }
}
