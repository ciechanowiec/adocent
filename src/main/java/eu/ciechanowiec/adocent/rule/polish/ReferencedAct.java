package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The act abbreviation required at the end of every complete prose reference.
 *
 * @param wording one independent prose owner
 * @param units   the statutory units recognized within that owner
 */
record ReferencedAct(LegalReferenceWording wording, List<LegalUnitSpan> units) {

    private static final Pattern SPACE = Pattern.compile("(?U)\\s*");

    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    ReferencedAct {
        units = List.copyOf(units);
    }

    /**
     * Requires a suffix for every independent sequence, including references joined to another act.
     *
     * @return findings that ask the author to supply the actual act abbreviation
     */
    Stream<Finding> missing() {
        List<Integer> starts = IntStream.range(0, this.units().size()).filter(this::starts).boxed().toList();
        return IntStream.range(0, starts.size()).mapToObj(
            index -> {
                int from = starts.get(index);
                int until = index + 1 < starts.size() ? starts.get(index + 1) : this.units().size();
                return this.missing(this.units().get(from), this.units().get(until - 1));
            }
        ).flatMap(Optional::stream);
    }

    private Optional<Finding> missing(LegalUnitSpan first, LegalUnitSpan last) {
        int end = this.afterRejectedPhrase(last.match().end());
        if (new ActAbbreviationCandidate(this.wording().text()).after(end).isPresent()) {
            return Optional.empty();
        }
        int until = enclosing(this.wording().text(), last) ? last.match().end() - 1 : last.match().end();
        String reference = this.units().stream()
            .filter(unit -> first.match().start() <= unit.match().start() && unit.match().end() <= last.match().end())
            .map(unit -> this.wording().text().substring(unit.match().start(), Math.min(unit.match().end(), until)))
            .collect(Collectors.joining(" "));
        return Optional.of(
            new Finding(
                this.wording().span(first.match().start(), until),
                "Add the cited act's abbreviation immediately after '%s'".formatted(
                    SPACES.matcher(reference).replaceAll(" ")
                ), Optional.empty()
            )
        );
    }

    /**
     * Says whether a unit's closing parenthesis closes a parenthesis opened before the whole reference,
     * as in {@code (pkt 2)}, rather than belonging to the act layout's designation.
     *
     * @param text the prose owner's wording
     * @param unit the unit whose designation may end in a parenthesis
     * @return whether the parenthesis encloses the reference
     */
    static boolean enclosing(String text, LegalUnitSpan unit) {
        String designation = unit.match().group("designation");
        String prefix = text.substring(0, unit.match().start());
        return designation.endsWith(")") && !designation.matches(".*[0-9]\\([0-9]+\\)$")
            && prefix.lastIndexOf('(') > prefix.lastIndexOf(')');
    }

    private boolean starts(int index) {
        if (this.independent(index)) {
            return true;
        }
        int beginning = IntStream.range(0, index).filter(this::independent).max().orElseThrow();
        int broadest = this.units().subList(beginning, index).stream().mapToInt(unit -> unit.unit().order())
            .min().orElseThrow();
        return this.units().get(index).unit().order() <= broadest;
    }

    private boolean independent(int index) {
        if (index == 0) {
            return true;
        }
        LegalUnitSpan before = this.units().get(index - 1);
        LegalUnitSpan after = this.units().get(index);
        String text = this.wording().text();
        return !SPACE.matcher(text.substring(before.match().end(), after.match().start())).matches()
            && !before.strayPeriodBefore(text, after);
    }

    private int afterRejectedPhrase(int end) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            phrase -> Pattern.compile("(?U)\\G\\s+" + phrase.pattern())
                .matcher(this.wording().text()).region(end, this.wording().text().length()).results()
        ).mapToInt(MatchResult::end).max().orElse(end);
    }
}
