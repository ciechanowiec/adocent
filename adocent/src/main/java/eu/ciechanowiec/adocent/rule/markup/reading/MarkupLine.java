package eu.ciechanowiec.adocent.rule.markup.reading;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.inline.DelimitedQuote;
import eu.ciechanowiec.adocent.document.line.MarkupBlock;
import eu.ciechanowiec.adocent.document.wording.QuotationWording;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One source line, read as a markup rule reads it.
 *
 * <p>The retained original line supplies diagnostic coordinates, while its active block context
 * keeps displayed source and comments apart from live markup.
 *
 * @param written the line as the document writes it
 * @param block   the active markup context
 */
public record MarkupLine(SourceLine written, MarkupBlock block) {

    private static final Pattern CODE_SPAN = Pattern.compile("`+[^`]*`+");

    private static final Pattern QUOTED_PASSTHROUGH = Pattern.compile(DelimitedQuote.EXPRESSION);

    private static final char HIDDEN = '-';

    /**
     * Gives the text of the line.
     *
     * @return the line as the document writes it
     */
    public String text() {
        return this.written().text();
    }

    /**
     * Gives the one-based number of the line in the file that writes it.
     *
     * <p>An include directive moves the lines below it, so this isn't the position of the line in the
     * expanded sources.
     *
     * @return where the line stands in its file
     */
    public int number() {
        return this.written().number();
    }

    /**
     * Says whether the document reads the line as markup of its own.
     *
     * @return whether the line stands outside every verbatim block and every comment
     */
    public boolean prose() {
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
    public String codeMasked() {
        return codeMasked(this.text());
    }

    /**
     * Gives a stretch of text with its monospaced spans blanked out.
     *
     * @param text the text to mask
     * @return the masked text, character for character as long as the text it masks
     */
    public static String codeMasked(String text) {
        return blanked(blanked(text, CODE_SPAN), QUOTED_PASSTHROUGH);
    }

    /**
     * Masks inline literal notation without moving the surrounding markup's source columns.
     *
     * @return the line with code and passthrough spans replaced by spaces
     */
    public String markupMasked() {
        return AnchorDeclarations.withoutPassthrough(this.codeMasked());
    }

    /**
     * Masks passthroughs and the backticks of quotation marks and apostrophes, which open no monospaced span.
     *
     * <p>A hyphen replaces each such backtick, because a space beside a formatting mark would keep that mark
     * from opening or closing its span.
     *
     * @return the masked text, column for column the line it masks
     */
    public String quotationMasked() {
        String read = AnchorDeclarations.withoutPassthrough(this.text());
        StringBuilder masked = new StringBuilder(read);
        QuotationWording.backticks(read).forEach(at -> masked.setCharAt(at, HIDDEN));
        return masked.toString();
    }

    /**
     * Gives the span of a stretch of the line.
     *
     * @param startColumn the one-based column the stretch starts at
     * @param endColumn   the one-based column of the last character of the stretch
     * @return the span of that stretch
     */
    public SourceSpan span(int startColumn, int endColumn) {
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
    public SourceSpan at(int column) {
        return this.span(column, column);
    }

    /**
     * Blanks every match of a pattern, keeping the geometry of the line.
     *
     * @param text    the text to blank in
     * @param pattern the pattern whose matches are blanked
     * @return the text with each match replaced by as many spaces as it held characters
     */
    public static String blanked(String text, Pattern pattern) {
        StringBuilder built = new StringBuilder(text);
        pattern.matcher(text).results().forEach(match -> replace(built, match));
        return built.toString();
    }

    private static void replace(StringBuilder built, MatchResult match) {
        built.replace(match.start(), match.end(), " ".repeat(match.end() - match.start()));
    }
}
