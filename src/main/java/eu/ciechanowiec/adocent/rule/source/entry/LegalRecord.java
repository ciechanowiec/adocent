package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.DocumentField;
import eu.ciechanowiec.adocent.facts.term.LegalType;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.notation.CourtRepertory;
import eu.ciechanowiec.adocent.notation.LegalForm;
import eu.ciechanowiec.adocent.notation.LegalRequirement;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The form-dependent requirements of one legal source record.
 *
 * @param entry the source record
 */
public record LegalRecord(BibliographyEntry entry) {

    List<LegalForm> forms() {
        return LegalSourceCatalog.forms().stream()
            .filter(form -> this.entry().type().filter(type -> type.id().equals(form.type())).isPresent()).toList();
    }

    Optional<LegalForm> form() {
        String kind = this.entry().fields().getOrDefault(DocumentField.KIND, "");
        return this.forms().stream().filter(
            form -> WordingCatalog.carried().find(List.of(form.value()), kind).isPresent()
        ).findFirst();
    }

    List<SourceFieldName> extraRequired() {
        Stream<String> form = this.form().stream().flatMap(value -> value.extraRequired().stream());
        Stream<String> conditional = LegalSourceCatalog.requirements().stream().filter(this::applies)
            .flatMap(requirement -> requirement.extraRequired().stream());
        return Stream.concat(form, conditional).distinct().map(WordingCatalog.carried()::fieldIdentity).toList();
    }

    List<LegalValue> values(FieldShape shape) {
        return shape instanceof LegalFieldShape legal ? this.values(legal) : List.of();
    }

    private List<LegalValue> values(LegalFieldShape shape) {
        return switch (shape) {
            case LEGAL_FORM -> this.forms().stream().map(LegalForm::value).toList();
            case ACT_CHARACTER -> this.form().map(LegalForm::characters).filter(
                values -> !values.isEmpty()
            ).orElseGet(() -> LegalSourceCatalog.values(shape.identifier()));
            case ACT_STANDING, FINALITY -> LegalSourceCatalog.values(
                shape.identifier()
            );
            default -> List.of();
        };
    }

    boolean fits(FieldShape shape, CharSequence value, Language language) {
        List<LegalValue> values = this.values(shape);
        if (!values.isEmpty()) {
            return WordingCatalog.carried().find(values, value.toString()).isPresent();
        }
        return shape == LegalFieldShape.CASE_SIGNATURE ? this.signature(value) : shape.fits(value, language);
    }

    private boolean signature(CharSequence value) {
        boolean european = this.entry().type().filter(type -> type == LegalType.EU_RULING).isPresent();
        String issuer = this.entry().fields().getOrDefault(DocumentField.ISSUING_BODY, "");
        List<CourtRepertory> families = LegalSourceCatalog.repertories().stream()
            .filter(repertory -> repertory.legalOrder().equals(european ? "eu" : "polish"))
            .filter(repertory -> repertory.covers(issuer)).toList();
        return families.isEmpty()
            ? !european && BasicFieldShape.TEXT.fits(value, Language.POLISH)
            : families.stream().anyMatch(repertory -> repertory.pattern().matcher(value).matches());
    }

    private boolean applies(LegalRequirement requirement) {
        SourceFieldName field = WordingCatalog.carried().fieldIdentity(requirement.field());
        String value = this.entry().fields().getOrDefault(field, "");
        return this.entry().type().filter(type -> type.id().equals(requirement.type())).isPresent()
            && WordingCatalog.carried().find(List.of(requirement.value()), value).isPresent();
    }
}
