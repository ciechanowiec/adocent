package eu.ciechanowiec.adocent.api;

import java.util.List;
import java.util.Optional;

/**
 * The description list owned directly by one outer ordered source item.
 *
 * @param position      the proved first-term position, absent when preprocessing obscures it
 * @param styled        whether the parser assigned its horizontal style and source-fields role
 * @param values        the actual terms and values in encounter order, including repeated terms
 * @param metadataLines protected field-form lines within the native owner's bounded record
 */
public record SourceFields(
    Optional<Integer> position, boolean styled, List<SourceFieldValue> values, List<Integer> metadataLines
) {

    /**
     * Keeps the parsed occurrences immutable.
     */
    public SourceFields {
        values = List.copyOf(values);
        metadataLines = List.copyOf(metadataLines);
    }
}
