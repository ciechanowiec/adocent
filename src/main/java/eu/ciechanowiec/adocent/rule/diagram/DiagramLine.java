package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * One line of a diagram, read as the columns a reader sees it drawn in.
 *
 * <p>The line is held as its code points rather than as its text, because a column of a diagram is a
 * character a reader sees and several of the characters a diagram is drawn with are stored in more
 * than one unit of a string. Reading the line this way is what makes the column a finding names the
 * column the drawing really stands at.
 *
 * <p>A column outside the line reads as a space. A drawing is ragged on the right by nature, so
 * asking what stands above or below a character usually asks about a line that ended earlier, and
 * the answer for such a column is the same as for a column the line drew nothing in.
 *
 * @param written the source line the diagram was drawn on
 * @param points  the code points of that line, one for each column a reader sees
 */
record DiagramLine(SourceLine written, List<Integer> points) {

    private static final int BLANK = ' ';

    private static final int FIRST_BOX = 0x2500;

    private static final int LAST_BOX = 0x257F;

    /**
     * Copies the code points so that the line stays the line it was read as.
     */
    DiagramLine {
        points = List.copyOf(points);
    }

    /**
     * Reads one source line as a line of a diagram.
     *
     * @param written the source line the diagram was drawn on
     * @return the line, read column by column
     */
    static DiagramLine of(SourceLine written) {
        return new DiagramLine(written, written.text().codePoints().boxed().toList());
    }

    @Override
    public List<Integer> points() {
        return List.copyOf(this.points);
    }

    /**
     * Counts the columns the line draws in.
     *
     * @return how many code points the line holds
     */
    int count() {
        return this.points.size();
    }

    /**
     * Gives the character standing in one column.
     *
     * @param column the zero-based column to read
     * @return the code point drawn there, or a space when the line draws nothing there
     */
    int at(int column) {
        return column < 0 || column >= this.count() ? BLANK : this.points.get(column);
    }

    /**
     * Says whether one column draws one of a set of characters.
     *
     * @param column the zero-based column to read
     * @param set    the characters the column may draw
     * @return whether the column draws one of them
     */
    boolean is(int column, String set) {
        return set.indexOf(this.at(column)) >= 0;
    }

    /**
     * Gives every column drawing one character.
     *
     * @param mark the character to look for
     * @return the zero-based columns it is drawn in, from left to right
     */
    List<Integer> columnsOf(char mark) {
        return IntStream.range(0, this.count()).filter(column -> this.at(column) == mark).boxed()
            .toList();
    }

    /**
     * Says whether the line is one a box is bordered with.
     *
     * <p>A border is drawn out of corners, a horizontal rule and the spaces between the boxes it
     * borders, and nothing else. A line that carries a letter or a digit is a label or a node rather
     * than a border, which is what keeps a plus sign written inside the text of a diagram from being
     * read as a corner of a box.
     *
     * @return whether the line draws a box border and nothing besides
     */
    boolean border() {
        return this.count() > 0
            && !this.columnsOf('+').isEmpty()
            && !this.columnsOf('-').isEmpty()
            && IntStream.range(0, this.count()).allMatch(column -> this.is(column, "+- "));
    }

    /**
     * Says whether the line draws with the box-drawing characters of the Unicode standard.
     *
     * @return whether any column draws one of them
     */
    boolean boxDrawn() {
        return this.points.stream().anyMatch(point -> point >= FIRST_BOX && point <= LAST_BOX);
    }

    /**
     * Counts the columns the line draws in once its trailing whitespace is left out.
     *
     * @return how many columns stand up to and including the last one drawing anything
     */
    int stripped() {
        return IntStream.rangeClosed(0, this.count())
            .map(counted -> this.count() - counted)
            .filter(counted -> counted == 0 || !Character.isWhitespace(this.at(counted - 1)))
            .findFirst()
            .orElse(0);
    }

    /**
     * Raises a finding about one column of this line.
     *
     * @param column  the zero-based column the rule objects to
     * @param message what the rule objects to
     * @return the finding, placed at the column a reader sees
     */
    Finding found(int column, String message) {
        int seen = column + 1;
        return new Finding(this.span(seen), message, Optional.empty());
    }

    private SourceSpan span(int column) {
        return new SourceSpan(
            this.written().path(), this.written().number(), column, this.written().number(), column
        );
    }
}
