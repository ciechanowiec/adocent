package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.languagetool.AnalyzedToken;

/**
 * Shared size and speed rankings, with dictionary-derived Polish superlative forms.
 *
 * <p>English entries name complete superlatives. Polish entries name dictionary lemmas, which
 * contribute only through a superlative adjective or adverb reading. Other grammatical Polish
 * superlatives and unknown naj candidates retain their conservative, language-specific signal.
 *
 * @param language the language whose superlatives are recognized
 */
record SuperlativeLexicon(Language language) {

    private static final String UNMAPPED = "naj";

    private static final Map<Language, Map<String, String>> WORDS = Map.of(
        Language.ENGLISH, loaded(Language.ENGLISH), Language.POLISH, loaded(Language.POLISH)
    );

    Optional<String> identity(String written) {
        String normalized = Normalizer.normalize(written, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        if (this.language() == Language.ENGLISH) {
            return Optional.ofNullable(this.entries().get(normalized));
        }
        return normalized.startsWith(UNMAPPED) ? this.polish(normalized) : Optional.empty();
    }

    private Optional<String> polish(String word) {
        List<AnalyzedToken> readings = new WordReadings(Language.POLISH).of(word);
        if (readings.isEmpty()) {
            return Optional.of(UNMAPPED);
        }
        List<AnalyzedToken> superlatives = readings.stream().filter(SuperlativeLexicon::superlative).toList();
        List<String> identities = superlatives.stream().map(WordReadings::lemma)
            .flatMap(lemma -> Optional.ofNullable(this.entries().get(lemma)).stream()).distinct().toList();
        Optional<String> fallback = superlatives.isEmpty() ? Optional.empty() : Optional.of(UNMAPPED);
        return identities.size() == 1 ? Optional.of(identities.getFirst()) : fallback;
    }

    private static boolean superlative(AnalyzedToken reading) {
        boolean degreeBearing = WordReadings.tagged(reading, "adj:") || WordReadings.tagged(reading, "adv:");
        return degreeBearing && Optional.ofNullable(reading.getPOSTag()).filter(tag -> tag.endsWith(":sup"))
            .isPresent();
    }

    private Map<String, String> entries() {
        return Optional.ofNullable(WORDS.get(this.language()))
            .orElseThrow(() -> new IllegalStateException("Missing superlative lexicon: " + this.language()));
    }

    private static Map<String, String> loaded(Language language) {
        return new LexicalCorpus("citation/superlatives-%s".formatted(language.label())).identities();
    }
}
