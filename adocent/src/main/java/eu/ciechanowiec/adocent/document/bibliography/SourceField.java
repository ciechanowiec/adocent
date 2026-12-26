package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Optional;

/**
 * One field of a bibliography entry, together with the line it is written on.
 *
 * <p>The parsed entry keeps its fields as a map, which loses both the line each of them was written
 * on and the fact that a key was written twice. A rule that reports a field has to place the finding
 * at that field and has to see a repeated key as two fields, so it reads them as this instead.
 *
 * @param key   the label in front of the field, as written
 * @param value the text after the label, stripped of the space around it
 * @param line  the proved field line, or the owning item when preprocessing obscures the field position
 */
public record SourceField(String key, String value, SourceLine line) {

    /**
     * Resolves the original field label while retaining its spelling and location.
     *
     * @return the recognized field identity
     */
    public Optional<SourceFieldName> name() {
        return WordingCatalog.carried().field(this.key());
    }

    /**
     * Gives a stable duplicate key, retaining unknown labels verbatim.
     *
     * @return the identity or the unrecognized label
     */
    public String identity() {
        return this.name().map(SourceFieldName::id).orElse(this.key());
    }
}
