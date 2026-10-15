package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Requires an unfamiliar acronym's introduction before its use in each top-level section.
 *
 * @param vocabulary the project-declared familiar terms
 */
record Acronyms(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String FAMILIAR = "terminology/acronyms";

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Acronyms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String wording = new AuthorWording(parsed).text();
        AcronymOccurrences occurrences = new AcronymOccurrences(parsed);
        List<AcronymExpansion> expansions = occurrences.expansions();
        List<Integer> boundaries = new AcronymSections(parsed).offsets();
        Set<Integer> numbered = new RomanNumbering(parsed).offsets();
        Set<String> familiar = Stream.concat(
            new WordingCorpus(FAMILIAR).entries().stream(), this.vocabulary().accepted().stream()
        ).collect(Collectors.toUnmodifiableSet());
        return occurrences.uses().stream()
            .filter(use -> !numbered.contains(use.start()))
            .filter(use -> unfamiliar(use, familiar))
            .filter(use -> this.vocabulary().outsideName(wording, use.start(), use.end()))
            .filter(use -> !introduced(use, expansions, boundaries))
            .map(
                use -> new Finding(
                    occurrences.span(use), "'%s' is used before the document expands it".formatted(use.group()),
                    Optional.empty()
                )
            ).toList();
    }

    private static boolean unfamiliar(MatchResult use, Set<String> familiar) {
        return !familiar.contains(use.group().replaceFirst("s$", "")) && !familiar.contains(use.group());
    }

    private static boolean introduced(
        MatchResult use, List<AcronymExpansion> expansions, List<Integer> boundaries
    ) {
        int boundary = boundaries.stream().filter(offset -> offset <= use.start())
            .mapToInt(Integer::intValue).max().orElse(0);
        return expansions.stream().anyMatch(
            expansion -> expansion.term().replaceFirst("s$", "").equals(use.group().replaceFirst("s$", ""))
                && boundary <= expansion.first() && expansion.offset() <= use.start()
        );
    }
}
