package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Polish legal notation and source-writing conventions within the existing rule group.
 *
 * @param vocabulary          the project's exact names
 * @param expandInEachSection whether act introductions repeat in each section
 */
record LegalChecks(Vocabulary vocabulary, boolean expandInEachSection) {

    List<BuiltInCheck> all() {
        return List.of(
            new LegalUnitReference(),
            new ActAbbreviation(this.expandInEachSection()),
            new ActTypeCase(),
            new CaseCitation(),
            new CompanyFormAbbreviation(),
            new LegalLatin(this.vocabulary()),
            new DefinitionForm(),
            new PromulgationReference(),
            new MarginalNumber(),
            new CurrencyCode(),
            new DateLeadIn()
        );
    }
}
