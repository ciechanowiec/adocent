package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every heading style of a converted DOCX, given as much room under it as it is given over it.
 *
 * <p>The reference document leaves a heading a large space before and a small one after, while every
 * body paragraph contributes the same space above itself as below. The gap over a heading therefore
 * beats the gap under it, and the heading reads as belonging to the section it closes rather than to
 * the one it opens. Writing the space before into the space after makes the two sums equal, so a
 * heading floats evenly between what surrounds it.
 */
record SymmetricHeadingSpacing() implements PartTransform {

    private static final XmlRewrite STYLES
        = new XmlRewrite("(?U)<w:style\\b[^>]*w:styleId=\"Heading\\d\"[^>]*>.*?</w:style>");

    private static final Pattern SPACING = Pattern.compile("(?U)<w:spacing\\b[^/]*/>");

    private static final Pattern BEFORE = Pattern.compile("w:before=\"(\\d+)\"");

    private static final Pattern AFTER = Pattern.compile("w:after=\"\\d+\"");

    private static final String AFTER_NAME = "w:after=\"";

    @Override
    public String applied(String xml) {
        return STYLES.in(xml, style -> symmetric(style.group()));
    }

    private static String symmetric(String style) {
        Matcher spacing = SPACING.matcher(style);
        if (!spacing.find()) {
            return style;
        }
        String tag = spacing.group();
        Matcher before = BEFORE.matcher(tag);
        return before.find() ? XmlRewrite.once(style, tag, matched(tag, before.group(1))) : style;
    }

    /*
     * A style that already says how much room follows it has that amount written over. One that says
     * nothing has the amount written where the tag ends.
     */
    private static String matched(String tag, String before) {
        String written = AFTER_NAME + before + "\"";
        if (tag.contains(AFTER_NAME)) {
            return AFTER.matcher(tag).replaceAll(Matcher.quoteReplacement(written));
        }
        return tag.substring(0, tag.length() - 2) + written + " />";
    }
}
