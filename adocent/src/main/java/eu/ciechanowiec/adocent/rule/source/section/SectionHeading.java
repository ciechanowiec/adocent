package eu.ciechanowiec.adocent.rule.source.section;

import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorPlace;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One heading of an archived editable document, with the paragraphs its section spans.
 *
 * <p>A section runs from its heading to the paragraph before the next heading of the same or a higher
 * level, or to the end of the document, so it holds the sections of the headings below it. A heading
 * may open with its number typed as text, as in {@code 2.1 Retention}, and the name it is known by is
 * then the rest of it as well as the whole of it. A heading typed as a part of another, as {@code 9.3(a)}
 * is a part of {@code 9.3}, may stand at the same level as the one it is a part of.
 *
 * @param first the one-based number of the paragraph of the heading
 * @param last  the one-based number of the last paragraph of its section
 * @param level the level of the heading, counted from 1 for the highest
 * @param name  the text of the heading, with its whitespace collapsed
 */
record SectionHeading(int first, int last, int level, String name) {

    private static final Pattern LABEL = Pattern.compile("\\s");

    private static final List<String> CONTINUED = List.of("(", ".");

    private static final Pattern TYPED = Pattern.compile("([0-9]+(?:\\.[0-9]+)*)\\.?(?:\\s(?<rest>.+))?");

    /**
     * Says whether the heading is known by a name or a number, as a locator writes it.
     *
     * @param address the name or number a locator writes
     * @param cased   whether the letter case must be the same
     * @return whether the heading is known by it
     */
    boolean named(SectionAddress address, boolean cased) {
        Matcher typed = TYPED.matcher(this.name());
        boolean numbered = typed.matches();
        if (address.numbered()) {
            return numbered && typed.group(1).equals(address.name());
        }
        Optional<String> rest = Optional.of(typed).filter(_ -> numbered).map(match -> match.group("rest"));
        return same(this.name(), address.name(), cased) || rest.filter(bare -> same(bare, address.name(), cased))
            .isPresent();
    }

    /**
     * Gives the number typed at the start of the heading.
     *
     * @return the number without a dot closing it, or nothing when the heading opens with none
     */
    Optional<String> number() {
        return Optional.of(TYPED.matcher(this.name())).filter(Matcher::matches).map(typed -> typed.group(1));
    }

    /**
     * Says whether the label typed at the start of the heading continues a number, as {@code 9.3(a)}
     * and {@code 9.3.1} continue {@code 9.3}, while {@code 9.4A} and {@code 9.30} do not continue
     * {@code 9.4} and {@code 9.3}.
     *
     * @param number the number of another section
     * @return whether the heading is typed as a part of that section
     */
    boolean continues(String number) {
        String label = LABEL.split(this.name(), 2)[0];
        return CONTINUED.stream().anyMatch(mark -> label.startsWith(number + mark));
    }

    /**
     * Says whether the section holds a span of paragraphs whole.
     *
     * @param span the first and the last paragraph of the span
     * @return whether the span lies within the section
     */
    boolean holds(LineAddress span) {
        return this.first() <= span.first() && span.last() <= this.last();
    }

    /**
     * Names the section the way a finding names it.
     *
     * @return {@code section "NAME"}
     */
    LocatorPlace described() {
        return LocatorPlace.of(LocatorWord.SECTION, "\"%s\"".formatted(this.name()));
    }

    private static boolean same(String heading, String written, boolean cased) {
        return cased
            ? heading.equals(written)
            : heading.toLowerCase(Locale.ROOT).equals(written.toLowerCase(Locale.ROOT));
    }
}
