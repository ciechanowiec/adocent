package eu.ciechanowiec.adocent.rule.source;

import java.util.Collection;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The section of an archived editable document that a locator names.
 *
 * <p>A locator is read as a section address only when it is written in one of the exact forms the
 * guideline's "a section name or number" takes here: {@code section NAME} or {@code section NUMBER},
 * or their Polish equivalent {@code sekcja NAME} or {@code sekcja NUMBER}, alone or after the name of
 * the file and a comma. The name of the file has to be the archived file's own name or the path its
 * entry records. A number is digits, or groups of digits joined by dots, with a dot after them or
 * not, as in {@code 2}, {@code 2.1} and {@code 2.1.}. Anything else after the word is a name, written
 * bare: a name that opens or closes with a quotation mark, an apostrophe, a backtick, a bracket or a
 * space is not read, and neither is any other locator, so an author who addresses a document some
 * other way is never asked for this form.
 *
 * @param name     the name or the number written, with its whitespace collapsed and a dot closing a
 *                 number left out
 * @param numbered whether a number rather than a name is written
 */
record SectionAddress(String name, boolean numbered) {

    private static final Pattern FORM = Pattern.compile("^(?:(?<file>.+), )?(?:section|sekcja) (?<name>.+)$");

    private static final Pattern NUMBER = Pattern.compile("[0-9]+(?:\\.[0-9]+)*\\.?");

    private static final Pattern BARE = Pattern.compile(
        "(?![\"'`\\p{Pi}\\p{Pf}\\p{Ps}\\p{Pe}\\s]).*(?<![\"'`\\p{Pi}\\p{Pf}\\p{Ps}\\p{Pe}\\s])", Pattern.DOTALL
    );

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final String SPACE = " ";

    private static final String DOT = ".";

    private static final String COMMA = ",";

    /**
     * Reads the section address a locator writes.
     *
     * @param locator the locator as it was written
     * @param files   the names the archived file goes by
     * @return the address, absent when the locator is not written as one or names another file
     */
    static Optional<SectionAddress> read(String locator, Collection<String> files) {
        Matcher written = FORM.matcher(locator.strip());
        return Stream.of(written)
            .filter(Matcher::matches)
            .filter(match -> Optional.ofNullable(match.group("file")).map(files::contains).orElse(true))
            .map(match -> match.group("name"))
            .filter(BARE.asMatchPredicate())
            .map(SectionAddress::of)
            .findFirst();
    }

    private static SectionAddress of(String written) {
        boolean numbered = NUMBER.matcher(written).matches();
        String name = numbered && written.endsWith(DOT) ? written.substring(0, written.length() - 1) : written;
        return new SectionAddress(collapsed(name), numbered);
    }

    /**
     * Collapses every run of whitespace in a text to one space, as the headings a name is compared
     * with are collapsed.
     *
     * @param text the text to collapse
     * @return the text, collapsed and stripped
     */
    static String collapsed(CharSequence text) {
        return RUN.matcher(text).replaceAll(SPACE).strip();
    }

    /**
     * Says whether a name that no heading carries may still be said to name no section of the
     * document.
     *
     * <p>A number no heading writes may be a number the document's list numbering gives a heading,
     * which is not read, and a name holding a comma or opening with a digit may be a section written
     * together with more of an address, as in {@code section 2, page 4} or {@code section 4 of the
     * contract}, so none of them is said to name nothing.
     *
     * @return whether the address is a plain name
     */
    boolean plain() {
        return !this.numbered() && !this.name().contains(COMMA) && !Character.isDigit(this.name().charAt(0));
    }
}
