package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The lines of a document a calculation may be written on, each with the lines around it.
 *
 * <p>The wording is the author-written view, in which everything no reader reads as wording is
 * already blanked. A line without an equals sign holds no calculation and is not read. A line whose source begins with
 * a space or a tab, as an indented literal
 * paragraph does, is not read. The marker opening a list item is read as spaces, so a calculation
 * written first in a bulleted item stands on its own. A line opening a list item starts a new block,
 * so no calculation wraps onto it from the line before, and none wraps from it onto that line. An
 * entry of an AsciiDoc bibliography list, an item opening with a {@code [[[id]]]} anchor, is not
 * read with its wrapped lines, because it describes a source rather than stating a calculation.
 *
 * @param masked  the author-written wording, line for line the expanded sources
 * @param written the expanded sources
 */
record CalculationLines(DocumentSource masked, DocumentSource written) {

    private static final Pattern ITEM = Pattern.compile("(?:\\*+|-|\\.+)[ \\t]");

    private static final Pattern ENTRY = Pattern.compile("(?:\\*+|-|\\.+)[ \\t]+\\[\\[\\[");

    /**
     * Gives the wording of one line with where a calculation on it may begin and end.
     *
     * @param number the one-based number of the line in the expanded sources
     * @return the line, absent when it writes no equals sign, when its source is indented or when it
     *         belongs to a bibliography entry
     */
    Optional<CalculationEdges> edges(int number) {
        if (this.passed(number)) {
            return Optional.empty();
        }
        boolean joinedBefore = this.flowing(number) && number > 1
            && CalculationEdges.wrapsAfter(this.masked().at(number - 1).text());
        String next = this.following(number);
        return Optional.of(
            new CalculationEdges(
                this.wording(number), joinedBefore, CalculationEdges.wrapsBefore(next), CalculationEdges.wordsBefore(
                    next
                )
            )
        );
    }

    /*
     * A line flows on from the line before it unless it opens a list item, which starts a new block.
     */
    private boolean flowing(int number) {
        return !ITEM.matcher(this.written().at(number).text()).lookingAt();
    }

    /*
     * The wording of the line after one when that line continues the same text, and nothing when it
     * opens a list item or there is none.
     */
    private String following(int number) {
        boolean continued = number < this.masked().count() && this.flowing(number + 1);
        return continued ? this.masked().at(number + 1).text() : "";
    }

    private boolean passed(int number) {
        String source = this.written().at(number).text();
        boolean indented = !source.isEmpty() && CalculationEdges.blank(source.charAt(0));
        boolean unequal = this.masked().at(number).text().indexOf('=') < 0;
        return unequal || indented || this.cited(number);
    }

    /*
     * The item a line belongs to opens at the nearest line at or above it that opens a list item,
     * unless a blank line comes first.
     */
    private boolean cited(int number) {
        int line = number;
        while (line > 0 && this.flowing(line) && !this.written().at(line).text().isBlank()) {
            line -= 1;
        }
        return line > 0 && ENTRY.matcher(this.written().at(line).text()).lookingAt();
    }

    private String wording(int number) {
        String wording = this.masked().at(number).text();
        Matcher marker = ITEM.matcher(this.written().at(number).text());
        return marker.lookingAt() ? " ".repeat(marker.end()) + wording.substring(marker.end()) : wording;
    }
}
