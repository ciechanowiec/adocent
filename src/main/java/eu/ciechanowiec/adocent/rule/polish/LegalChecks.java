package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * Polish legal notation and source-writing conventions within the existing rule group.
 *
 * @param vocabulary          the project's exact names
 * @param expandInEachSection whether act introductions repeat in each section
 */
record LegalChecks(Vocabulary vocabulary, boolean expandInEachSection) {

    List<BuiltInCheck> all() {
        return Stream.concat(this.references().stream(), this.prose().stream()).toList();
    }

    private List<BuiltInCheck> references() {
        return List.of(
            new LegalUnitReference(),
            new ActAbbreviation(this.expandInEachSection()),
            new ActTypeCase(),
            new CaseCitation(),
            new CompanyFormAbbreviation()
        );
    }

    private List<BuiltInCheck> prose() {
        return List.of(
            new LegalLatin(this.vocabulary()),
            new DefinitionForm(),
            new PromulgationReference(),
            new MarginalNumber(),
            new CurrencyCode(),
            new DateLeadIn()
        );
    }
}
