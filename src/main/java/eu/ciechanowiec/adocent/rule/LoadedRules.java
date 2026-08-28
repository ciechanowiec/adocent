package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RegisteredRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.registry.RuleOrigin;
import java.util.List;

/**
 * The custom rules of one project repository, as one run holds them.
 *
 * <p>The rules travel together because they were compiled and loaded together, and because what a
 * run does with them it does with all of them at once: it adds them to the effective registry beside
 * the rules the JAR carries.
 *
 * @param rules the custom rules, in the order the files were compiled
 */
public record LoadedRules(List<CustomRule> rules) {

    /**
     * Copies the rules so that a run holds the set it loaded.
     */
    public LoadedRules {
        rules = List.copyOf(rules);
    }

    @Override
    public List<CustomRule> rules() {
        return List.copyOf(this.rules);
    }

    /**
     * Adds the custom rules to the built-in catalog as the effective registry of a run.
     *
     * @param catalog the built-in rules the JAR carries
     * @return the registry holding the built-in rules and these custom rules
     */
    public EffectiveRegistry registry(RuleCatalog catalog) {
        return new EffectiveRegistry(
            catalog,
            this.rules().stream()
                .map(
                    rule -> new RegisteredRule(
                        rule.descriptor().id(), RuleOrigin.PROJECT, rule.descriptor().languages()
                    )
                )
                .toList()
        );
    }
}
