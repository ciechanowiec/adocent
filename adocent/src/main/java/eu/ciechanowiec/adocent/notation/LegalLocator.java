package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A complete statutory locator, without an act abbreviation or a relation to another act.
 *
 * @param units the catalog-backed units in their written order
 */
public record LegalLocator(List<LegalUnitSpan> units) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s*", Pattern.UNICODE_CHARACTER_CLASS);

    /**
     * Keeps the parsed locator immutable.
     */
    public LegalLocator {
        units = List.copyOf(units);
    }

    /**
     * Requires complete coverage, canonical notation and a strictly descending hierarchy.
     *
     * @param written the whole citation locator
     * @return the locator, absent when any part is malformed or outside the grammar
     */
    public static Optional<LegalLocator> read(String written) {
        List<LegalUnitSpan> units = new LegalReferenceGrammar(written).units();
        boolean complete = !units.isEmpty()
            && blank(written.substring(0, units.getFirst().match().start()))
            && blank(written.substring(units.getLast().match().end()));
        return Optional.of(units).filter(_ -> complete)
            .filter(found -> found.stream().allMatch(LegalLocator::canonical))
            .filter(found -> IntStream.range(1, found.size()).allMatch(index -> follows(written, found, index)))
            .map(LegalLocator::new);
    }

    private static boolean follows(String written, List<LegalUnitSpan> units, int index) {
        LegalUnitSpan before = units.get(index - 1);
        LegalUnitSpan after = units.get(index);
        return before.unit().order() < after.unit().order()
            && before.match().end() < after.match().start()
            && blank(written.substring(before.match().end(), after.match().start()));
    }

    /*
     * A recital stands outside the statutory hierarchy that a source act's text is read into, so a
     * locator names only statutory units.
     */
    private static boolean canonical(LegalUnitSpan span) {
        return span.unit().order() > 0 && written(span);
    }

    private static boolean written(LegalUnitSpan span) {
        return span.validDesignations()
            && span.match().group("label").equals(span.unit().keyword())
            && span.match().end("label") < span.match().start("designation")
            && span.match().group("designation").equals(LegalDesignation.canonical(span.match().group("designation")));
    }

    private static boolean blank(String text) {
        return WHITESPACE.matcher(text).matches();
    }
}
