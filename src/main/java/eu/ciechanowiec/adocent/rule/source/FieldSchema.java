package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.BasicFieldShape;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.LegalRecord;
import eu.ciechanowiec.adocent.rule.source.entry.RecordShape;
import eu.ciechanowiec.adocent.rule.source.entry.SchemaField;
import eu.ciechanowiec.adocent.rule.source.entry.SourceClasses;
import eu.ciechanowiec.adocent.rule.source.entry.SourceDateFields;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Rejects a field value written outside the shape its key requires.
 *
 * <p>A field of an entry is an identity the reader acts on, and a value outside its shape is an
 * identity nothing can be done with: a date that cannot be parsed, an address that is not an
 * address, a digest that pins no bytes. The literal value that stands for a gap is read the same
 * way. A required field the author could not establish states it, so the reader sees a gap that was
 * checked. An optional field with nothing in it is left out instead, and a class field never states
 * it, because the class fields record the author's own acts of archiving, accessing and requesting.
 *
 * @param repository the project the entries are read in
 */
record FieldSchema(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("FieldSchema");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return Stream.concat(
            reading.entries().stream().flatMap(entry -> entry(reading, entry)),
            new RulingReferences(parsed).findings().stream()
        ).toList();
    }

    private static Stream<Finding> entry(SourceReading reading, BibliographyEntry written) {
        EntrySchema schema = new EntrySchema(written);
        Map<SourceFieldName, RecordShape> shapes = schema.ordered()
            .orElseGet(List::of)
            .stream()
            .filter(field -> !EntrySchema.TITLE.equals(field))
            .collect(
                Collectors.toMap(
                    SchemaField::key, field -> new RecordShape(field.shape(), new LegalRecord(written)),
                    (first, _) -> first
                )
            );
        Collection<SourceFieldName> required = schema.required().stream().map(SchemaField::key).toList();
        Stream<Finding> shapesFound = SourceDateFields.fields(reading.parsed(), written).stream()
            .flatMap(field -> shaped(field, shapes, required, reading.document().language()));
        return Stream.concat(shapesFound, new LegalSourceFindings(reading).prohibited(written));
    }

    /*
     * A field the schema names nothing about is passed over here rather than filtered out before,
     * because the lookup that says whether it is named is the same lookup that gives the shape.
     */
    private static Stream<Finding> shaped(
        SourceField field, Map<SourceFieldName, RecordShape> shapes, Collection<SourceFieldName> required,
        Language language
    ) {
        return field.name().map(shapes::get)
            .flatMap(shape -> finding(field, shape, required, language))
            .stream();
    }

    private static Optional<Finding> finding(
        SourceField field, RecordShape shape, Collection<SourceFieldName> required, Language language
    ) {
        WordingCatalog said = WordingCatalog.carried();
        if (said.find(List.of(MarkerWording.UNKNOWN), field.value()).isPresent()) {
            return stated(field, required, language);
        }
        boolean blank = !BasicFieldShape.TEXT.fits(field.value(), language);
        String message = blank ? said.formatted(SourceSchemaMessage.FIELD_BLANK, language, field.key())
            : said.formatted(
                SourceSchemaMessage.VALUE_SHAPE, language, field.key(), field.value(), shape.expected(language)
            );
        return !blank && shape.fits(field.value(), language)
            ? shape.wording(field.value(), language).map(wording -> Finding.at(field.line(), wording))
            : Optional.of(Finding.at(field.line(), message));
    }

    private static Optional<Finding> stated(
        SourceField field, Collection<SourceFieldName> required, Language language
    ) {
        WordingCatalog said = WordingCatalog.carried();
        if (field.name().filter(FieldSchema::reaching).isPresent()) {
            return Optional.of(
                Finding.at(
                    field.line(),
                    said.formatted(SourceSchemaMessage.CLASS_FIELD_UNKNOWN, language, field.key(), field.value())
                )
            );
        }
        // Non-Contract standing can be required too. The fields do not establish contestability.
        return field.name().filter(name -> required.contains(name) || name == CommonField.STATUS).isPresent()
            ? Optional.empty()
            : Optional.of(
                Finding.at(
                    field.line(),
                    said.formatted(SourceSchemaMessage.OPTIONAL_UNKNOWN, language, field.key(), field.value())
                )
            );
    }

    /*
     * Whether a field label belongs to some class rather than to a type. A class field records an
     * act of the author, which is why it is the one kind of field that cannot be left unstated.
     */
    private static boolean reaching(SourceFieldName key) {
        return !SourceClasses.declaredBy(List.of(key)).isEmpty();
    }
}
