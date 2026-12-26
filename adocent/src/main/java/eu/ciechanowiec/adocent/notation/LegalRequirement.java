package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalValue;
import java.util.List;

/**
 * Additional identifying fields required by a controlled source-field value.
 *
 * @param type          the owning source type
 * @param field         the controlling field identity
 * @param value         the controlling value
 * @param extraRequired the added field identities
 */
public record LegalRequirement(String type, String field, LegalValue value, List<String> extraRequired) {

    /**
     * Keeps the condition's requirements immutable.
     */
    public LegalRequirement {
        extraRequired = List.copyOf(extraRequired);
    }
}
