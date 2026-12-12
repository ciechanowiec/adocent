package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The footnote styles of a converted DOCX, set to the size and the indent the footnote area reads at.
 *
 * <p>The reference document declares nothing of its own for them, so a footnote inherits the size and
 * the paragraph spacing of the body text, and one footnote is one paragraph, so that spacing shows up
 * between footnotes. The styles are pinned instead to ten points with no spacing at all, and the
 * distance between two footnotes becomes the distance between two lines of one.
 *
 * <p>The number hangs left of the line every line of text shares, and the text is set from a tab
 * stop at that line. A footnote reading number, space, text aligns itself only while the number is
 * one digit wide: the second line of the hundredth footnote would otherwise begin a long way left of
 * the first, because the hang cannot be the width of every number at once. The stop is wide enough
 * for the number of the last footnote a document of this size carries and is to be widened again for
 * a document carrying more.
 *
 * <p>Block content inside a footnote opens with no number, so it is given a plain indent to the same
 * line rather than a hanging one.
 */
public record CompactFootnotes() implements PartTransform {

    private static final int HANGING = 260;

    private static final XmlRewrite STYLES = new XmlRewrite(
        "(?U)(<w:style\\b[^>]*w:styleId=\"(FootnoteText|FootnoteBlockText)\"[^>]*>)(.*?)(</w:style>)"
    );

    private static final Pattern PROPERTIES = Pattern.compile("(?U)<w:pPr\\b[^>]*>(.*?)</w:pPr>", Pattern.DOTALL);

    private static final Pattern SPACING = Pattern.compile("(?U)<w:spacing\\b[^/]*/>");

    private static final Pattern INDENT = Pattern.compile("(?U)<w:ind\\b[^/]*/>");

    private static final String COMPACT = "<w:spacing w:before=\"0\" w:after=\"0\" />";

    private static final String STOP
        = "<w:tabs><w:tab w:val=\"left\" w:pos=\"" + HANGING + "\" /></w:tabs>";

    private static final Map<String, String> WRITTEN = Map.of(
        "FootnoteText",
        COMPACT + STOP + "<w:ind w:left=\"" + HANGING + "\" w:hanging=\"" + HANGING + "\" />",
        "FootnoteBlockText",
        COMPACT + "<w:ind w:left=\"" + HANGING + "\" w:firstLine=\"0\" />"
    );

    private static final String SIZED = "<w:rPr><w:sz w:val=\"20\" /><w:szCs w:val=\"20\" /></w:rPr>";

    /**
     * Gives the width the footnote number hangs by, which the footnote part aligns to as well.
     *
     * @return the width, in twentieths of a point
     */
    static int hanging() {
        return HANGING;
    }

    @Override
    public String applied(String xml) {
        return STYLES.in(xml, CompactFootnotes::compact);
    }

    private static String compact(MatchResult style) {
        String written = WRITTEN.getOrDefault(style.group(2), "");
        return style.group(1) + sized(indented(style.group(3), written)) + style.group(4);
    }

    private static String indented(String body, String written) {
        Matcher properties = PROPERTIES.matcher(body);
        if (!properties.find()) {
            return body + "<w:pPr>" + written + "</w:pPr>";
        }
        String stripped = INDENT.matcher(SPACING.matcher(properties.group()).replaceAll(""))
            .replaceAll("");
        return body.substring(0, properties.start()) + StyleProperties.closing(stripped) + written
            + "</w:pPr>" + body.substring(properties.end());
    }

    /*
     * A style that already says what size it reads at keeps that size, so that a size a later
     * reference document declares is the size the footnotes keep.
     */
    private static String sized(String body) {
        return body.contains("<w:sz ") ? body : body + SIZED;
    }
}
