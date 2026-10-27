package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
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
        String reference = this.wording().text().substring(first.match().start(), last.match().end());
        return Optional.of(
            new Finding(
                this.wording().span(first.match().start(), last.match().end()),
                "Add the cited act's abbreviation immediately after '%s'".formatted(
                    SPACES.matcher(reference).replaceAll(" ")
                ), Optional.empty()
            )
        );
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
        return index == 0 || !SPACE.matcher(
            this.wording().text().substring(
                this.units().get(index - 1).match().end(), this.units().get(index).match().start()
            )
        ).matches();
    }

    private int afterRejectedPhrase(int end) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            phrase -> Pattern.compile("(?U)\\G\\s+" + phrase.pattern())
                .matcher(this.wording().text()).region(end, this.wording().text().length()).results()
        ).mapToInt(MatchResult::end).max().orElse(end);
    }
}
