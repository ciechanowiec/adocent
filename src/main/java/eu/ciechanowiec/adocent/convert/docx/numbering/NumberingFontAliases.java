package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Native heading and prose counters assigned to their reference's embedded companion fonts.
 *
 * <p>Font choices are changed without changing counters, restarts, indentation or text. Bullets and
 * the Korean, Hebrew and Chinese marker schemes retain their existing glyph fallback behavior.
 *
 * @param styles  the fonts inherited by paragraph styles
 * @param aliases the embedded faces available to numbering
 */
record NumberingFontAliases(StyleFonts styles, FontAliases aliases) implements PartTransform {

    private static final XmlRewrite LEVELS = new XmlRewrite("(?U)<w:lvl\\b[^>]*>.*?</w:lvl>");

    private static final Pattern FONTS = Pattern.compile("(?U)<w:rFonts\\b[^>]*/>");

    private static final Pattern OTHER_GLYPHS = Pattern.compile(
        "(?U)<w:numFmt\\b[^>]*w:val=\"(?:bullet|chosung|hebrew1|ideographDigital)\""
    );

    @Override
    public String applied(String xml) {
        return LEVELS.in(xml, level -> this.level(level.group()));
    }

    private String level(String level) {
        if (OTHER_GLYPHS.matcher(level).find()) {
            return level;
        }
        return this.withFont(level);
    }

    private String withFont(String level) {
        String original = FONTS.matcher(level).results().map(MatchResult::group).findFirst().orElse("");
        String inherited = original.isEmpty() ? this.styles().of("BodyText") : original;
        String selected = this.aliases().applied(inherited);
        if (selected.equals(inherited)) {
            return level;
        }
        return original.isEmpty() ? inserted(level, selected) : XmlRewrite.once(level, original, selected);
    }

    private static String inserted(String level, String selected) {
        return level.contains("<w:rPr>")
            ? XmlRewrite.once(level, "<w:rPr>", "<w:rPr>" + selected)
            : XmlRewrite.once(level, "</w:lvl>", "<w:rPr>" + selected + "</w:rPr></w:lvl>");
    }
}
