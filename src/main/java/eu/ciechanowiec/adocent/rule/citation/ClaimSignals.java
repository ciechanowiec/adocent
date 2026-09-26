package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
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
 * @param catalog the entries the catalog holds
 */
record ClaimSignals(List<ClaimSignal> catalog) {

    /**
     * Copies the entries so that the catalog stays the catalog it was built as.
     */
    ClaimSignals {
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
    static ClaimSignals inference(Language language) {
        return new ClaimSignals(
            Stream.concat(words(language).stream(), Stream.of(ClaimSignal.numerals())).toList()
        );
    }

    /**
     * Gives the catalog a possible overreach is warned about.
     *
     * @param language the language the document is written in
     * @return the catalog of that language, numerals left out
     */
    static ClaimSignals overreach(Language language) {
        return new ClaimSignals(words(language));
    }

    /**
     * Finds every signal written in a stretch of text, once each.
     *
     * @param text the stretch to read
     * @return the first match of each signal, in the order the stretch writes them
     */
    List<SignalMatch> in(CharSequence text) {
        return List.copyOf(
            this.catalog()
                .stream()
                .flatMap(signal -> signal.in(text))
                .sorted(Comparator.comparingInt(SignalMatch::offset))
                .collect(
                    Collectors.toMap(
                        SignalMatch::name,
                        Function.identity(),
                        (first, _) -> first,
                        LinkedHashMap::new
                    )
                )
                .values()
        );
    }

    /**
     * Names every signal written in a stretch of text.
     *
     * @param text the stretch to read
     * @return the names of the signals it writes
     */
    Set<String> names(CharSequence text) {
        return this.in(text).stream().map(SignalMatch::name).collect(Collectors.toUnmodifiableSet());
    }

    private static List<ClaimSignal> words(Language language) {
        return new WordingCorpus("citation/inference-signals-%s".formatted(language.label()))
            .entries()
            .stream()
            .map(ClaimSignal::of)
            .toList();
    }
}
