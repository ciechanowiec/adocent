package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The space one paragraph of a converted DOCX asks for above or below itself.
 *
 * <p>Several of the corrections settle a gap by writing an explicit space onto the paragraph on one
 * side of it, which always outranks whatever a style would have contributed. A paragraph that already
 * asks for a space has that side of it rewritten and keeps the other, a paragraph that asks for none
 * is given one, and a paragraph with nothing in it at all is given somewhere to carry it.
 *
 * <p>Where the space goes is fixed: a word processor reads the properties of a paragraph as a strict
 * sequence and drops one written out of turn, and a space follows the style of a paragraph and the
 * list it belongs to.
 */
@UtilityClass
public final class EdgeSpacing {

    private static final Pattern EMPTY = Pattern.compile("(?U)<w:p\\b([^>]*)/>", Pattern.DOTALL);

    private static final Pattern PROPERTIES = Pattern.compile(
        "(?U)<w:pPr\\b[^>]*>.*?</w:pPr>|<w:pPr\\b[^>]*/>", Pattern.DOTALL
    );

    private static final Pattern SPACING = Pattern.compile("(?U)<w:spacing\\b[^/]*/>");

    private static final List<Pattern> PRECEDING = List.of(
        Pattern.compile("(?U)<w:pStyle\\b[^/]*/>"), Pattern.compile("</w:numPr>")
    );

    /**
     * Writes the space one paragraph asks for on one of its sides.
     *
     * @param paragraph the paragraph to write onto
     * @param edge      the side to settle, which is the space before or the space after
     * @param value     the space that side asks for
     * @return the paragraph asking for that space on that side
     */
    public static String set(String paragraph, String edge, String value) {
        String written = "<w:spacing w:" + edge + "=\"" + value + "\" />";
        Matcher empty = EMPTY.matcher(paragraph);
        if (empty.matches()) {
            return "<w:p" + empty.group(1) + "><w:pPr>" + written + "</w:pPr></w:p>";
        }
        Matcher declared = PROPERTIES.matcher(paragraph);
        return !declared.find() || declared.group().endsWith("/>")
            ? opening(paragraph, written)
            : XmlRewrite.once(paragraph, declared.group(), spaced(declared.group(), edge, value, written));
    }

    /*
     * A paragraph that declares no properties of its own, opened on properties saying only how much
     * room it asks for.
     */
    private static String opening(String paragraph, String written) {
        int at = paragraph.indexOf('>') + 1;
        return paragraph.substring(0, at) + "<w:pPr>" + written + "</w:pPr>" + paragraph.substring(at);
    }

    private static String spaced(String properties, String edge, String value, String written) {
        Matcher declared = SPACING.matcher(properties);
        if (!declared.find()) {
            return inserted(properties, written);
        }
        String space = declared.group();
        String attribute = "w:" + edge + "=\"" + value + "\"";
        String rewritten = space.contains("w:" + edge + "=")
            ? space.replaceAll("w:" + edge + "=\"\\d+\"", Matcher.quoteReplacement(attribute))
            : space.substring(0, space.length() - 2) + attribute + " />";
        return XmlRewrite.once(properties, space, rewritten);
    }

    private static String inserted(String properties, String written) {
        int at = properties.indexOf('>') + 1;
        for (Pattern preceding : PRECEDING) {
            Matcher found = preceding.matcher(properties);
            if (found.find()) {
                at = Math.max(at, found.end());
            }
        }
        return properties.substring(0, at) + written + properties.substring(at);
    }
}
