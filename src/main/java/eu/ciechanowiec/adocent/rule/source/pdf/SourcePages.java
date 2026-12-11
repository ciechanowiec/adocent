package eu.ciechanowiec.adocent.rule.source.pdf;

import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorPlace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The pages of an archived page-described document, measured against a locator naming pages.
 *
 * <p>The pages are counted as they follow one another in the file, which is all the extractor tells
 * apart. A document often prints numbers of its own that differ from that count: front matter numbered
 * apart, an article printed on the pages of the journal it appeared in, a chapter taken out of a book.
 * A locator written with the printed number is a locator the reader follows, so it is accepted as well:
 * the quote may stand on the pages the locator counts, or on pages each of which prints, as a number
 * standing on its own, one of the numbers the locator names. Only a locator that neither reading
 * leads to the quote is reported.
 *
 * <p>A number standing on its own is a run of digits no letter or digit touches and that is not part
 * of a decimal or grouped number. A printed number drawn as a picture is not text of its page, and a
 * number the page prints for another reason is read as its page number just the same.
 *
 * @param pages the pages, collapsed as the whole-file search collapses the text
 */
public record SourcePages(SourceLines pages) {

    private static final Pattern NUMERAL = Pattern.compile(
        "(?<![\\p{L}\\p{N}]|\\p{N}[.,])[0-9]+(?![\\p{L}\\p{N}]|[.,]\\p{N})"
    );

    /**
     * Splits the text a page-described document yields into its pages.
     *
     * @param read the text the extractor gave, with a form feed ending every page
     * @return the pages
     */
    public static SourcePages of(String read) {
        return new SourcePages(SourceLines.paged(read));
    }

    /**
     * Measures a quote against the pages a locator names.
     *
     * @param address the pages the locator names
     * @param quote   the quote, collapsed as the pages are
     * @param written the locator as it was written
     * @param path    the archive path of the document, as the entry writes it
     * @return what is wrong with the locator, absent when it leads to the quote
     */
    public Optional<Worded> fault(PageAddress address, String quote, String written, String path) {
        return Optional.of(address.span())
            .filter(named -> backward(named) || this.misses(quote, named))
            .flatMap(named -> this.unled(named, quote, written, path));
    }

    /*
     * A locator naming page 0 or a range ending before it starts names no pages whatever the
     * numbering, and one naming pages past the end of the file is told the count.
     */
    private Optional<Worded> unled(LineAddress named, String quote, String written, String path) {
        int count = this.pages().count();
        Worded counted = Worded.of(
            count == 1 ? SourceLocatorMessage.PAGES_BEYOND_ONE : SourceLocatorMessage.PAGES_BEYOND, written, path,
            count
        );
        if (backward(named)) {
            return Optional.of(counted);
        }
        Worded unprinted = Worded.of(SourceLocatorMessage.PAGES_UNPRINTED);
        return named.within(count)
            ? this.elsewhere(quote, written, path)
            : Optional.of(language -> counted.in(language) + unprinted.in(language));
    }

    private static boolean backward(LineAddress named) {
        return named.first() < 1 || named.first() > named.last();
    }

    /*
     * A locator misses the quote unless the pages it counts carry it or the quote stands on pages that
     * print a number the locator names.
     */
    private boolean misses(String quote, LineAddress named) {
        boolean counts = named.within(this.pages().count()) && this.pages().carries(quote, named);
        return !(quote.isEmpty() || counts || this.printed(quote, named));
    }

    private Optional<Worded> elsewhere(String quote, String written, String path) {
        return Optional.of(this.pages().occurrences(quote))
            .filter(found -> !found.isEmpty())
            .map(
                found -> Worded.of(
                    SourceLocatorMessage.PAGES_ELSEWHERE, written, path,
                    Worded.listed(found.stream().map(SourcePages::described).toList())
                )
            );
    }

    /*
     * Whether some occurrence of the quote stands on pages that each print a number the locator names.
     */
    private boolean printed(String quote, LineAddress named) {
        Map<Integer, Boolean> numbered = new HashMap<>();
        return this.pages()
            .spans(quote)
            .stream()
            .anyMatch(
                span -> IntStream.rangeClosed(span.first(), span.last())
                    .allMatch(page -> numbered.computeIfAbsent(page, _ -> this.prints(page, named)))
            );
    }

    private boolean prints(int page, LineAddress named) {
        BigInteger first = BigInteger.valueOf(named.first());
        BigInteger last = BigInteger.valueOf(named.last());
        Matcher numerals = NUMERAL.matcher(this.pages().text(page));
        return numerals.results()
            .map(numeral -> new BigInteger(numeral.group()))
            .anyMatch(number -> number.compareTo(first) >= 0 && number.compareTo(last) <= 0);
    }

    /*
     * Names pages of the file the way a locator writes them.
     */
    private static LocatorPlace described(LineAddress pages) {
        return pages.first() == pages.last()
            ? LocatorPlace.of(LocatorWord.PAGE, Integer.toString(pages.first()))
            : LocatorPlace.of(LocatorWord.PAGES, "%d-%d".formatted(pages.first(), pages.last()));
    }
}
