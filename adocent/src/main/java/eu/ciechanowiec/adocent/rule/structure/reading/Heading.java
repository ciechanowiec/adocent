package eu.ciechanowiec.adocent.rule.structure.reading;

/**
 * One heading of a document, read twice over.
 *
 * <p>A heading is markup and wording at once, and the structure rules need both. The rules that
 * count levels read the equals signs the author wrote, shifted by the level offset in force where the
 * heading stands, as the rendered section tree shifts them, while the rules that judge the heading itself
 * read only what a reader reads, so the wording of a heading is taken from the author-written
 * wording view and the markup of it from the line. Both readings name the same columns, which is
 * what lets a rule report a defect it found in the wording at the place the markup puts it.
 *
 * @param line       the line the heading was written on
 * @param masked     the same line with everything that is not author-written wording blanked out
 * @param level      how many equals signs open the heading, one for the document title, or the level
 *                   the underline of a title written on two lines stands for, shifted by the level
 *                   offset in force where the heading is written
 * @param index      the zero-based position of the line among the lines of the document
 * @param underlined whether the title is written on two lines, so that no equals signs open it
 */
public record Heading(StructureLine line, String masked, int level, int index, boolean underlined) {

    /**
     * Gives the one-based column the heading content starts at.
     *
     * <p>The walk over the whitespace needs no bound. A line is read as a heading only where it
     * opens with equals signs followed by whitespace and then by something that is not whitespace,
     * or where it is the first line of a title written on two lines, which holds a letter or a digit,
     * so the character the walk is looking for is always written before the line ends.
     *
     * @return the column of the first character after the equals signs and the space behind them
     */
    public int column() {
        String text = this.line().written().text();
        int at = this.underlined() ? 0 : this.line().heading().orElse(0);
        while (Character.isWhitespace(text.charAt(at))) {
            at += 1;
        }
        return at + 1;
    }

    /**
     * Gives the one-based column the heading line ends at.
     *
     * @return the column of the last character of the line, or the first column of an empty line
     */
    public int endColumn() {
        return Math.max(this.column(), this.line().written().text().length());
    }

    /**
     * Gives the heading content as its author wrote it, markup included.
     *
     * @return the text of the heading line after the equals signs
     */
    public String written() {
        return this.line().written().text().substring(this.column() - 1);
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
}
