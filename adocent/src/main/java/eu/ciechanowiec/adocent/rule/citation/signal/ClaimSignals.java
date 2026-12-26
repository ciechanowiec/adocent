package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The closed catalog of inference signals of one language.
 *
 * <p>A signal is a spelled or numeric count, a universal quantifier, an aggregate term or a
 * superlative. What the four have in common is that they say something about a set rather than about
 * one member of it, and a quote of one member cannot support any of them. The catalog is closed and
 * carries no project vocabulary, so it travels unchanged to any document of its language.
 *
 * <p>Two catalogs are built from the same corpus. The one an inference is classified against counts
 * numerals, because a count written in digits is a count. The one a possible overreach is warned
 * about does not, so a date, a page number or a budget figure never trips a warning.
 *
 * @param catalog  the entries the catalog holds
 * @param language the language of authored claims
 * @param numerals whether digit-only counts are signals in authored claims
 */
public record ClaimSignals(List<ClaimSignal> catalog, Language language, boolean numerals) {

    /**
     * Copies the entries so that the catalog stays the catalog it was built as.
     */
    public ClaimSignals {
        catalog = List.copyOf(catalog);
    }

    @Override
    public List<ClaimSignal> catalog() {
        return List.copyOf(this.catalog);
    }

    /**
     * Gives the catalog an inference is classified against.
     *
     * @param language the language the document is written in
     * @return the catalog of that language, numerals included
     */
    public static ClaimSignals inference(Language language) {
        return new ClaimSignals(words(language), language, true);
    }

    /**
     * Gives the catalog a possible overreach is warned about.
     *
     * @param language the language the document is written in
     * @return the catalog of that language, numerals left out
     */
    public static ClaimSignals overreach(Language language) {
        return new ClaimSignals(words(language), language, false);
    }

    /**
     * Finds every signal written in a stretch of text, once each.
     *
     * @param text the stretch to read
     * @return the first match of each signal, in the order the stretch writes them
     */
    public List<SignalMatch> in(CharSequence text) {
        Stream<SignalMatch> counts = new CountReading(
            text.toString(), this.language(), this.language() == Language.POLISH
        ).matches().stream().filter(CountMatch::aggregate)
            .filter(count -> this.numerals() || count.spelled()).map(CountMatch::signal);
        Stream<SignalMatch> scopes = Stream.concat(this.terms(text), scopes(text, this.language()));
        return List.copyOf(
            Stream.concat(scopes, counts)
                .sorted(Comparator.comparingInt(SignalMatch::offset))
                .collect(
                    Collectors.toMap(
                        SignalMatch::name,
                        Function.identity(),
                        (first, _) -> first,
                        LinkedHashMap::new
                    )
                ).values()
        );
    }

    /**
     * Names every signal written in quoted evidence.
     *
     * <p>Evidence retains its source notation. An English grouped integer remains a possible count
     * even in a Polish document, while unambiguous comma decimals contribute no integer parts. A whole
     * amount of money counts as its integer in any grouping and with a zero fraction, and a court
     * abbreviation supports the words of the court's name.
     *
     * @param text the stretch to read
     * @return the names of the signals it writes
     */
    public Set<String> names(CharSequence text) {
        String evidence = new QuotedCourts(text).named();
        Stream<SignalMatch> shared = Arrays.stream(Language.values()).flatMap(
            quotedLanguage -> Stream.concat(
                new CountReading(evidence, quotedLanguage, false).matches().stream().map(CountMatch::signal),
                scopes(evidence, quotedLanguage)
            )
        );
        return Stream.of(this.terms(evidence), shared, new QuotedAmounts(text).counts()).flatMap(Function.identity())
            .map(SignalMatch::name).collect(Collectors.toUnmodifiableSet());
    }

    private Stream<SignalMatch> terms(CharSequence text) {
        return this.catalog().stream().flatMap(signal -> signal.in(text));
    }

    private static Stream<SignalMatch> scopes(CharSequence text, Language language) {
        return Stream.concat(
            new UniversalReading(text, language).matches(), new SuperlativeReading(text, language).matches()
        );
    }

    private static List<ClaimSignal> words(Language language) {
        return new WordingCorpus("citation/inference-signals-%s".formatted(language.label()))
            .entries()
            .stream()
            .map(ClaimSignal::of)
            .toList();
    }
}
