package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every rule of the Polish group.
 *
 * <p>The group is closed: the rules named here are the Polish rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. No Polish rule
 * reads a numeric setting, so none of them is given the configuration to read one from. The
 * vocabulary is given to the group whole, because a rule reading it reads the terms of the document
 * rather than a value the configuration resolved.
 *
 * @param vocabulary          the vocabulary the document declares its own terms in
 * @param expandInEachSection whether act introductions repeat in each section
 */
public record PolishChecks(Vocabulary vocabulary, boolean expandInEachSection) {

    private static final String GROUP = "Polish";

    /**
     * Uses the document-wide act introduction policy.
     *
     * @param vocabulary the project vocabulary
     */
    public PolishChecks(Vocabulary vocabulary) {
        this(vocabulary, false);
    }

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new HeadingSentenceCase(this.vocabulary()),
            new InterrogativeHeadings(),
            new BadWords(),
            new Substitutions(),
            new ConsistentSpelling(this.vocabulary()),
            new SubjectVerbAgreement(),
            new OpeningPhraseComma(),
            new OrdinalPeriod(),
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

    /**
     * Names one rule of the Polish group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
