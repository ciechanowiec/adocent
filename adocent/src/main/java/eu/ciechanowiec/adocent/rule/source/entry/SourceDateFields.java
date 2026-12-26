package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.term.DocumentField;
import eu.ciechanowiec.adocent.facts.term.PublicationField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.facts.term.TechnicalField;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * Source fields whose dates are typed values or author-written descriptions.
 *
 * <p>The schema decides ownership. Exact titles and identifiers retain their spelling. Prose in
 * other text fields follows the document's date convention. Typed date fields are checked only by
 * the field-schema rule.
 */
@UtilityClass
public final class SourceDateFields {

    private static final Set<SourceFieldName> EXACT = Set.of(
        CommonField.TITLE, CommonField.TYPE, CommonField.IDENTIFIER, DocumentField.NUMBER,
        DocumentField.ENTRY_NUMBER, CommonField.VERSION, PublicationField.ISBN, PublicationField.DOI,
        TechnicalField.COMMIT, TechnicalField.BRANCH, TechnicalField.HOST_AND_PATH, TechnicalField.TICKET_NUMBER
    );

    private static final Set<SourceFieldName> DESCRIPTIONS = Set.of(
        CommonField.STATUS, AccessField.ACCESS, AccessField.NOT_ARCHIVED, CommonField.DESCRIPTION,
        TechnicalField.DEPICTS, DocumentField.PERIOD_COVERED, CorrespondenceField.TIME_RANGE, TechnicalField.DURATION
    );

    /**
     * Reads an entry at its position in the expanded source, including entries from included files.
     *
     * @param parsed the document holding the entry
     * @param entry  the entry to read
     * @return the fields, with their original file and line positions
     * @throws IllegalArgumentException when the entry does not belong to this document reading
     */
    public static List<SourceField> fields(ParsedDocument parsed, BibliographyEntry entry) {
        Set<String> seen = new HashSet<>();
        return occurrence(parsed, entry).fields().stream()
            .filter(field -> seen.add(field.identity()))
            .toList();
    }

    /*
     * Repeated includes can create equal entries and equal original spans. The public entry object
     * belongs to one model encounter, whose corresponding item retains the expanded position.
     */
    private static EntryBlock occurrence(ParsedDocument parsed, BibliographyEntry entry) {
        Document document = parsed.document();
        List<BibliographyEntry> entries = document.markup().bibliography();
        int index = Optional.ofNullable(
            IntStream.range(0, entries.size()).collect(
                IdentityHashMap<BibliographyEntry, Integer>::new,
                (encounters, position) -> encounters.put(entries.get(position), position),
                IdentityHashMap::putAll
            ).get(entry)
        ).orElseThrow(
            () -> new IllegalArgumentException("The source entry does not belong to this document reading")
        );
        return new BibliographyItems(parsed).declared().get(index).block();
    }

    /**
     * Gives the free-text source lines whose authored dates the prose date rule checks.
     *
     * @param parsed the document to read
     * @return the original lines, without typed date fields or exact identifiers
     */
    public static Set<SourceLine> prose(ParsedDocument parsed) {
        Document document = parsed.document();
        return document.markup().bibliography().stream()
            .flatMap(entry -> prose(parsed, entry).stream())
            .collect(Collectors.toUnmodifiableSet());
    }

    private static List<SourceLine> prose(ParsedDocument parsed, BibliographyEntry entry) {
        return authored(parsed, entry).stream()
            .filter(field -> field.name().filter(TechnicalField.DURATION::equals).isEmpty())
            .filter(field -> field.name().filter(DESCRIPTIONS::contains).isPresent())
            .filter(
                field -> EntryBlock.field(field.line()).filter(
                    written -> written.key().equals(field.key())
                        && written.value().equals(field.value())
                ).isPresent()
            ).map(SourceField::line).toList();
    }

    /**
     * Gives unsubstituted author descriptions independently of exact source-position certainty.
     *
     * @param parsed the document holding the records
     * @return the free-text values with a proved line or their owning entry as diagnostic fallback
     */
    public static List<SourceField> authored(ParsedDocument parsed) {
        Document document = parsed.document();
        return document.markup().bibliography().stream().flatMap(entry -> authored(parsed, entry).stream())
            .filter(field -> field.name().filter(DESCRIPTIONS::contains).isPresent()).toList();
    }

    private static List<SourceField> authored(ParsedDocument parsed, BibliographyEntry entry) {
        Map<SourceFieldName, FieldShape> shapes = new EntrySchema(entry).ordered().orElseGet(List::of).stream()
            .collect(Collectors.toMap(SchemaField::key, SchemaField::shape, (first, _) -> first));
        return fields(parsed, entry).stream()
            .filter(field -> field.name().filter(EXACT::contains).isEmpty())
            .filter(
                field -> field.name().map(shapes::get).filter(
                    shape -> shape == BasicFieldShape.TEXT || shape == BasicFieldShape.STANDING || shape
                        == BasicFieldShape.DURATION
                ).isPresent()
            ).toList();
    }
}
