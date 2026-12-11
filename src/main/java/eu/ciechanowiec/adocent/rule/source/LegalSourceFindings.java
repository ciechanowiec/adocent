package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.InstrumentType;
import eu.ciechanowiec.adocent.facts.term.LegalType;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Legal source checks that concern a record as a whole.
 *
 * @param reading the source records and their original fields
 */
record LegalSourceFindings(SourceReading reading) {

    Stream<Finding> migration(BibliographyEntry entry) {
        if (
            this.reading().document().language() != Language.POLISH
                || entry.type().filter(type -> type == InstrumentType.LEGAL_SOURCE).isEmpty()
        ) {
            return Stream.empty();
        }
        String identifier = entry.fields().getOrDefault(CommonField.IDENTIFIER, "");
        return replacement(identifier).stream().map(
            type -> this.reading().found(
                entry, CommonField.TYPE,
                WordingCatalog.carried().formatted(
                    SourceSchemaMessage.TYPE_FOR_IDENTIFIER, Language.POLISH,
                    WordingCatalog.carried().text(type, Language.POLISH)
                )
            )
        );
    }

    Stream<Finding> prohibited(BibliographyEntry entry) {
        if (entry.type().filter(type -> type == LegalType.POLISH_RULING || type == LegalType.EU_RULING).isEmpty()) {
            return Stream.empty();
        }
        return this.reading().written(entry).stream()
            .filter(field -> LegalSourceCatalog.rulingReferences().matcher(field.value()).find())
            .map(
                field -> Finding.at(
                    field.line(),
                    WordingCatalog.carried()
                        .text(SourceMessage.RULING_REFERENCE_FIELD, this.reading().document().language())
                )
            );
    }

    private static Optional<LegalType> replacement(CharSequence identifier) {
        Optional<LegalType> journal = LegalSourceCatalog.journals().stream()
            .filter(value -> "polish".equals(value.legalOrder()) && value.recognizes(identifier))
            .findFirst().map(_ -> LegalType.POLISH_ACT);
        Optional<LegalType> signature = LegalSourceCatalog.repertories().stream()
            .filter(value -> "polish".equals(value.legalOrder()) && value.pattern().matcher(identifier).matches())
            .findFirst().map(_ -> LegalType.POLISH_RULING);
        return journal.or(() -> signature).or(
            () -> LegalSourceCatalog.euActNumber().matcher(identifier).matches()
                ? Optional.of(LegalType.EU_ACT) : Optional.empty()
        );
    }
}
