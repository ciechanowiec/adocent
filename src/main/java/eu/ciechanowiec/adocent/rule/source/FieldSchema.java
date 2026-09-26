package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.SourceField;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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

    private static final String GAP = "unknown";

    @Override
    public RuleId id() {
        return SourceReading.rule("FieldSchema");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.entries().stream().flatMap(entry -> entry(reading, entry)).toList();
    }

    private static Stream<Finding> entry(SourceReading reading, BibliographyEntry written) {
        EntrySchema schema = new EntrySchema(written);
        Map<String, FieldShape> shapes = schema.ordered()
            .orElseGet(List::of)
            .stream()
            .filter(field -> !EntrySchema.TITLE.equals(field))
            .collect(Collectors.toMap(SchemaField::key, SchemaField::shape, (first, _) -> first));
        Collection<String> required = schema.required().stream().map(SchemaField::key).toList();
        return SourceDateFields.fields(reading.parsed(), written).stream()
            .flatMap(field -> shaped(field, shapes, required, reading.document().language()));
    }

    /*
     * A field the schema names nothing about is passed over here rather than filtered out before,
     * because the lookup that says whether it is named is the same lookup that gives the shape.
     */
    private static Stream<Finding> shaped(
        SourceField field, Map<String, FieldShape> shapes, Collection<String> required, Language language
    ) {
        return Optional.ofNullable(shapes.get(field.key()))
            .flatMap(shape -> finding(field, shape, required, language))
            .stream();
    }

    private static Optional<Finding> finding(
        SourceField field, FieldShape shape, Collection<String> required, Language language
    ) {
        if (GAP.equals(field.value())) {
            return stated(field, required);
        }
        boolean blank = !FieldShape.TEXT.fits(field.value(), language);
        String message = blank
            ? "The \"%s\" field must not be blank".formatted(field.key())
            : "The \"%s\" value \"%s\" is not %s".formatted(field.key(), field.value(), shape.expected(language));
        return !blank && shape.fits(field.value(), language)
            ? Optional.empty()
            : Optional.of(Finding.at(field.line(), message));
    }

    private static Optional<Finding> stated(SourceField field, Collection<String> required) {
        if (reaching(field.key())) {
            return Optional.of(
                Finding.at(
                    field.line(),
                    ("The \"%s\" field cannot be \"%s\", because the class fields record the author's own "
                        + "acts of archiving, accessing and requesting").formatted(field.key(), GAP)
                )
            );
        }
        // Non-Contract standing can be required too. The fields do not establish contestability.
        return required.contains(field.key()) || EntrySchema.STATUS.key().equals(field.key())
            ? Optional.empty()
            : Optional.of(
                Finding.at(
                    field.line(),
                    "The optional field \"%s\" states \"%s\", where an optional field with nothing in it is left out"
                        .formatted(field.key(), GAP)
                )
            );
    }

    /*
     * Whether a field label belongs to some class rather than to a type. A class field records an
     * act of the author, which is why it is the one kind of field that cannot be left unstated.
     */
    private static boolean reaching(String key) {
        return !SourceClasses.declaredBy(List.of(key)).isEmpty();
    }
}
