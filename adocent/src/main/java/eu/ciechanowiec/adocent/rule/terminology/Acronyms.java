package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Requires an unfamiliar acronym's introduction before its use in each top-level section.
 *
 * <p>The introduction has one form, the full name followed by the acronym in parentheses, and inside
 * its scope it is written once and followed only by the acronym. {@link AcronymRepetitions} reports
 * the other forms, a second expansion and the full name written again. An acronym better known than
 * its expansion is never expanded, and in a Polish document the acronyms of the tax and register
 * identifiers keep their one spelling in capitals.
 *
 * <p>A hyphenated acronym such as {@code OGIF-BR} is read whole when its whole form is introduced, and
 * otherwise by its parts. An all-capital word that the dictionary of the document's language knows is
 * ordinary wording written in capitals, not an acronym, when it has five letters, stands beside another
 * such word, or alone fills a bold label that opens its line. A shorter word such as {@code CARE}
 * elsewhere remains an acronym the document expands. A Roman numeral written only with I, V and X, and
 * capitals joined by a dot to a web domain label, as in {@code GOV.UK}, are not acronyms.
 *
 * @param vocabulary          the project-declared familiar terms
 * @param expandInEachSection whether each top-level section requires a fresh expansion, or the document
 *                            one expansion
 */
record Acronyms(Vocabulary vocabulary, boolean expandInEachSection) implements BuiltInCheck {

    private static final Pattern HYPHENATED
        = Pattern.compile("(?<![\\p{L}\\p{N}_-])\\p{Lu}{2,5}-\\p{Lu}{1,4}(?![\\p{L}\\p{N}_-])");

    Acronyms(Vocabulary vocabulary) {
        this(vocabulary, true);
    }

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Acronyms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String wording = new TermText(new AuthorWording(parsed).text()).unmarked();
        AcronymOccurrences occurrences = new AcronymOccurrences(parsed);
        AcronymLexicon lexicon = AcronymLexicon.of(parsed.document().language(), this.vocabulary());
        AcronymRepetitions repetitions = this.repetitions(wording, occurrences, lexicon);
        return Stream.of(
            this.missing(repetitions, lexicon), repetitions.findings(this.undeclared(lexicon.unexpanded())),
            new AcronymCapitals(wording, lexicon.capitals(), occurrences, lexicon.language()).findings()
        ).flatMap(Function.identity()).toList();
    }

    private AcronymRepetitions repetitions(String wording, AcronymOccurrences occurrences, AcronymLexicon lexicon) {
        List<AcronymExpansion> expansions = occurrences.expansions().stream()
            .filter(expansion -> lexicon.expandable(expansion.term())).toList();
        ExpansionScopes scopes = ExpansionScopes.of(occurrences.parsed(), this.expandInEachSection());
        return new AcronymRepetitions(wording, expansions, scopes, occurrences, new WordReadings(lexicon.language()));
    }

    private Stream<Finding> missing(AcronymRepetitions repetitions, AcronymLexicon lexicon) {
        String wording = repetitions.wording();
        TermText named = new TermText(wording);
        List<MatchResult> names = this.vocabulary().nameOccurrences(named);
        AcronymOccurrences occurrences = repetitions.occurrences();
        NonAcronyms other = NonAcronyms.of(wording, occurrences, repetitions.readings());
        List<MatchResult> whole = HYPHENATED.matcher(wording).results()
            .filter(hyphenated -> introduced(hyphenated, repetitions)).toList();
        MissingExpansionMessage message = new MissingExpansionMessage(
            repetitions.written(), occurrences, lexicon.language()
        );
        return occurrences.uses().stream()
            .filter(use -> !other.excludes(use))
            .filter(use -> whole.stream().noneMatch(hyphenated -> hyphenated.start() == use.start()))
            .filter(lexicon::unfamiliar)
            .filter(use -> named.outside(names, use.start(), use.end()))
            .filter(use -> !introduced(use, repetitions))
            .map(use -> new Finding(occurrences.span(use), message.of(use), Optional.empty()));
    }

    /*
     * The project vocabulary declares a term the document uses in its own meaning, so its expansion
     * isn't the expansion of a familiar acronym and its full name may not be written again.
     */
    private List<String> undeclared(Collection<String> unexpanded) {
        Set<String> declared = this.vocabulary().accepted();
        return unexpanded.stream().filter(term -> declared.stream().noneMatch(term::equals)).toList();
    }

    private static boolean introduced(MatchResult use, AcronymRepetitions repetitions) {
        int scope = repetitions.scopes().start(use.start());
        return repetitions.expansions().stream().anyMatch(
            expansion -> AcronymRepetitions.same(expansion, use) && scope <= expansion.first()
                && expansion.offset() <= use.start()
        );
    }
}
