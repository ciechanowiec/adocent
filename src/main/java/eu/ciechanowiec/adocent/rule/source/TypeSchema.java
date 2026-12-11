package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.BasicFieldShape;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.SchemaField;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceTypes;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Requires a title on every entry and checks the fields its type and class define.
 *
 * <p>The type catalog is closed, and each type fixes both which fields an entry of that kind always
 * carries and the order they are written in. A type outside the catalog leaves the artifact
 * described by a word the reader has to guess at, a missing field leaves it undescribed in the one
 * respect its kind always states, and a field of another kind or a field out of the catalog order
 * turns the record into prose the reader has to read rather than a record it can scan.
 *
 * @param repository the project the entries are read in
 */
record TypeSchema(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("TypeSchema");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.entries().stream()
            .flatMap(entry -> Stream.concat(title(reading, entry), entry(reading, entry).stream()))
            .toList();
    }

    private static Stream<Finding> title(SourceReading reading, BibliographyEntry entry) {
        SourceFieldName key = EntrySchema.TITLE.key();
        Language language = reading.document().language();
        if (!entry.fields().containsKey(key)) {
            return Stream.of(
                Finding.at(
                    entry,
                    WordingCatalog.carried().formatted(SourceSchemaMessage.TITLE_REQUIRED, language, reading.label(key))
                )
            );
        }
        return BasicFieldShape.TEXT.fits(entry.fields().get(key), language)
            ? Stream.empty()
            : Stream.of(
                reading.found(
                    entry, key,
                    WordingCatalog.carried().formatted(SourceSchemaMessage.FIELD_BLANK, language, reading.label(key))
                )
            );
    }

    /*
     * An entry whose fields name no class or two is left to the class rule, because the fields of an
     * entry follow from its class as much as from its type. The title is checked independently.
     */
    private static List<Finding> entry(SourceReading reading, BibliographyEntry written) {
        EntrySchema schema = new EntrySchema(written);
        if (schema.reachable().isEmpty()) {
            return List.of();
        }
        return schema.ordered()
            .map(ordered -> checked(reading, written, ordered))
            .orElseGet(() -> List.of(untyped(reading, written)));
    }

    private static Finding untyped(SourceReading reading, BibliographyEntry entry) {
        Language language = reading.document().language();
        String catalog = String.join(", ", SourceTypes.names(language));
        WordingCatalog said = WordingCatalog.carried();
        return Optional.ofNullable(entry.fields().get(CommonField.TYPE))
            .map(
                stated -> reading.found(
                    entry,
                    EntrySchema.TYPE.key(),
                    said.formatted(SourceSchemaMessage.TYPE_UNKNOWN, language, stated, catalog)
                )
            ).orElseGet(
                () -> Finding.at(
                    entry,
                    said.formatted(
                        SourceSchemaMessage.TYPE_MISSING, language, reading.label(EntrySchema.TYPE.key()), catalog
                    )
                )
            );
    }

    private static List<Finding> checked(
        SourceReading reading, BibliographyEntry entry, Collection<SchemaField> ordered
    ) {
        return Stream.of(
            ordered(reading, entry, ordered), lacking(reading, entry, ordered),
            new LegalSourceFindings(reading).migration(entry)
        ).flatMap(findings -> findings).toList();
    }

    private static Stream<Finding> ordered(
        SourceReading reading, BibliographyEntry entry, Collection<SchemaField> ordered
    ) {
        List<SourceFieldName> keys = ordered.stream().map(SchemaField::key).toList();
        String stated = String.join(", ", keys.stream().map(reading::label).toList());
        Collection<Finding> found = new ArrayList<>();
        int previous = -1;
        Placing placing = new Placing(stated, reading.document().language());
        for (SourceField field : reading.written(entry)) {
            int index = field.name().map(keys::indexOf).orElse(-1);
            found.addAll(placed(field, index, previous, placing));
            previous = Math.max(previous, index);
        }
        return found.stream();
    }

    private static List<Finding> placed(SourceField field, int index, int previous, Placing placing) {
        if (index < 0) {
            return List.of(Finding.at(field.line(), placing.said(SourceSchemaMessage.FIELD_UNKNOWN, field)));
        }
        return index < previous
            ? List.of(Finding.at(field.line(), placing.said(SourceSchemaMessage.FIELD_ORDER, field)))
            : List.of();
    }

    private static Stream<Finding> lacking(
        SourceReading reading, BibliographyEntry entry, Collection<SchemaField> ordered
    ) {
        return new EntrySchema(entry).required()
            .stream()
            .filter(ordered::contains)
            .filter(field -> !EntrySchema.TITLE.equals(field))
            .filter(field -> field.key() != CommonField.STATUS)
            .filter(field -> !entry.fields().containsKey(field.key()))
            .map(
                field -> Finding.at(
                    entry,
                    WordingCatalog.carried().formatted(
                        SourceSchemaMessage.FIELD_LACKING, reading.document().language(), reading.label(field.key())
                    )
                )
            );
    }

    /*
     * The fields of an entry in their order, as a finding lists them, and the language it is worded in.
     */
    private record Placing(String stated, Language language) {

        String said(SourceSchemaMessage message, SourceField field) {
            return WordingCatalog.carried().formatted(message, this.language(), field.key(), this.stated());
        }
    }
}
