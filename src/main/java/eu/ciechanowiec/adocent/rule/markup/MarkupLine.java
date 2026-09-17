package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One source line, read as a markup rule reads it.
 *
 * <p>What a line means depends on where it stands. A markup rule therefore never reads a line on its
 * own: it reads it together with the block it stands in, the table it may stand in, and the nesting
 * that decides whether a leading run of equals signs opens a section or merely sits inside one.
 * Carrying those three answers beside the text is what lets a rule state its own condition without
 * restating the classification that every other rule needs too.
 *
 * @param written the line as the document writes it
 * @param block   what the block the line stands in does to the line
 * @param inTable whether the line stands inside a table
 * @param nested  whether the line stands inside a delimited block of any other kind
 */
record MarkupLine(SourceLine written, MarkupBlock block, boolean inTable, boolean nested) {

    private static final Pattern CODE_SPAN = Pattern.compile("`+[^`]*`+");

    private static final Pattern QUOTED_PASSTHROUGH = Pattern.compile("\"\\+.*?\\+\"");

    private static final Pattern PASSTHROUGH_SPAN = Pattern.compile(
        "(?<![\\w\\\\])\\+{3}.*?\\+{3}|(?<![\\w\\\\+])\\+(?!\\+)[^+\\n]+\\+(?![\\w+])"
    );

    private static final Pattern HEADING = Pattern.compile("^(=+)\\s+\\S");

    /**
     * Gives the text of the line.
     *
     * @return the line as the document writes it
     */
    String text() {
        return this.written().text();
    }

    /**
     * Gives the one-based number of the line.
     *
     * @return where the line stands in the expanded sources
     */
    int number() {
        return this.written().number();
    }

    /**
     * Gives the text of the line without the whitespace around it.
     *
     * @return the stripped text
     */
    String token() {
        return this.text().strip();
    }

    /**
     * Says whether the document reads the line as markup of its own.
     *
     * @return whether the line stands outside every verbatim block and every comment
     */
    boolean prose() {
        return this.block() == MarkupBlock.PROSE;
    }

    /**
     * Gives the line with its monospaced spans blanked out.
     *
     * <p>Blanking replaces each character with a space, so the result is column for column the line
     * it masks and a rule may report what it finds at the column the mask gives it.
     *
     * @return the masked text
     */
    String codeMasked() {
        return codeMasked(this.text());
    }

    /**
     * Gives a stretch of text with its monospaced spans blanked out.
     *
     * @param text the text to mask
     * @return the masked text, character for character as long as the text it masks
     */
    static String codeMasked(String text) {
        return blanked(blanked(text, CODE_SPAN), QUOTED_PASSTHROUGH);
    }

    /**
     * Masks inline literal notation without moving the surrounding markup's source columns.
     *
     * @return the line with code and passthrough spans replaced by spaces
     */
    String markupMasked() {
        return blanked(this.codeMasked(), PASSTHROUGH_SPAN);
    }

    /**
     * Reads the line as a section heading.
     *
     * @return the level of the heading, or nothing when the line opens no section
     */
    Optional<Integer> heading() {
        if (!this.prose() || this.nested()) {
            return Optional.empty();
        }
        return HEADING.matcher(this.text()).results().findFirst().map(match -> match.group(1).length());
    }

    /**
     * Gives the span of a stretch of the line.
     *
     * @param startColumn the one-based column the stretch starts at
     * @param endColumn   the one-based column of the last character of the stretch
     * @return the span of that stretch
     */
    SourceSpan span(int startColumn, int endColumn) {
        return new SourceSpan(
            this.written().path(), this.number(), startColumn, this.number(), endColumn
        );
    }

    /**
     * Gives the span of one column of the line.
     *
     * @param column the one-based column
     * @return the span of that column alone
     */
    SourceSpan at(int column) {
        return this.span(column, column);
    }

    /**
     * Blanks every match of a pattern, keeping the geometry of the line.
     *
     * @param text    the text to blank in
     * @param pattern the pattern whose matches are blanked
     * @return the text with each match replaced by as many spaces as it held characters
     */
    static String blanked(String text, Pattern pattern) {
        StringBuilder built = new StringBuilder(text);
        pattern.matcher(text).results().forEach(match -> replace(built, match));
        return built.toString();
    }

    private static void replace(StringBuilder built, MatchResult match) {
        built.replace(match.start(), match.end(), " ".repeat(match.end() - match.start()));
    }
}
