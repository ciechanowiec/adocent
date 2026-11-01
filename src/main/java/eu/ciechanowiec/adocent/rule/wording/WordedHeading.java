package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One heading of a document, read as only the wording its author wrote for a reader.
 *
 * <p>A heading is markup and wording at once, and a rule that judges the heading itself needs both.
 * The equals signs and the columns come from the line as its author wrote it, while what the rule
 * judges comes from the same line with everything that is not author-written wording blanked out.
 * The two readings name the same columns, which is what lets a rule report a defect it found in the
 * wording at the place the markup puts it.
 *
 * <p>A heading written inside a verbatim block is an AsciiDoc example on display rather than a
 * heading of the document, and the masked reading has already blanked such a line out whole, so a
 * line whose masked reading carries no wording is not read as a heading here.
 *
 * @param written the line the heading was written on, as its author wrote it
 * @param masked  the same line with everything that is not author-written wording blanked out
 * @param level   how many equals signs open the heading, one for the document title, or the level the
 *                underline of a title written on two lines stands for
 * @param column  the one-based column the heading content starts at
 */
public record WordedHeading(SourceLine written, String masked, int level, int column) {

    private static final Pattern OPENING = Pattern.compile("^(=+)(\\s+)\\S");

    /*
     * A heading opens with equals signs, whitespace and then something that is not whitespace, which
     * is the same reading of a heading line that the structure rules take. The column the content
     * starts at is counted off the two groups rather than walked for, so the reading and the place a
     * finding is reported at are settled by one match.
     */
    static Optional<WordedHeading> of(SourceLine written, SourceLine masked) {
        Matcher opened = OPENING.matcher(written.text());
        return Optional.of(opened)
            .filter(Matcher::find)
            .map(found -> heading(written, masked, found))
            .filter(heading -> !heading.wording().isBlank());
    }

    /*
     * A title written on two lines opens with its own wording rather than with equals signs, so the
     * content starts at its first character that is not whitespace, and the level is the one its
     * underline stands for.
     */
    static Optional<WordedHeading> underlined(SourceLine written, SourceLine masked, int level) {
        String text = written.text();
        int column = text.length() - text.stripLeading().length() + 1;
        return Optional.of(new WordedHeading(written, masked.text(), level, column))
            .filter(heading -> !heading.wording().isBlank());
    }

    private static WordedHeading heading(SourceLine written, SourceLine masked, MatchResult found) {
        int level = found.group(1).length();
        return new WordedHeading(
            written, masked.text(), level, level + found.group(2).length() + 1
        );
    }

    /**
     * Gives the one-based column the heading line ends at.
     *
     * @return the column of the last character of the line, or the column the content starts at
     *         when the content is the last thing the line writes
     */
    public int endColumn() {
        return Math.max(this.column(), this.written().text().length());
    }

    /**
     * Gives the heading content as a reader reads it.
     *
     * @return the text of the heading line after the equals signs, with everything that is not
     *         author-written wording blanked out
     */
    public String wording() {
        return this.masked().substring(Math.min(this.column() - 1, this.masked().length()));
    }

    /**
     * Raises a finding about one stretch of this heading.
     *
     * @param startColumn the one-based column the stretch starts at
     * @param endColumn   the one-based column of the last character of the stretch
     * @param message     what the rule objects to
     * @return the finding, placed at those columns of the heading line
     */
    public Finding found(int startColumn, int endColumn, String message) {
        SourceLine line = this.written();
        return new Finding(
            new SourceSpan(line.path(), line.number(), startColumn, line.number(), endColumn),
            message,
            Optional.empty()
        );
    }

    /**
     * Raises a finding about the whole of this heading.
     *
     * @param message what the rule objects to
     * @return the finding, placed over every column the heading content covers
     */
    public Finding found(String message) {
        return this.found(this.column(), this.endColumn(), message);
    }
}
