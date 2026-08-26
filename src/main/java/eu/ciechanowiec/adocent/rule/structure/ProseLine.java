package eu.ciechanowiec.adocent.rule.structure;

import java.util.regex.Pattern;

/**
 * One line judged on whether the document writes prose on it.
 *
 * <p>A structure rule that counts paragraphs or words counts what a reader reads as running text. A
 * heading, a block title, a block attribute list, a continuation marker, a table row, a callout, a
 * block macro standing alone, a preprocessor directive and a block delimiter each carry meaning
 * without carrying prose, so none of them is counted. What the author-written wording view already
 * blanks out is left out before this judgement is reached at all.
 *
 * @param line the line to judge
 */
record ProseLine(StructureLine line) {

    private static final Pattern ORDERED = Pattern.compile("^\\.+\\s+\\S");

    private static final Pattern CALLOUT = Pattern.compile("^\\s*<\\d+>\\s+\\S");

    private static final String STANDALONE = "=[:|/+";

    private static final Pattern BLOCK_MACRO = Pattern.compile("^\\p{Alpha}[\\p{Alnum}_-]*::\\S*\\[");

    /**
     * Says whether the document writes prose on the line.
     *
     * @return whether the line carries running text a reader reads
     */
    boolean prose() {
        String token = this.line().token();
        return this.line().markup() && !token.isEmpty() && written(token);
    }

    private static boolean written(CharSequence token) {
        return STANDALONE.indexOf(token.charAt(0)) < 0
            && !BLOCK_MACRO.matcher(token).find()
            && opened(token);
    }

    private static boolean opened(CharSequence token) {
        char first = token.charAt(0);
        return switch (first) {
            case '<' -> CALLOUT.matcher(token).find();
            case '.' -> ORDERED.matcher(token).find();
            default -> true;
        };
    }
}
