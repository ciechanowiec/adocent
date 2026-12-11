package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * A source field's closed syntax contract, implemented by ordinary and legal field shapes.
 */
public sealed interface FieldShape permits BasicFieldShape, LegalFieldShape {

    /**
     * Gives the declared shape's stable enumeration name.
     *
     * @return the shape identity
     */
    String name();

    /**
     * Checks the complete written value against this shape.
     *
     * @param value    the authored field value
     * @param language the document language
     * @return whether the shape accepts the value
     */
    boolean fits(CharSequence value, Language language);

    /**
     * Gives the shared catalog identity.
     *
     * @return the lowercase identifier with hyphens
     */
    default String identifier() {
        return this.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * Gives the field notation requested by a diagnostic.
     *
     * @param language the language used by date and status examples
     * @return the expected written form
     */
    default String expected(Language language) {
        return WordingCatalog.carried().text(SourceRecords.expected(this.identifier()), language);
    }

    /**
     * Lists every supported shape without admitting project-defined additions.
     *
     * @return the ordinary and legal shapes
     */
    static List<FieldShape> values() {
        return Stream.<FieldShape>concat(
            Arrays.stream(BasicFieldShape.values()), Arrays.stream(LegalFieldShape.values())
        ).toList();
    }

    /**
     * Resolves a catalog identity to its implementation.
     *
     * @param name the uppercase enumeration name
     * @return the declared shape
     * @throws IllegalArgumentException when the catalog names no supported shape
     */
    static FieldShape valueOf(String name) {
        return values().stream().filter(shape -> shape.name().equals(name)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown field shape: " + name));
    }
}
