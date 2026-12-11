package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.languagetool.AnalyzedToken;

/**
 * Exact numeric lexemes supplemented by the Polish dictionary's normal inflections.
 *
 * <p>The two immutable lexicons are closed application resources. A plural magnitude requires a
 * coefficient. Its lemma alone must not turn an unspecified plurality into one thousand or million.
 *
 * @param language the language whose cardinal forms are read
 */
record CountLexicon(Language language) {

    private static final Map<Language, Map<String, CountWord>> WORDS = Map.of(
        Language.ENGLISH, loaded(Language.ENGLISH), Language.POLISH, loaded(Language.POLISH)
    );

    Optional<CountWord> word(String written) {
        String normalized = Normalizer.normalize(written, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        Optional<CountWord> exact = Optional.ofNullable(this.entries().get(normalized));
        return exact.or(() -> this.inflected(normalized));
    }

    private Optional<CountWord> inflected(String written) {
        if (this.language() != Language.POLISH) {
            return Optional.empty();
        }
        List<CountWord> forms = new WordReadings(Language.POLISH).of(written).stream()
            .flatMap(reading -> this.reading(reading).stream()).distinct().toList();
        return forms.size() == 1 ? Optional.of(forms.getFirst()) : Optional.empty();
    }

    private Optional<CountWord> reading(AnalyzedToken token) {
        return Optional.ofNullable(this.entries().get(WordReadings.lemma(token)))
            .map(word -> form(word, token));
    }

    private Map<String, CountWord> entries() {
        return Optional.ofNullable(WORDS.get(this.language()))
            .orElseThrow(() -> new IllegalStateException("Missing cardinal lexicon: " + this.language()));
    }

    private static CountWord form(CountWord word, AnalyzedToken token) {
        boolean singular = word.kind() != CountWord.Kind.SCALE || WordReadings.tagged(token, "subst:sg:");
        return new CountWord(word.value(), word.kind(), word.standalone() && singular);
    }

    private static Map<String, CountWord> loaded(Language language) {
        return new LexicalCorpus("citation/counting-%s".formatted(language.label())).counts().entrySet().stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    Map.Entry::getKey, entry -> new CountWord(
                        entry.getValue().value(), CountWord.Kind.valueOf(entry.getValue().kind()), entry.getValue()
                            .standalone()
                    )
                )
            );
    }
}
