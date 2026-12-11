package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Map;
import java.util.Optional;

/**
 * A source token retaining its possible numeric reading in each supported language.
 *
 * @param text     the original token spelling
 * @param offset   its zero-based source position
 * @param end      its exclusive source end
 * @param readings the numeric readings available in English and Polish
 */
record CountToken(String text, int offset, int end, Map<Language, CountWord> readings) {

    CountToken {
        readings = Map.copyOf(readings);
    }

    @Override
    public Map<Language, CountWord> readings() {
        return Map.copyOf(this.readings);
    }

    Optional<CountWord> word(Language language) {
        return Optional.ofNullable(this.readings().get(language));
    }

    boolean kind(CountWord.Kind kind) {
        return this.readings().values().stream().anyMatch(word -> word.kind() == kind);
    }

    boolean numeric() {
        return !this.readings().isEmpty() && !this.kind(CountWord.Kind.BOTH) && !this.kind(CountWord.Kind.JOIN);
    }
}
