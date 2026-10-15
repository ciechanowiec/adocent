package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Shared universal identities with dictionary-derived Polish inflections.
 *
 * <p>The closed lexicons distinguish the collective all group from the each/every group.
 * A dictionary reading supplies a lemma, never a report-specific phrase or a project exception.
 *
 * @param language the language whose universal words are recognized
 */
record UniversalLexicon(Language language) {

    private static final Pattern FIELDS = Pattern.compile("\\|");

    private static final Map<Language, Map<String, String>> WORDS = Map.of(
        Language.ENGLISH, loaded(Language.ENGLISH), Language.POLISH, loaded(Language.POLISH)
    );

    Optional<String> identity(String written) {
        String normalized = Normalizer.normalize(written, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return Optional.ofNullable(this.entries().get(normalized)).or(() -> this.inflected(normalized));
    }

    private Optional<String> inflected(String written) {
        if (this.language() != Language.POLISH) {
            return Optional.empty();
        }
        List<String> identities = new WordReadings(Language.POLISH).of(written).stream()
            .map(WordReadings::lemma).flatMap(lemma -> Optional.ofNullable(this.entries().get(lemma)).stream())
            .distinct().toList();
        return identities.size() == 1 ? Optional.of(identities.getFirst()) : Optional.empty();
    }

    private Map<String, String> entries() {
        return Optional.ofNullable(WORDS.get(this.language()))
            .orElseThrow(() -> new IllegalStateException("Missing universal lexicon: " + this.language()));
    }

    private static Map<String, String> loaded(Language language) {
        return new CarriedResource("/embedded/universals/%s.txt".formatted(language.label())).text().lines()
            .map(UniversalLexicon::fields)
            .collect(Collectors.toUnmodifiableMap(List::getFirst, List::getLast));
    }

    private static List<String> fields(String line) {
        List<String> fields = FIELDS.splitAsStream(line).toList();
        if (fields.size() != 2) {
            throw new IllegalStateException("Invalid universal lexicon entry: " + line);
        }
        return fields;
    }
}
