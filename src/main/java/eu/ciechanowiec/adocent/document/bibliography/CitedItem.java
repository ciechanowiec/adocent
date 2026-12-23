package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.inline.DelimitedQuote;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One source item of a citation footnote, as it was written.
 *
 * <p>An item carries one source: the reference, then after a comma the locator, then after a colon
 * the quote. The locator stands alone where the source has no wording to quote, so an item is read as
 * the quoted form first and as the reference-and-locator form second. An item that reads as neither
 * is malformed, and the rule about the form of a footnote is what says so.
 *
 * <p>The quote is kept exactly as it was written, delimiters and language role included, because
 * whether the paired quotation mark and plus sign are there at all is a separate rule's question.
 *
 * @param written the text of the item, without the separator in front of or behind it
 * @param offset  the zero-based offset of the item in the expanded source
 */
public record CitedItem(String written, int offset) {

    private static final Pattern QUOTED = Pattern.compile(
        "^<<(" + AnchorIdentifier.TOKEN + ")>>(?:,\\s+((?:\"[^\"]*\"|`[^`]*`|:(?!\\s)|[^\":`])*+))?:\\s+(\\S.*)$",
        Pattern.DOTALL
    );

    private static final Pattern PLAIN = Pattern.compile(
        "^<<(" + AnchorIdentifier.TOKEN + ")>>,\\s+(\\S.*)$", Pattern.DOTALL
    );

    private static final Pattern REFERENCE_MARKUP = Pattern.compile("<<" + AnchorIdentifier.TOKEN + ">>");

    private static final int REFERENCE = 1;

    private static final int LOCATOR = 2;

    /**
     * Says whether the item is written in one of the two forms an item takes.
     *
     * @return whether the item reads as a source item at all
     */
    public boolean formed() {
        return this.quoted().map(
            match -> Optional.ofNullable(match.group(2)).filter(CitedItem::plainLocator).isPresent()
        ).orElseGet(
            () -> matched(PLAIN, this.written()).filter(match -> plainLocator(match.group(2)))
                .filter(match -> !DelimitedQuote.opened(match.group(2))).isPresent()
        );
    }

    /**
     * Gives the anchor identifier of the bibliography entry the item cites.
     *
     * @return the identifier, absent when the item is malformed
     */
    public Optional<String> reference() {
        return this.read().map(match -> match.group(REFERENCE));
    }

    /**
     * Gives the quote of the item exactly as it was written, delimiters included.
     *
     * @return the written quote, absent when the item carries no quote
     */
    public Optional<String> writtenQuote() {
        return this.quoted().map(match -> match.group(3));
    }

    /**
     * Gives the wording of a correctly delimited quote, without its delimiters and language role.
     *
     * @return the quoted wording, absent when the item carries no quote or the delimiters are wrong
     */
    public Optional<String> quote() {
        return this.delimited().map(DelimitedQuote::wording);
    }

    /**
     * Gives the quote read between its delimiters, together with the language role it carries.
     *
     * @return the quote, absent when the item carries no quote or the delimiters are wrong
     */
    public Optional<DelimitedQuote> delimited() {
        return this.writtenQuote().flatMap(DelimitedQuote::read);
    }

    /**
     * Gives the zero-based offset of the written quote in the expanded source.
     *
     * @return the offset, absent when the item carries no quote
     */
    public Optional<Integer> quoteOffset() {
        return this.quoted().map(match -> this.offset() + match.start(3));
    }

    /**
     * Gives the locator of a source item exactly as it was written, between the separators around it.
     *
     * @return the written locator, absent when the item writes no locator
     */
    public Optional<String> locator() {
        return this.read().flatMap(match -> Optional.ofNullable(match.group(LOCATOR)));
    }

    /**
     * Gives the zero-based offset of the locator of a source item in the expanded source.
     *
     * @return the offset, absent when the item writes no locator
     */
    public Optional<Integer> locatorOffset() {
        return this.read().flatMap(
            match -> Optional.ofNullable(match.group(LOCATOR)).map(_ -> this.offset() + match.start(LOCATOR))
        );
    }

    private static boolean plainLocator(String locator) {
        String markup = AnchorDeclarations.withoutPassthrough(locator);
        return !locator.isBlank() && !REFERENCE_MARKUP.matcher(markup).find();
    }

    private Optional<MatchResult> quoted() {
        return matched(QUOTED, this.written());
    }

    private Optional<MatchResult> read() {
        return this.quoted().or(() -> matched(PLAIN, this.written()));
    }

    private static Optional<MatchResult> matched(Pattern pattern, CharSequence text) {
        Matcher written = pattern.matcher(text);
        return Stream.of(written).filter(Matcher::matches).map(Matcher::toMatchResult).findFirst();
    }
}
