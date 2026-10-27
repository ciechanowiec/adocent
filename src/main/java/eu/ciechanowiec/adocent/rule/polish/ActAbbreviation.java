package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.ExpansionSections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lowercase dotted act abbreviations introduced after the author's actual full title.
 *
 * @param expandInEachSection whether each top-level section requires its own introduction
 */
record ActAbbreviation(boolean expandInEachSection) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("ActAbbreviation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<ActOccurrence> occurrences = new ActOccurrences(parsed).all();
        List<Integer> sections = this.expandInEachSection() ? new ExpansionSections(parsed).offsets() : List.of();
        return occurrences.stream().map(use -> this.finding(use, occurrences, sections))
            .flatMap(Optional::stream).distinct().toList();
    }

    private Optional<Finding> finding(ActOccurrence use, List<ActOccurrence> occurrences, List<Integer> sections) {
        int boundary = sections.stream().filter(at -> at <= use.offset()).mapToInt(Integer::intValue).max().orElse(0);
        boolean introduced = introducedBefore(use, occurrences, boundary);
        Optional<String> malformed = malformed(use, introduced);
        if (malformed.isPresent()) {
            return Optional.of(new Finding(use.span(), malformed.orElseThrow(), Optional.empty()));
        }
        Optional<ActOccurrence> earlier = earlier(use, occurrences);
        return this.introduction(use, earlier, introduced);
    }

    private Optional<Finding> introduction(ActOccurrence use, Optional<ActOccurrence> earlier, boolean introduced) {
        if (use.introduced()) {
            return !this.expandInEachSection() ? earlier.map(
                first -> new Finding(
                    use.span(),
                    "'%s' was already introduced %s; use the abbreviation alone".formatted(
                        use.token().canonical(), place(first.titleSpan(), use.span())
                    ), Optional.empty()
                )
            ) : Optional.empty();
        }
        return introduced ? Optional.empty() : Optional.of(
            new Finding(
                use.span(), earlier.map(
                    first -> ("'%s' was introduced %s, in another section; "
                        + "introduce it directly after the full title in this section")
                        .formatted(use.token().canonical(), place(first.titleSpan(), use.span()))
                ).orElseGet(
                    () -> "Introduce '%s' in parentheses directly after the act's full title before using it"
                        .formatted(use.token().canonical())
                ), Optional.empty()
            )
        );
    }

    private static Optional<String> malformed(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (use.introduction().filter(introduction -> !introduction.matches(token)).isPresent()) {
            return Optional.of(
                "The letters of '%s' do not match the supplied full title; correct the abbreviation or title"
                    .formatted(token.written())
            );
        }
        return malformedForm(use, introduced);
    }

    private static Optional<String> malformedForm(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (use.introduction().filter(introduction -> !introduction.direct()).isPresent()) {
            return Optional.of(
                "Write '(%s)' directly after the full title, without 'dalej'".formatted(token.canonical())
            );
        }
        return canonicalForm(use, introduced);
    }

    private static Optional<String> canonicalForm(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (!token.written().equals(token.canonical())) {
            String introduction = use.introduction().isPresent() || introduced ? ""
                : "; introduce it directly after the act's full title";
            return Optional.of(
                "Write '%s' instead of '%s'%s".formatted(token.canonical(), token.written(), introduction)
            );
        }
        return Optional.empty();
    }

    private static boolean introducedBefore(ActOccurrence use, List<ActOccurrence> occurrences, int boundary) {
        return occurrences.stream().filter(ActOccurrence::introduced)
            .filter(first -> first.token().canonical().equals(use.token().canonical()))
            .anyMatch(first -> boundary <= first.offset() && first.offset() < use.offset());
    }

    private static Optional<ActOccurrence> earlier(ActOccurrence use, List<ActOccurrence> occurrences) {
        return occurrences.stream().filter(ActOccurrence::introduced).filter(first -> first.offset() < use.offset())
            .filter(first -> first.token().canonical().equals(use.token().canonical()))
            .min(Comparator.comparingInt(ActOccurrence::offset));
    }

    private static String place(SourceSpan first, SourceSpan here) {
        return first.path().equals(here.path()) ? "at line %d".formatted(first.startLine())
            : "at line %d of %s".formatted(first.startLine(), first.path());
    }
}
