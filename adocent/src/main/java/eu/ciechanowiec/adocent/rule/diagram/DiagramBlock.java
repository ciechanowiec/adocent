package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.DiagramMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * One drawing, read as the grid of columns a reader sees it in.
 *
 * <p>A row outside the block reads as a blank one. Asking what stands above the first line or below
 * the last one is how a rule finds out that nothing supports a character there, so the question has
 * an answer at the edges of the drawing rather than an error.
 *
 * @param lines    the lines the drawing is made of, in the order they are written
 * @param language the language of the drawing's text after block-role inheritance
 */
record DiagramBlock(List<DiagramLine> lines, Language language) {

    private static final int BLANK = ' ';

    /**
     * Copies the lines so that the drawing stays the drawing it was read as.
     */
    DiagramBlock {
        lines = List.copyOf(lines);
    }

    @Override
    public List<DiagramLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Counts the rows of the drawing.
     *
     * @return how many lines the drawing is made of
     */
    int height() {
        return this.lines.size();
    }

    /**
     * Gives one row of the drawing.
     *
     * @param row the zero-based row to read
     * @return the line drawn there
     */
    DiagramLine line(int row) {
        return this.lines.get(row);
    }

    /**
     * Gives the character standing in one place of the drawing.
     *
     * @param row    the zero-based row to read
     * @param column the zero-based column to read
     * @return the code point drawn there, or a space when the drawing draws nothing there
     */
    int at(int row, int column) {
        return row < 0 || row >= this.height() ? BLANK : this.line(row).at(column);
    }

    /**
     * Says whether one place of the drawing draws one of a set of characters.
     *
     * @param row    the zero-based row to read
     * @param column the zero-based column to read
     * @param set    the characters the place may draw
     * @return whether the place draws one of them
     */
    boolean is(int row, int column, String set) {
        return set.indexOf(this.at(row, column)) >= 0;
    }

    /**
     * Words a message about the drawing in the language of its text.
     *
     * @param message   the identity of the message
     * @param arguments the values the message names
     * @return the message, in the language of the drawing
     */
    String said(DiagramMessage message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.language(), arguments);
    }
}
