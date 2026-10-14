package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * The built-in rules of the registry, named the way the specification names them.
 *
 * <p>The readings of this package compare a written record against the registry, and each of them
 * asks the registry the same question: which rule IDs does it hold. Asking it in one place keeps a
 * reading about the record it is over rather than about the shape of the catalog.
 */
@UtilityClass
final class RegisteredRules {

    /**
     * Gives the ID of every built-in rule, written as one group and one name parted by a period.
     *
     * @return every rule ID the registry holds
     */
    static Set<String> names() {
        return new RuleCatalog().rules().stream()
            .map(BuiltInRule::id)
            .map(RuleId::toString)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gives the ID of every built-in rule of one group.
     *
     * @param group the rule group to name the rules of
     * @return the name of every rule the registry holds in that group
     */
    static Set<String> named(String group) {
        return new RuleCatalog().rules().stream()
            .map(BuiltInRule::id)
            .filter(rule -> group.equals(rule.group()))
            .map(RuleId::name)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gives the group of every built-in rule, named once each.
     *
     * @return every rule group the registry holds
     */
    static Set<String> groups() {
        return new RuleCatalog().rules().stream()
            .map(BuiltInRule::id)
            .map(RuleId::group)
            .collect(Collectors.toUnmodifiableSet());
    }
}
