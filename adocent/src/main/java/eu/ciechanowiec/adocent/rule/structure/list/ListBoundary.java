package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import java.util.regex.Pattern;

/**
 * One line judged on whether a list may legally open directly below it.
 *
 * <p>A list opens cleanly under a blank line, a continuation marker, a heading, a block delimiter, a
 * block title, a block attribute list, a comment, and another list item. Under anything else stands
 * a paragraph, and a marker written on the line directly below a paragraph is glued to that
 * paragraph rather than opening a list of its own. The same reading tells a rule walking upward
 * where the paragraph it is walking through began.
 *
 * @param line the line to judge
 */
record ListBoundary(StructureLine line) {

    private static final Pattern DELIMITER = Pattern.compile("={4,}|\\*{4,}|_{4,}|--|\\|={3,}");

    private static final Pattern BLOCK_TITLE = Pattern.compile("^\\.\\S");

    private static final String CONTINUATION = "+";

    private static final String ATTRIBUTES = "[";

    private static final String COMMENT = "//";

    /**
     * Says whether a list may legally open on the line directly below this one.
     *
     * @return whether the line carries no paragraph a marker below it could be glued to
     */
    boolean reached() {
        String token = this.line().token();
        return token.isEmpty() || CONTINUATION.equals(token) || this.marked(token);
    }

    private boolean marked(String token) {
        return this.line().heading().isPresent()
            || new ListMarker(this.line()).opensList()
            || DELIMITER.matcher(token).matches()
            || introduces(token);
    }

    /*
     * A block title, an attribute list and a comment each introduce whatever is written below them
     * rather than saying anything of their own, so a marker under one of them opens a list.
     */
    private static boolean introduces(String token) {
        return BLOCK_TITLE.matcher(token).find()
            || token.startsWith(ATTRIBUTES)
            || token.startsWith(COMMENT);
    }
}
