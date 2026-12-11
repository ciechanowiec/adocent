package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * One entry of the bibliography of the document.
 *
 * <p>The class of an entry follows from the fields it carries rather than from anything it declares,
 * so an entry carrying the fields of no class, or of two, is left unclassified for a rule to object
 * to. Field values retain their original wording and are keyed by stable identities. Native source
 * records retain the written labels, unknown fields and repeated occurrences.
 *
 * @param anchor      the anchor the entry declares, which a citation points at
 * @param label       the reference label the entry is written with
 * @param fields      the first value of each recognized field, keyed by identity and kept in written order
 * @param sourceClass the class the fields of the entry put it in
 * @param type        the recognized source type, absent for a missing or unknown type value
 * @param status      the status the entry states, when it states one
 * @param span        the place in the sources the entry was written at
 */
public record BibliographyEntry(
    Anchor anchor,
    String label,
    Map<SourceFieldName, String> fields,
    SourceClass sourceClass,
    Optional<SourceType> type,
    Optional<String> status,
    SourceSpan span
) implements DocumentElement {

    /**
     * Copies the fields so that the entry stays the entry it was read as.
     */
    public BibliographyEntry {
        fields = ordered(fields);
    }

    @Override
    public Map<SourceFieldName, String> fields() {
        return ordered(this.fields);
    }

    private static Map<SourceFieldName, String> ordered(Map<SourceFieldName, String> fields) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }
}
