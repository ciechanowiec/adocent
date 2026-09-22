package eu.ciechanowiec.adocent.languagetool;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The parent identity of a reviewed lexical replacement emitted under an entry-specific ID.
 *
 * <p>Only these exact IDs project to a parent. The remaining replacement entries include names,
 * brands and changes of meaning which a table lookup cannot justify. Keeping the parent identity
 * preserves its existing configuration, category, error severity and diagnostic name.
 *
 * @param emittedId the identifier carried by the actual upstream match
 */
record ReplacementProjection(String emittedId) {

    private static final String GENERAL = "EN_SIMPLE_REPLACE";

    private static final String AMERICAN = "EN_US_SIMPLE_REPLACE";

    private static final Set<String> GENERAL_FORMS = Set.of(
        "BUSSINES", "BUSSINESS", "ADD_OB", "ADD_OBS", "ADD_OM", "ADD_OMS", "AEROGRAMMES"
    );

    private static final Map<String, String> PARENTS = Stream.concat(
        GENERAL_FORMS.stream().map(form -> Map.entry(GENERAL + "_" + form, GENERAL)),
        Stream.of("AEROPLANE", "AEROPLANES").map(form -> Map.entry(AMERICAN + "_" + form, AMERICAN))
    ).collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    /**
     * Gives the catalog identity, leaving every unreviewed emitted identifier unchanged.
     *
     * @return the reviewed parent or the unchanged emitted ID
     */
    String declaredId() {
        return PARENTS.getOrDefault(this.emittedId(), this.emittedId());
    }

    /**
     * Says whether this match is a reviewed lexical replacement requiring spelling protections.
     *
     * @return whether this exact emitted ID belongs to the closed projection
     */
    boolean selected() {
        return PARENTS.containsKey(this.emittedId());
    }
}
