package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import eu.ciechanowiec.adocent.wording.WrittenTerm;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Requires recognized source labels and controlled values in the document's language.
 */
record SourceWording() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("Wording");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new BibliographyItems(parsed).all().stream().flatMap(item -> item.block().fields().stream())
            .flatMap(field -> findings(field, parsed.document().language())).toList();
    }

    private static Stream<Finding> findings(SourceField field, Language language) {
        Optional<WrittenTerm> label = field.name().map(name -> new WrittenTerm(name, field.key()));
        return Stream.concat(label.stream(), value(field).stream()).flatMap(
            term -> term.problem(language).map(message -> Finding.at(field.line(), message)).stream()
        );
    }

    private static Optional<WrittenTerm> value(SourceField field) {
        WordingCatalog catalog = WordingCatalog.carried();
        Optional<WrittenTerm> unknown = catalog.find(List.of(MarkerWording.UNKNOWN), field.value())
            .map(term -> new WrittenTerm(term, field.value()));
        return field.name().flatMap(
            name -> unknown.or(
                () -> switch (name) {
                    case CommonField.TYPE -> catalog.type(field.value()).map(
                        term -> new WrittenTerm(term, field.value())
                    );
                    case CommonField.STATUS -> status(field.value());
                    default -> Optional.empty();
                }
            )
        );
    }

    private static Optional<WrittenTerm> status(String value) {
        return Stream.of(MarkerWording.STATUS_DRAFT, MarkerWording.STATUS_FINAL).flatMap(
            term -> WordingCatalog.carried().prefix(term, value).map(prefix -> new WrittenTerm(term, prefix)).stream()
        ).findFirst();
    }
}
