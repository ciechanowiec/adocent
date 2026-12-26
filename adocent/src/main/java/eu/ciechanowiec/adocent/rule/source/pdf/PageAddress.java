package eu.ciechanowiec.adocent.rule.source.pdf;

import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import eu.ciechanowiec.adocent.wording.LocatorForm;
import java.util.Collection;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The pages of an archived page-described document that a locator names.
 *
 * <p>A locator is read as a page address only when it is written in one of the exact forms the
 * guideline's "a page" takes here: {@code page N} or {@code pages N-M}, or their Polish equivalents
 * {@code strona N} or {@code strony N-M}, alone or after the name of the file and a comma. The name has
 * to be the archived file's own name or the path its entry records. Every other locator, including a
 * section name and an abbreviation such as {@code p. 4}, is not read at all, so an author who addresses
 * a document some other way is never asked for this form.
 *
 * <p>The numbers are the numbers the locator writes. Whether they count the pages of the file or are
 * the numbers the pages print is decided where the pages are read, since the address alone cannot
 * tell the two apart.
 *
 * @param span the first and the last number named
 */
public record PageAddress(LineAddress span) {

    private static final Pattern FORM = LocatorForm.PAGE.pattern();

    /**
     * Reads the page address a locator writes.
     *
     * @param locator the locator as it was written
     * @param files   the names the archived file goes by
     * @return the address, absent when the locator is not written as one or names another file
     */
    public static Optional<PageAddress> read(String locator, Collection<String> files) {
        return LineAddress.read(FORM, locator, files).map(PageAddress::new);
    }
}
