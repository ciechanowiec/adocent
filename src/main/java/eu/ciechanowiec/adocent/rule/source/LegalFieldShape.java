package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.LegalForm;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.stream.Stream;

/**
 * The syntax of fields whose accepted values are declared in the legal-source catalog.
 *
 * @param shape the legal field shape
 */
record LegalFieldShape(FieldShape shape) {

    boolean fits(CharSequence value, Language language) {
        return switch (this.shape()) {
            case LEGAL_FORM -> WordingCatalog.carried().find(
                LegalSourceCatalog.forms().stream().map(LegalForm::value).toList(), value.toString()
            ).isPresent();
            case ACT_STANDING, ACT_CHARACTER, FINALITY -> WordingCatalog.carried()
                .find(LegalSourceCatalog.values(this.shape().identifier()), value.toString()).isPresent();
            case PROMULGATION -> LegalSourceCatalog.journals().stream().anyMatch(journal -> journal.accepts(value));
            case PROMULGATION_LIST -> Stream.of(value.toString().split(";", -1))
                .allMatch(address -> FieldShape.PROMULGATION.fits(address.strip(), language));
            case ELI, CELEX, ECLI -> LegalSourceCatalog.identifier(this.shape().identifier()).matcher(value).matches();
            case CASE_SIGNATURE -> signature(value);
            default -> throw new IllegalArgumentException("Not a legal field shape: " + this.shape());
        };
    }

    private static boolean signature(CharSequence value) {
        return LegalSourceCatalog.identifier(FieldShape.CASE_SIGNATURE.identifier()).matcher(value).matches()
            || LegalSourceCatalog.repertories().stream()
                .anyMatch(repertory -> repertory.pattern().matcher(value).matches());
    }
}
