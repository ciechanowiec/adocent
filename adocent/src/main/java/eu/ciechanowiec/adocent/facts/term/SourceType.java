package eu.ciechanowiec.adocent.facts.term;

import java.util.Arrays;
import java.util.stream.Stream;

/**
 * The closed set of source type identities, shared across their domain groups.
 */
public sealed interface SourceType extends DocumentTerm permits InstrumentType, RecordType, WrittenType, MediaType,
    LegalType {

    /**
     * Gives every identity without depending on its external spelling.
     *
     * @return all identities
     */
    static SourceType[] values() {
        return Stream.<SourceType[]>of(
            InstrumentType.values(), RecordType.values(), WrittenType.values(), MediaType.values(), LegalType.values()
        ).flatMap(Arrays::stream).toArray(SourceType[]::new);
    }
}
