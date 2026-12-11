package eu.ciechanowiec.adocent.rule.structure.reading;

import java.util.regex.Pattern;

/**
 * The callout number one line opens a callout list item with, if it opens one at all.
 *
 * <p>A callout list is the list that annotates the verbatim block above it, and it numbers its items
 * by the numbers written into that block rather than by a marker of the six-level ladder the writing
 * guideline lays out. The number is written between angle brackets and is followed by whitespace and
 * then by wording, which is what separates a callout from the cross-reference that opens with the
 * same bracket.
 *
 * @param line the line to read the callout number of
 */
record CalloutMarker(StructureLine line) {

    private static final Pattern CALLOUT = Pattern.compile("^<\\d+>\\s+\\S");

    /**
     * Says whether the line opens a callout list item.
     *
     * @return whether a callout number opens the line
     */
    boolean opensItem() {
        return CALLOUT.matcher(this.line().token()).find();
    }
}
