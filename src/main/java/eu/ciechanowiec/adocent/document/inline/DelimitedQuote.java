package eu.ciechanowiec.adocent.document.inline;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A quote written between its delimiters, with the language role it may carry.
 *
 * <p>The plain form is {@code "+wording+"}. A quote in another language than the document's carries
 * its role around the plus signs, as {@code "[.lang-pl]#+Wstęp wolny+#"}, because AsciiDoc reads no
 * markup between plus signs and shows a role written there as text.
 *
 * @param role    the language role in its square brackets, empty for a quote in the plain form
 * @param wording the quoted wording, without the role and the delimiters
 */
public record DelimitedQuote(String role, String wording) {

    private static final String ROLE = "\\[\\.lang-[a-z]{2,3}(?:-[A-Za-z0-9]{1,8})*+]";

    /**
     * The expression of a whole quote in either form, for a pattern that reads past quotes.
     */
    public static final String EXPRESSION = "\"(?:(?<role>" + ROLE + ")#\\+(?<marked>(?s:(?!\\+#\").)*+)\\+#"
        + "|\\+(?<plain>(?s:(?!\\+\").)*+)\\+)\"";

    private static final Pattern QUOTE = Pattern.compile(EXPRESSION);

    private static final Pattern OPENING = Pattern.compile("\"(?:" + ROLE + "#)?\\+");

    private static final Pattern MARKS = Pattern.compile(
        "^\"(?:" + ROLE + "#(?=.*#\"$))?|(?:(?<=\\+)#)?\"$", Pattern.DOTALL
    );

    /*
     * A language role between the plus signs that wraps the whole text. The closing mark of a single
     * pair is followed by no letter or digit, so the same mark inside a word closes nothing. Wording
     * after the closing mark means that the role wraps a part of the text alone.
     */
    private static final Pattern ENCLOSED = Pattern.compile(
        "(?<role>" + ROLE + ")(?:"
            + "(?<double>##|__|\\*\\*)(?=\\S)(?<wide>(?:(?!\\k<double>).)++)(?<=\\S)\\k<double>"
            + "|(?<single>[#_*])(?=\\S)(?<narrow>(?:(?!\\k<single>(?!\\w)).)++)(?<=\\S)\\k<single>)",
        Pattern.DOTALL | Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final char QUOTATION_MARK = '"';

    /**
     * Reads a quote as it was written, delimiters included.
     *
     * @param written the written quote
     * @return the quote, absent when the delimiters are wrong or enclose a language role
     */
    public static Optional<DelimitedQuote> read(CharSequence written) {
        return delimited(written).filter(quote -> quote.moved().isEmpty());
    }

    /**
     * Gives the correct form of a quote whose delimiters enclose the language role of all its wording.
     *
     * <p>A role that wraps a part of the wording is wording of the source, so such a quote is correct.
     *
     * @param written the written quote, delimiters included
     * @return the quote with the role around the plus signs, absent when no role has to be moved
     */
    public static Optional<String> corrected(CharSequence written) {
        return delimited(written).flatMap(DelimitedQuote::moved);
    }

    /**
     * Says whether a text opens a quote anywhere with the delimiters of either form.
     *
     * @param text the text to read
     * @return whether the text holds opening delimiters
     */
    public static boolean opened(CharSequence text) {
        return OPENING.matcher(text).find();
    }

    /**
     * Gives where a quote that opens at one offset ends.
     *
     * @param text  the text the quote is written in
     * @param start the offset of the opening quotation mark
     * @return the offset after the closing quotation mark, absent when no whole quote opens there
     */
    public static OptionalInt end(CharSequence text, int start) {
        if (text.charAt(start) != QUOTATION_MARK) {
            return OptionalInt.empty();
        }
        Matcher quote = QUOTE.matcher(text).region(start, text.length());
        return quote.lookingAt() ? OptionalInt.of(quote.end()) : OptionalInt.empty();
    }

    /**
     * Leaves out the quotation marks and the language role around a written quote, whose plus signs
     * and wording stay.
     *
     * @param written the written quote, whatever its delimiters
     * @return the text a page shows when the plus signs take no effect
     */
    public static String unmarked(CharSequence written) {
        return MARKS.matcher(written).replaceAll("");
    }

    /**
     * Writes other content in place of the plus signs and the wording.
     *
     * @param content the content to show as the quote
     * @return the content between the quotation marks, inside the language role of this quote
     */
    public String around(String content) {
        String shown = this.role().isEmpty() ? content : this.role() + "#" + content + "#";
        return QUOTATION_MARK + shown + QUOTATION_MARK;
    }

    private Optional<String> moved() {
        Matcher enclosed = ENCLOSED.matcher(this.wording());
        return Optional.of(this.role()).filter(String::isEmpty).filter(_ -> enclosed.matches()).map(
            _ -> new DelimitedQuote(
                enclosed.group("role"),
                Optional.ofNullable(enclosed.group("wide")).orElseGet(() -> enclosed.group("narrow"))
            )
        ).map(quote -> quote.around("+" + quote.wording() + "+"));
    }

    private static Optional<DelimitedQuote> delimited(CharSequence written) {
        return Stream.of(QUOTE.matcher(written)).filter(Matcher::matches).map(
            quote -> Optional.ofNullable(quote.group("plain")).map(plain -> new DelimitedQuote("", plain))
                .orElseGet(() -> new DelimitedQuote(quote.group("role"), quote.group("marked")))
        ).findFirst();
    }
}
