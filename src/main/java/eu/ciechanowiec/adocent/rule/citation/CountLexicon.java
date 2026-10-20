package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.math.BigInteger;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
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

    private static final Pattern FIELDS = Pattern.compile("\\|");

    private static final int FIELD_COUNT = 4;

    private static final int STANDALONE = 3;

    private static final List<String> FLAGS = List.of("true", "false");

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
        return new CarriedResource("/embedded/counting/%s.txt".formatted(language.label())).text().lines()
            .map(CountLexicon::fields)
            .collect(
                Collectors.toUnmodifiableMap(
                    List::getFirst,
                    values -> new CountWord(
                        new BigInteger(values.get(1)), CountWord.Kind.valueOf(values.get(2)),
                        Boolean.parseBoolean(values.get(STANDALONE))
                    )
                )
            );
    }

    private static List<String> fields(String line) {
        List<String> fields = FIELDS.splitAsStream(line).toList();
        if (fields.size() != FIELD_COUNT) {
            throw new IllegalStateException("Invalid cardinal lexicon entry: " + line);
        }
        if (!FLAGS.contains(fields.get(STANDALONE))) {
            throw new IllegalStateException("Invalid standalone cardinal flag: " + line);
        }
        return fields;
    }
}
