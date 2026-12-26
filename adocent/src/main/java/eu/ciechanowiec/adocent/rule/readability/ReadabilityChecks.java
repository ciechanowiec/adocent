package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every rule of the readability group.
 *
 * <p>The group is closed: the rules named here are the readability rules adocent has, and a run reads
 * a document with all of them or with the subset the configuration leaves enabled. Every one of them
 * carries a cap, so every one of them is built with the effective configuration and reads the cap
 * from there rather than holding a figure of its own.
 *
 * @param configuration the effective configuration of the run, which carries the caps
 */
public record ReadabilityChecks(EffectiveConfiguration configuration) {

    private static final String GROUP = "Readability";

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new SentenceLength(this.configuration()),
            new ParagraphSentences(this.configuration()),
            new ParagraphLength(this.configuration()),
            new OpenerRuns(this.configuration()),
            new NominalizationDensity(this.configuration()),
            new ConcreteVocabulary(this.configuration()),
            new Index(this.configuration())
        );
    }

    /**
     * Names one rule of the readability group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
