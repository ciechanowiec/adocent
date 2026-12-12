package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every bullet list of a converted DOCX, set on the same ladder of margins the ordered lists stand on.
 *
 * <p>{@link OrderedLevels} hangs each ordered marker at the text column of the level above it, while
 * the converter leaves every bullet level on a ladder of its own. A bullet written under an ordered
 * item would then stand off the ladder its own parent set. The first bullet level is put at the text
 * column of the fourth ordered level, which is the depth the writing guideline turns from counting to
 * marking at, and the levels under it continue by one gutter each.
 */
record AlignedBulletLists() implements PartTransform {

    private static final XmlRewrite DEFINITIONS = new XmlRewrite("(?U)<w:abstractNum\\b[^>]*>.*?</w:abstractNum>");

    private static final XmlRewrite LEVELS = new XmlRewrite("<w:lvl w:ilvl=\"(\\d)\"[^>]*>.*?</w:lvl>");

    private static final Pattern FIRST_LEVEL
        = Pattern.compile("<w:lvl w:ilvl=\"0\">.*?</w:lvl>", Pattern.DOTALL);

    private static final Pattern INDENT = Pattern.compile("<w:ind w:left=\"\\d+\" w:hanging=\"360\" />");

    private static final String MARKED = "<w:numFmt w:val=\"bullet\" />";

    private static final int GUTTER = 360;

    private static final int TURNING = 4;

    @Override
    public String applied(String xml) {
        return DEFINITIONS.in(xml, definition -> aligned(definition.group()));
    }

    private static String aligned(String definition) {
        Matcher first = FIRST_LEVEL.matcher(definition);
        if (!first.find() || !first.group().contains(MARKED)) {
            return definition;
        }
        return LEVELS.in(definition, level -> laddered(level.group(), Integer.parseInt(level.group(1))));
    }

    private static String laddered(String level, int depth) {
        String written = "<w:ind w:left=\"" + (marker(depth) + GUTTER) + "\" w:hanging=\"" + GUTTER + "\" />";
        return INDENT.matcher(level).replaceAll(Matcher.quoteReplacement(written));
    }

    /*
     * The first bullet level begins at the left margin, the next levels each begin where the ordered
     * level above them writes its text, and the levels past the turning point continue by one gutter.
     */
    private static int marker(int depth) {
        if (depth == 0) {
            return 0;
        }
        List<Integer> columns = OrderedLevels.textLeft();
        return depth <= TURNING
            ? columns.get(depth - 1)
            : columns.get(TURNING - 1) + (depth - TURNING) * GUTTER;
    }
}
