package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One type of the closed catalog of source types, with the fields that type fixes.
 *
 * <p>The type names what kind of artifact a source is, and each kind has fields that are
 * constitutional for it: a contract has parties, an email has a sender and a moment it was sent, a
 * standard has an identifier. The catalog is closed, with a fallback for artifacts the specific types
 * do not describe, so that a source is never left described by a word the reader has to
 * guess the meaning of.
 *
 * @param name           the word the type is stated by
 * @param required       the fields an entry of this type always carries
 * @param optional       the fields an entry of this type carries when it has them
 * @param statusRequired whether this type always declares its standing
 */
public record SourceTypes(
    SourceType name, List<SchemaField> required, List<SchemaField> optional, boolean statusRequired
) {

    private static final List<SourceTypes> CATALOG = SourceRecords.types();

    /**
     * Copies the fields so that the type stays the type the catalog declares.
     */
    public SourceTypes {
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
     * Finds the type a bibliography entry states.
     *
     * @param name the word the entry states its type by
     * @return the type, or nothing when the catalog carries no type of that name
     */
    static Optional<SourceTypes> named(SourceType name) {
        return CATALOG.stream().filter(type -> type.name().equals(name)).findFirst();
    }

    /**
     * Names every type of the catalog.
     *
     * @return the names, in the order the catalog declares them
     */
    public static List<String> names(Language language) {
        return CATALOG.stream().map(type -> WordingCatalog.carried().text(type.name(), language)).toList();
    }

    /**
     * Gives the fields of the type, the required ones first.
     *
     * @return the fields, in the order an entry of this type writes them
     */
    public List<SchemaField> fields() {
        return Stream.concat(this.required().stream(), this.optional().stream()).toList();
    }
}
