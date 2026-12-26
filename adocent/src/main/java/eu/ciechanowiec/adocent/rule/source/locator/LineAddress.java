package eu.ciechanowiec.adocent.rule.source.locator;

import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.wording.LocatorForm;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The lines of an archived text file that a locator names.
 *
 * <p>A locator is read as a line address only when it is written in one of the exact forms the
 * guideline's "a file and line" takes here: {@code line N} or {@code lines N-M}, or their Polish
 * equivalents {@code wiersz N} or {@code wiersze N-M}, alone or after the name of the file and a
 * comma. The name has to be the archived file's own name or the path its entry records, because a
 * locator naming another file says nothing about this one. Every other locator is not read at all,
 * so an author who addresses a text file some other way is never asked for this form.
 *
 * <p>A number too long to be a line number of any file is kept as the largest number there is,
 * which is past the end of every file.
 *
 * @param first the one-based number of the first line named
 * @param last  the one-based number of the last line named
 */
public record LineAddress(int first, int last) {

    private static final Pattern FORM = LocatorForm.LINE.pattern();

    private static final BigInteger LARGEST = BigInteger.valueOf(Integer.MAX_VALUE);

    /**
     * Reads the line address a locator writes.
     *
     * @param locator the locator as it was written
     * @param files   the names the archived file goes by
     * @return the address, absent when the locator is not written as one or names another file
     */
    public static Optional<LineAddress> read(String locator, Collection<String> files) {
        return read(FORM, locator, files);
    }

    /**
     * Reads a span of numbered parts that a locator writes in a given form.
     *
     * <p>The form names its groups as the line form does, the single number, the two numbers of a
     * range and the optional name of the file before the comma, so the pages of a page-described
     * document are read the way the lines of a text file are.
     *
     * @param form    the exact form the locator must take
     * @param locator the locator as it was written
     * @param files   the names the archived file goes by
     * @return the span, absent when the locator is not written in the form or names another file
     */
    public static Optional<LineAddress> read(Pattern form, String locator, Collection<String> files) {
        Matcher written = form.matcher(locator.strip());
        return Stream.of(written)
            .filter(Matcher::matches)
            .filter(match -> Optional.ofNullable(match.group("file")).map(files::contains).orElse(true))
            .map(LineAddress::of)
            .findFirst();
    }

    /**
     * Says whether the address names lines the file has.
     *
     * @param count how many lines the file has
     * @return whether the address runs forward from the first line to at most the last one
     */
    public boolean within(int count) {
        return this.first() >= 1 && this.first() <= this.last() && this.last() <= count;
    }

    /**
     * Names the lines of the address the way a locator writes them.
     *
     * @return {@code line N} for one line, {@code lines N-M} for more
     */
    public LocatorPlace described() {
        return this.first() == this.last()
            ? LocatorPlace.of(LocatorWord.LINE, Integer.toString(this.first()))
            : LocatorPlace.of(LocatorWord.LINES, "%d-%d".formatted(this.first(), this.last()));
    }

    private static LineAddress of(Matcher match) {
        return Optional.ofNullable(match.group("line"))
            .map(line -> new LineAddress(number(line), number(line)))
            .orElseGet(() -> new LineAddress(number(match.group("from")), number(match.group("to"))));
    }

    private static int number(String digits) {
        return new BigInteger(digits).min(LARGEST).intValueExact();
    }
}
