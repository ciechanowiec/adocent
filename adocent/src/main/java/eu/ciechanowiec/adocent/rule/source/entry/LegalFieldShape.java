package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.LegalForm;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.stream.Stream;

/**
 * The syntax of fields whose accepted values are declared in the legal-source catalog.
 */
enum LegalFieldShape implements FieldShape {

    /**
     * A legal form scoped to the declared source type.
     */
    LEGAL_FORM,

    /**
     * The legal force status of an act, independent of draft standing.
     */
    ACT_STANDING,

    /**
     * The legal character of an act.
     */
    ACT_CHARACTER,

    /**
     * Judicial or administrative finality.
     */
    FINALITY,

    /**
     * One official journal address.
     */
    PROMULGATION,

    /**
     * Official journal addresses separated by semicolons.
     */
    PROMULGATION_LIST,

    /**
     * A Polish European Legislation Identifier.
     */
    ELI,

    /**
     * A CELEX identifier.
     */
    CELEX,

    /**
     * A European Case Law Identifier.
     */
    ECLI,

    /**
     * A court signature in its instrument-defined grammar.
     */
    CASE_SIGNATURE;

    @Override
    public boolean fits(CharSequence value, Language language) {
        return switch (this) {
            case LEGAL_FORM -> WordingCatalog.carried().find(
                LegalSourceCatalog.forms().stream().map(LegalForm::value).toList(), value.toString()
            ).isPresent();
            case ACT_STANDING, ACT_CHARACTER, FINALITY -> WordingCatalog.carried()
                .find(LegalSourceCatalog.values(this.identifier()), value.toString()).isPresent();
            case PROMULGATION -> LegalSourceCatalog.journals().stream().anyMatch(journal -> journal.accepts(value));
            case PROMULGATION_LIST -> Stream.of(value.toString().split(";", -1))
                .allMatch(address -> PROMULGATION.fits(address.strip(), language));
            case ELI, CELEX, ECLI -> LegalSourceCatalog.identifier(this.identifier()).matcher(value).matches();
            case CASE_SIGNATURE -> signature(value);
        };
    }

    private static boolean signature(CharSequence value) {
        return LegalSourceCatalog.repertories().stream()
            .anyMatch(repertory -> repertory.pattern().matcher(value).matches());
    }
}
