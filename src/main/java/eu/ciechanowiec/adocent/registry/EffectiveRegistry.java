package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The set of rules available to one lint run.
 *
 * <p>The registry holds the eleven closed built-in groups exactly as the JAR carries them. The
 * LanguageTool group is answered elsewhere: a LanguageTool rule is declared by the pinned engine
 * rather than by adocent, and holding several thousand of them here would make every configuration
 * file start an engine to be read. A rule ID is unique across both, so one name never means two
 * checks.
 *
 * @param catalog the built-in rules the JAR carries
 */
public record EffectiveRegistry(RuleCatalog catalog) {

    /**
     * Gives every rule of the registry, ordered by rule ID.
     *
     * @return every registered rule, ordered by rule ID
     */
    public List<RegisteredRule> rules() {
        return this.catalog().rules().stream()
            .map(rule -> new RegisteredRule(rule.id(), RuleOrigin.BUILT_IN, declared(rule)))
            .sorted(Comparator.comparing(RegisteredRule::id))
            .toList();
    }

    private static Set<Language> declared(BuiltInRule rule) {
        return Arrays.stream(Language.values())
            .filter(rule::appliesTo)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Looks a rule up by its ID.
     *
     * @param identifier the rule ID to look for
     * @return the registered rule, or an empty result when no rule carries that ID
     */
    public Optional<RegisteredRule> rule(RuleId identifier) {
        return this.rules().stream()
            .filter(rule -> rule.id().equals(identifier))
            .findFirst();
    }
}
