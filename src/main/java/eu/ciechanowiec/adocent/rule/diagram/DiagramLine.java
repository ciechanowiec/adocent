package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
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

    private static final Pattern BORDER = Pattern.compile("(?<!\\S)[+-]+(?!\\S)");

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
     * Gives the corner columns of each local border segment.
     *
     * <p>Whitespace separates a border from an adjacent annotation or a taller neighbouring box.
     * A plus sign in ordinary wording or an arrow shaft supplies no border on its own.
     *
     * @return the zero-based columns of the corners, in written order
     */
    List<Integer> corners() {
        StringBuilder text = new StringBuilder();
        this.points().forEach(point -> text.appendCodePoint(Character.isBmpCodePoint(point) ? point : 'X'));
        return BORDER.matcher(text).results().filter(border -> border.group().indexOf('-') >= 0)
            .flatMap(
                border -> IntStream.range(border.start(), border.end()).filter(column -> this.at(column) == '+')
                    .boxed()
            ).toList();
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
