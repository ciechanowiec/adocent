package eu.ciechanowiec.adocent.notation;

import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Catalog-backed statutory references, also readable without a trailing act abbreviation.
 *
 * <p>The reading retains malformed notation so the author-facing rule can explain its repair.
 * A source locator can use the same typed spans and demand complete coverage of its input.
 *
 * <p>A list or range continues only with a designation its unit accepts, such as a number after
 * {@code art.} or a single letter after {@code lit.}, so an ordinary word after a comma, a spaced
 * hyphen or a conjunction ends the reference. A hyphen written without spaces names a range
 * endpoint, which stays part of the reference even when it is malformed.
 *
 * @param text the original source wording
 */
public record LegalReferenceGrammar(String text) {

    private static final Pattern CONTINUATION = Pattern.compile(
        LegalDesignation.CONTINUATION, Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final String RANGE = "-";

    /*
     * Every unit a reference can name, with the pattern its references are read by. The units come from
     * the catalog the JAR carries, so each pattern is compiled once rather than for every wording read.
     */
    private static final List<ReadUnit> UNITS = LegalRecital.references().stream().map(ReadUnit::of).toList();

    /**
     * Reads each statutory label and the designations it governs.
     *
     * @return the unit spans in source order
     */
    public List<LegalUnitSpan> units() {
        return UNITS.stream().flatMap(
            unit -> unit.pattern().matcher(this.text()).results().map(match -> this.bounded(unit, match))
        ).sorted(Comparator.comparingInt(span -> span.match().start())).toList();
    }

    private LegalUnitSpan bounded(ReadUnit read, MatchResult match) {
        LegalUnit unit = read.unit();
        String designation = match.group("designation");
        List<MatchResult> separators = CONTINUATION.matcher(designation).results().toList();
        int end = IntStream.range(0, separators.size())
            .filter(at -> !continues(unit, designation, separators, at))
            .map(at -> match.start("designation") + separators.get(at).start()).findFirst()
            .orElse(match.end());
        Matcher bounded = read.pattern().matcher(this.text()).region(match.start(), end).useTransparentBounds(true);
        return new LegalUnitSpan(unit, bounded.lookingAt() ? bounded.toMatchResult() : match);
    }

    private static boolean continues(LegalUnit unit, String designation, List<MatchResult> separators, int at) {
        int end = at + 1 < separators.size() ? separators.get(at + 1).start() : designation.length();
        String item = designation.substring(separators.get(at).end(), end);
        return RANGE.equals(separators.get(at).group()) || unit.accepts(LegalDesignation.canonical(item));
    }

    private record ReadUnit(LegalUnit unit, Pattern pattern) {

        private static ReadUnit of(LegalUnit unit) {
            return new ReadUnit(
                unit, Pattern.compile(
                    "(?U)(?<![\\p{L}\\p{N}_])(?<label>" + unit.labelPattern() + ")"
                        + (Character.isLetter(unit.keyword().charAt(unit.keyword().length() - 1)) ? "(?!\\p{L})" : "")
                        + "\\s*(?<designation>" + LegalDesignation.ATOM
                        + "(?:" + LegalDesignation.CONTINUATION + LegalDesignation.ATOM + ")*)"
                )
            );
        }
    }
}
