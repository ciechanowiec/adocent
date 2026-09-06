package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One line of the expanded sources as a structure rule reads it.
 *
 * <p>A structure rule reads markup that a wording rule leaves out, so it reads the line as its
 * author wrote it rather than the masked text. What it still needs to know is which of three
 * readings the line stands under: whether the document writes the line as wording at all, whether
 * the line sits in a table cell, and whether it sits inside a delimited block. Each of the three
 * changes what the markup on the line means, and each is settled once here rather than by every
 * rule that walks the lines.
 *
 * <p>The wording of the line is carried beside the line itself for the one question a structure
 * rule cannot answer from the markup: where the sentence an author wrote ends. A citation footnote
 * is written after the mark that ends the sentence, so the last character of the line is the last
 * character of the citation rather than of the sentence, and a rule reading the line alone would
 * read a cited sentence as one that never ended.
 *
 * @param written  the line as its author wrote it, together with where it was written
 * @param wording  the same line with everything that is not author-written wording blanked out
 * @param excluded whether the document writes no author wording on the line
 * @param inTable  whether the line sits between the delimiters of a table
 * @param nesting  how many delimited blocks contain the line
 */
record StructureLine(
    SourceLine written, String wording, boolean excluded, boolean inTable, int nesting
) {

    private static final Pattern HEADING = Pattern.compile("^(=+)\\s+\\S");

    /**
     * Says whether the line stands outside every delimited block.
     *
     * @return whether no delimited block contains the line
     */
    boolean topLevel() {
        return this.nesting() == 0;
    }

    /**
     * Gives the level of the heading the line is written as, if it is written as one.
     *
     * <p>The reading is of the markup alone. Whether the document writes the line as a heading of
     * its own section tree, rather than as a line that merely looks like one inside a block, is a
     * question the whole document answers rather than a single line.
     *
     * @return how many equals signs open the line, or an empty result when it opens no heading
     */
    Optional<Integer> heading() {
        Matcher found = HEADING.matcher(this.written().text());
        return found.find() ? Optional.of(found.group(1).length()) : Optional.empty();
    }

    /**
     * Gives the line with the whitespace at both ends removed.
     *
     * @return the text of the line, stripped
     */
    String token() {
        return this.written().text().strip();
    }

    /**
     * Gives the author-written wording of the line, with the whitespace at both ends removed.
     *
     * @return the wording of the line, stripped of the markup around it
     */
    String worded() {
        return this.wording().strip();
    }

    /**
     * Says whether the line carries nothing a rule can read.
     *
     * @return whether the line is blank or holds no author wording
     */
    boolean silent() {
        return this.excluded() || this.token().isEmpty();
    }

    /**
     * Says whether the line is one a rule may read markup off.
     *
     * @return whether the document writes the line as its own markup, outside any table cell
     */
    boolean markup() {
        return !this.excluded() && !this.inTable();
    }

    /**
     * Gives the span of one stretch of the line.
     *
     * @param startColumn the one-based column the stretch starts at
     * @param endColumn   the one-based column of the last character of the stretch
     * @return the span of that stretch, stated against the file the line was written in
     */
    SourceSpan span(int startColumn, int endColumn) {
        SourceLine line = this.written();
        return new SourceSpan(line.path(), line.number(), startColumn, line.number(), endColumn);
    }
}
