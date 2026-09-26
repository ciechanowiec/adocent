package eu.ciechanowiec.adocent.facts;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * One entry of the bibliography of the document.
 *
 * <p>The class of an entry follows from the fields it carries rather than from anything it declares,
 * so an entry carrying the fields of no class, or of two, is left unclassified for a rule to object
 * to. The fields are kept as written, keyed by the label in front of each of them.
 *
 * @param anchor      the anchor the entry declares, which a citation points at
 * @param label       the reference label the entry is written with
 * @param fields      the fields of the entry, keyed by their labels and in the order they are written
 * @param sourceClass the class the fields of the entry put it in
 * @param type        the type the entry states, when it states one
 * @param status      the status the entry states, when it states one
 * @param span        the place in the sources the entry was written at
 */
public record BibliographyEntry(
    Anchor anchor,
    String label,
    Map<String, String> fields,
    SourceClass sourceClass,
    Optional<String> type,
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
    public Map<String, String> fields() {
        return ordered(this.fields);
    }

    private static Map<String, String> ordered(Map<String, String> fields) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }
}
