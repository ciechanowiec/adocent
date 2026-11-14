package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.TerminologyMessage;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.EarlierPlace;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansion;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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

    private static final String FAMILIAR = "terminology/acronyms";

    private static final String CAPITALS = "terminology/acronyms-pl";

    private static final Pattern HYPHENATED
        = Pattern.compile("(?<![\\p{L}\\p{N}_-])\\p{Lu}{2,5}-\\p{Lu}{1,4}(?![\\p{L}\\p{N}_-])");

    private static final int LONG_WORD = 5;

    private static final Pattern RUN_BEFORE = Pattern.compile("(?:^|[^\\p{L}\\p{N}_])(\\p{Lu}{2,})[ \t\\p{N}]*[ \t]$");

    private static final Pattern RUN_AFTER = Pattern.compile("^[ \t][ \t\\p{N}]*(\\p{Lu}{2,})(?![\\p{L}\\p{N}_])");

    private static final Pattern LABEL_BEFORE = Pattern.compile("^[ \t]*(?:[.*-]+[ \t]+)?\\*{1,2}$");

    private static final Pattern LABEL_AFTER = Pattern.compile("^[:.!]?\\*{1,2}(?:\\s|$)");

    private static final Pattern NUMERAL = Pattern.compile("X{0,3}(?:IX|IV|V?I{0,3})");

    private static final Pattern DOMAIN = Pattern.compile(
        "^\\.(?:gov|uk|com|org|net|edu|mil|pl|eu)(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE
    );

    /*
     * The label of an admonition paragraph, such as NOTE: before its text, is markup that renders the
     * same box as a delimited admonition block, not an acronym of the prose.
     */
    private static final Pattern ADMONITION = Pattern.compile("NOTE|TIP|IMPORTANT|WARNING|CAUTION");

    private static final Pattern LABEL_COLON = Pattern.compile("^:[ \t]+");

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
        TermText named = new TermText(wording);
        List<MatchResult> names = this.vocabulary().nameOccurrences(named);
        AcronymOccurrences occurrences = new AcronymOccurrences(parsed);
        Language language = parsed.document().language();
        Set<String> established = established(language);
        Set<String> capitals = capitals(language);
        Set<String> unexpanded = Stream.concat(new WordingCorpus(FAMILIAR).entries().stream(), capitals.stream())
            .collect(Collectors.toUnmodifiableSet());
        List<AcronymExpansion> expansions = occurrences.expansions().stream()
            .filter(expansion -> unfamiliar(expansion.term(), established)).toList();
        ExpansionScopes scopes = ExpansionScopes.of(parsed, this.expandInEachSection());
        Set<Integer> numbered = new RomanNumbering(parsed).offsets();
        List<MatchResult> whole = HYPHENATED.matcher(wording).results()
            .filter(hyphenated -> introduced(hyphenated, expansions, scopes)).toList();
        WordReadings readings = new WordReadings(language);
        Set<String> familiar = Stream.of(unexpanded, this.vocabulary().accepted(), established)
            .flatMap(Collection::stream).collect(Collectors.toUnmodifiableSet());
        Set<SourceSpan> openings = parsed.document().body().paragraphs().stream()
            .map(Paragraph::span).map(Acronyms::point).collect(Collectors.toUnmodifiableSet());
        AcronymRepetitions repetitions = new AcronymRepetitions(wording, expansions, scopes, occurrences, readings);
        List<AcronymExpansion> written = repetitions.written();
        Stream<Finding> missing = occurrences.uses().stream()
            .filter(use -> !admonition(wording, use, occurrences, openings))
            .filter(use -> lettered(wording, use, numbered))
            .filter(use -> whole.stream().noneMatch(hyphenated -> hyphenated.start() == use.start()))
            .filter(use -> !capitalized(wording, use, readings))
            .filter(use -> unfamiliar(use, familiar))
            .filter(use -> named.outside(names, use.start(), use.end()))
            .filter(use -> !introduced(use, expansions, scopes))
            .map(
                use -> new Finding(
                    occurrences.span(use), message(use, written, occurrences, readings.language()), Optional.empty()
                )
            );
        return Stream.of(
            missing, repetitions.findings(this.undeclared(unexpanded)),
            new AcronymCapitals(wording, capitals, occurrences, readings.language()).findings()
        ).flatMap(Function.identity()).toList();
    }

    /*
     * The project vocabulary declares a term the document uses in its own meaning, so its expansion
     * isn't a needless expansion of a familiar acronym.
     */
    private List<String> undeclared(Collection<String> unexpanded) {
        Set<String> declared = this.vocabulary().accepted();
        return unexpanded.stream().filter(term -> declared.stream().noneMatch(term::equals)).toList();
    }

    /*
     * An expansion written before the use but outside its top-level section is named in the form the
     * writer repeats, so the writer doesn't search for an expansion that is missing.
     */
    private static String message(
        MatchResult use, List<AcronymExpansion> written, AcronymOccurrences occurrences, Language language
    ) {
        SourceSpan here = occurrences.span(use);
        return written.stream().filter(expansion -> same(expansion, use) && expansion.offset() <= use.start())
            .max(Comparator.comparingInt(AcronymExpansion::first))
            .map(
                expansion -> WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_OTHER_SECTION, language, use.group(),
                    new EarlierPlace(occurrences.span(expansion.first()), here).said(language), expansion.established()
                )
            ).orElseGet(
                () -> WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_UNEXPANDED, language, use.group(), use.group()
                )
            );
    }

    private static boolean same(AcronymExpansion expansion, MatchResult use) {
        return AcronymRepetitions.stem(expansion.term()).equals(AcronymRepetitions.stem(use.group()));
    }

    private static boolean admonition(
        String wording, MatchResult use, AcronymOccurrences occurrences, Set<SourceSpan> openings
    ) {
        Matcher colon = LABEL_COLON.matcher(wording).region(use.end(), wording.length());
        if (!ADMONITION.matcher(use.group()).matches() || !colon.lookingAt()) {
            return false;
        }
        SourceSpan label = occurrences.span(use);
        int text = label.startColumn() + use.group().length() + colon.end() - use.end();
        return openings.contains(new SourceSpan(label.path(), label.startLine(), text, label.startLine(), text));
    }

    private static SourceSpan point(SourceSpan span) {
        return new SourceSpan(span.path(), span.startLine(), span.startColumn(), span.startLine(), span.startColumn());
    }

    /*
     * A numeral, numbering or a web address is written in capitals without standing for words.
     */
    private static boolean lettered(String wording, MatchResult use, Set<Integer> numbered) {
        boolean numeral = numbered.contains(use.start()) || NUMERAL.matcher(use.group()).matches();
        return !numeral && !DOMAIN.matcher(wording).region(use.end(), wording.length()).lookingAt();
    }

    private static boolean capitalized(String wording, MatchResult use, WordReadings readings) {
        int opening = wording.lastIndexOf('\n', use.start() - 1) + 1;
        int closing = wording.indexOf('\n', use.end());
        String before = wording.substring(opening, use.start());
        String after = wording.substring(use.end(), closing < 0 ? wording.length() : closing);
        boolean longWord = use.group().length() >= LONG_WORD;
        boolean run = Stream.of(RUN_BEFORE.matcher(before), RUN_AFTER.matcher(after)).filter(Matcher::find)
            .anyMatch(neighbor -> !readings.of(neighbor.group(1)).isEmpty());
        boolean label = LABEL_BEFORE.matcher(before).find() && LABEL_AFTER.matcher(after).find();
        boolean placed = longWord || run || label;
        return placed && !readings.of(use.group()).isEmpty();
    }

    /*
     * In a Polish document an established act name such as RODO is introduced after the act's full
     * title, and Polish.ActAbbreviation checks that introduction instead of the letters.
     */
    private static Set<String> established(Language language) {
        return language == Language.POLISH ? PolishLegalNotation.establishedActs().stream()
            .filter(EstablishedAct::introduced).map(EstablishedAct::name).collect(Collectors.toUnmodifiableSet())
            : Set.of();
    }

    private static boolean unfamiliar(String term, Set<String> familiar) {
        return !familiar.contains(term);
    }

    private static boolean unfamiliar(MatchResult use, Set<String> familiar) {
        return !familiar.contains(use.group().replaceFirst("s$", "")) && !familiar.contains(use.group());
    }

    private static boolean introduced(MatchResult use, List<AcronymExpansion> expansions, ExpansionScopes scopes) {
        int scope = scopes.start(use.start());
        return expansions.stream().anyMatch(
            expansion -> same(expansion, use) && scope <= expansion.first() && expansion.offset() <= use.start()
        );
    }

    /*
     * In a Polish document, the acronyms of the Polish tax and register identifiers, such as NIP, are
     * better known than their expansions and have one spelling, in capitals.
     */
    private static Set<String> capitals(Language language) {
        return language == Language.POLISH ? Set.copyOf(new WordingCorpus(CAPITALS).entries()) : Set.of();
    }
}
