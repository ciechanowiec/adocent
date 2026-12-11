package eu.ciechanowiec.adocent.facts.parse;

import java.util.List;
import java.util.Optional;

/**
 * One actual source-field term and its unsubstituted value.
 *
 * @param positions  proved expanded positions of the term and value, empty when unavailable
 * @param key        the written term
 * @param value      the written value, empty for a present term without a description
 * @param singleLine proved physical-line result, absent when the source correspondence is unavailable
 */
public record SourceFieldValue(List<Integer> positions, String key, String value, Optional<Boolean> singleLine) {

    /**
     * Retains occurrence positions without exposing a mutable collection.
     */
    public SourceFieldValue {
        positions = List.copyOf(positions);
    }
}
