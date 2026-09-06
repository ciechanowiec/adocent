package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every rule of the terminology group.
 *
 * <p>The group is closed: the rules named here are the terminology rules adocent has, and a run
 * reads a document with all of them or with the subset the configuration leaves enabled. No
 * terminology rule reads a numeric setting, so none of them is given the configuration to read one
 * from. The vocabulary is given to the group whole, because a rule reading it reads the terms of the
 * document rather than a value the configuration resolved.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record TerminologyChecks(Vocabulary vocabulary) {

    private static final String GROUP = "Terminology";

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new Abbreviations(),
            new Acronyms(this.vocabulary()),
            new WordList(),
            new Diacritical(),
            new DenizenLabels(),
            new AnimalLabels(),
            new GroupTerms(),
            new RasSyndrome()
        );
    }

    /**
     * Names one rule of the terminology group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
