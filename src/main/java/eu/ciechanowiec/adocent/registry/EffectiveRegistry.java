package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.api.RuleId;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The set of rules available to one lint run.
 *
 * <p>The registry holds the eleven closed built-in groups exactly as the JAR carries them, plus
 * whatever the two open groups contribute: the rules of the pinned LanguageTool version and the
 * custom rules of the project repository. A rule ID is unique across all three origins, so one name
 * never means two checks.
 *
 * @param catalog the built-in rules the JAR carries
 * @param open    the rule IDs the two open groups contribute, each with its origin
 */
public record EffectiveRegistry(RuleCatalog catalog, List<RegisteredRule> open) {

    /**
     * Creates a registry over the built-in catalog and the rules the open groups contribute.
     *
     * @param catalog the built-in rules the JAR carries
     * @param open    the rule IDs the two open groups contribute
     */
    public EffectiveRegistry {
        open = List.copyOf(open);
    }

    /**
     * Creates a registry holding the built-in rules alone.
     *
     * @param catalog the built-in rules the JAR carries
     */
    public EffectiveRegistry(RuleCatalog catalog) {
        this(catalog, List.of());
    }

    @Override
    public List<RegisteredRule> open() {
        return List.copyOf(this.open);
    }

    /**
     * Gives every rule of the registry, ordered by rule ID.
     *
     * @return every registered rule, ordered by rule ID
     */
    public List<RegisteredRule> rules() {
        return Stream.concat(this.builtIn().stream(), this.open().stream())
            .sorted(Comparator.comparing(RegisteredRule::id))
            .toList();
    }

    private Collection<RegisteredRule> builtIn() {
        return this.catalog().rules().stream()
            .map(rule -> new RegisteredRule(rule.id(), RuleOrigin.BUILT_IN))
            .toList();
    }

    /**
     * Says whether the registry knows a rule ID.
     *
     * @param identifier the rule ID to look for
     * @return the origin of the rule, or an empty result when no rule carries that ID
     */
    public Optional<RuleOrigin> originOf(RuleId identifier) {
        return this.rules().stream()
            .filter(rule -> rule.id().equals(identifier))
            .map(RegisteredRule::origin)
            .findFirst();
    }
}
