package eu.ciechanowiec.adocent.api;

import java.util.Optional;

/**
 * Native field ownership for one recognized bibliography candidate.
 *
 * @param position the candidate's one-based expanded source position
 * @param fields   the directly attached description list, absent when ownership cannot be established
 */
public record SourceRecord(int position, Optional<SourceFields> fields) {
}
