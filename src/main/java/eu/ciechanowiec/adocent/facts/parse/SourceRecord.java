package eu.ciechanowiec.adocent.facts.parse;

import java.util.Optional;

/**
 * Native field ownership for one bibliography candidate or explicit outer source record.
 *
 * @param position the owning item's expanded position, or the orphan record's first-term position
 * @param fields   the actual description list, absent when ownership cannot be established
 */
public record SourceRecord(int position, Optional<SourceFields> fields) {
}
