package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.AccessField;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.SourceFieldName;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One reachability class of a source, with the fields that put an entry in it.
 *
 * <p>The class states how the reader gets to the artifact: it was archived beside the document, it
 * is on the web, it was obtained on request, or it cannot be archived at all. The class is read from
 * the fields an entry carries rather than declared, so any one of a class's fields pins the entry to
 * that class, and an entry carrying the fields of two classes states two routes to one artifact.
 *
 * @param kind     the class itself
 * @param label    how a finding names the class
 * @param required the fields an entry of this class always carries
 * @param optional the fields an entry of this class carries when it has them
 */
record SourceClasses(
    SourceClass kind, String label, List<SchemaField> required, List<SchemaField> optional
) {

    private static final List<SourceClasses> CATALOG = catalog();

    /**
     * Copies the fields so that the class stays the class the catalog declares.
     */
    SourceClasses {
        required = List.copyOf(required);
        optional = List.copyOf(optional);
    }

    @Override
    public List<SchemaField> required() {
        return List.copyOf(this.required);
    }

    @Override
    public List<SchemaField> optional() {
        return List.copyOf(this.optional);
    }

    /**
     * Gives the fields of the class, the required ones first.
     *
     * @return the fields, in the order an entry of this class writes them
     */
    List<SchemaField> fields() {
        return Stream.concat(this.required().stream(), this.optional().stream()).toList();
    }

    /**
     * Finds the classes a set of field labels puts an entry in.
     *
     * @param keys the labels the entry writes its fields under
     * @return every class at least one of those labels belongs to
     */
    static Set<SourceClasses> declaredBy(Collection<SourceFieldName> keys) {
        return CATALOG.stream()
            .filter(declared -> declared.fields().stream().anyMatch(field -> keys.contains(field.key())))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Names every class of the catalog together with the fields it is declared by.
     *
     * @return that wording, for a finding to tell the author what the four routes are
     */
    static String stated(Language language) {
        return CATALOG.stream()
            .map(
                declared -> "%s (%s)".formatted(
                    declared.label(),
                    declared.required().stream().map(field -> WordingCatalog.carried().text(field.key(), language))
                        .collect(Collectors.joining(", "))
                )
            ).collect(Collectors.joining(", "));
    }

    private static List<SourceClasses> catalog() {
        return List.of(
            new SourceClasses(
                SourceClass.ARCHIVED_FILE,
                "archived file",
                List.of(
                    new SchemaField(AccessField.ARCHIVED_AS, FieldShape.PATH),
                    new SchemaField(AccessField.SHA_256, FieldShape.DIGEST)
                ),
                List.of()
            ),
            new SourceClasses(
                SourceClass.WEB_SOURCE,
                "web",
                List.of(
                    new SchemaField(AccessField.URL, FieldShape.ADDRESS),
                    new SchemaField(AccessField.ACCESSED, FieldShape.PARTIAL_DATE)
                ),
                List.of(new SchemaField(AccessField.ACCESS, FieldShape.TEXT))
            ),
            new SourceClasses(
                SourceClass.REQUEST,
                "request",
                List.of(
                    new SchemaField(AccessField.REQUEST_OF, FieldShape.PARTIAL_DATE),
                    new SchemaField(AccessField.BY, FieldShape.TEXT)
                ),
                List.of()
            ),
            new SourceClasses(
                SourceClass.NOT_ARCHIVABLE,
                "not archived",
                List.of(new SchemaField(AccessField.NOT_ARCHIVED, FieldShape.TEXT)),
                List.of()
            )
        );
    }
}
