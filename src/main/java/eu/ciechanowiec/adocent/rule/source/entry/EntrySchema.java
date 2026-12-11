package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The fields one bibliography entry may carry, in the order it writes them.
 *
 * <p>The title comes first, followed by the type and its ordered fields, and then access fields.
 * A type can declare its own standing field and shape. Other types retain the generic standing field
 * after their identifying fields. A request carries no type, because the artifact is the
 * request itself and its kind is what asked for it.
 *
 * @param entry the entry to read the schema of
 */
public record EntrySchema(BibliographyEntry entry) {

    /**
     * The field every entry carries, whatever its type or class.
     */
    public static final SchemaField TITLE = new SchemaField(CommonField.TITLE, BasicFieldShape.TEXT);

    /**
     * The field the type of an entry is stated in.
     */
    public static final SchemaField TYPE = new SchemaField(CommonField.TYPE, BasicFieldShape.TEXT);

    /**
     * The field the standing of an artifact is stated in.
     */
    public static final SchemaField STATUS = new SchemaField(CommonField.STATUS, BasicFieldShape.STANDING);

    /**
     * Gives the one class the fields of the entry put it in.
     *
     * @return that class, or nothing when the fields name no class or two of them
     */
    public Optional<SourceClasses> reachable() {
        Set<SourceClasses> declared = SourceClasses.declaredBy(this.entry().fields().keySet());
        return declared.size() == 1 ? declared.stream().findFirst() : Optional.empty();
    }

    /**
     * Gives the type the entry states.
     *
     * @return the type, or nothing when the entry states none or states one outside the catalog
     */
    public Optional<SourceTypes> kind() {
        return this.entry().type().flatMap(SourceTypes::named);
    }

    /**
     * Gives every field the entry may carry, in the order it writes them.
     *
     * @return the fields, or nothing when the entry states a type the catalog does not carry
     */
    public Optional<List<SchemaField>> ordered() {
        return this.reachable().flatMap(this::listed);
    }

    /**
     * Gives the fields the entry always carries.
     *
     * @return the title followed by the fields the type and class require
     */
    public List<SchemaField> required() {
        return Stream.of(
            Stream.of(TITLE), this.reachable()
                .map(
                    reached -> reached.kind() == SourceClass.REQUEST
                        ? List.<SchemaField>of()
                        : this.kind().stream().flatMap(type -> type.required().stream()).toList()
                ).orElseGet(List::of).stream(),
            this.additional().stream(),
            this.statusRequired() ? Stream.of(this.status()) : Stream.<SchemaField>empty(),
            this.reachable().stream().flatMap(reached -> reached.required().stream())
        ).flatMap(fields -> fields).toList();
    }

    /**
     * Says whether the declared type establishes the duty to state standing.
     *
     * @return whether Status is unconditionally required; other entries may require it when their
     *         standing is contestable, which the available fields do not establish
     */
    public boolean statusRequired() {
        return this.kind().map(SourceTypes::statusRequired).orElse(Boolean.FALSE);
    }

    /**
     * Gives the status field of the source type of the entry.
     *
     * @return the field its type declares, or the common status field when the type declares none
     */
    public SchemaField status() {
        return this.kind().stream().flatMap(type -> type.fields().stream())
            .filter(field -> field.key() == CommonField.STATUS).findFirst().orElse(STATUS);
    }

    private List<SchemaField> additional() {
        List<SourceFieldName> keys = new LegalRecord(this.entry()).extraRequired();
        return this.kind().stream().flatMap(type -> type.fields().stream())
            .filter(field -> keys.contains(field.key())).toList();
    }

    /**
     * Names the fields of the entry, for a finding to tell the author what they are.
     *
     * @return the labels, separated by commas, in the order the entry writes them
     */
    String stated(Language language) {
        return this.ordered()
            .orElseGet(List::of)
            .stream()
            .map(field -> WordingCatalog.carried().text(field.key(), language))
            .collect(Collectors.joining(", "));
    }

    private Optional<List<SchemaField>> listed(SourceClasses reached) {
        if (reached.kind() == SourceClass.REQUEST) {
            return Optional.of(Stream.concat(Stream.of(TITLE, STATUS), reached.required().stream()).toList());
        }
        return this.kind()
            .map(
                type -> Stream.of(
                    Stream.of(TITLE, TYPE),
                    type.fields().stream(),
                    type.fields().stream().anyMatch(field -> field.key() == CommonField.STATUS)
                        ? Stream.<SchemaField>empty() : Stream.of(STATUS),
                    reached.fields().stream()
                ).flatMap(fields -> fields)
                    .toList()
            );
    }
}
