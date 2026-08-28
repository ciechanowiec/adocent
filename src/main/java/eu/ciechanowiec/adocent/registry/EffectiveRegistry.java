package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The set of rules available to one lint run.
 *
 * <p>The registry holds the eleven closed built-in groups exactly as the JAR carries them, plus what
 * the project repository contributes as custom rules. The third origin is answered elsewhere: a
 * LanguageTool rule is declared by the pinned engine rather than by adocent, and holding several
 * thousand of them here would make every configuration file start an engine to be read. A rule ID is
 * unique across all three origins, so one name never means two checks.
 *
 * @param catalog the built-in rules the JAR carries
 * @param open    the rule IDs the project repository contributes, each with its origin
 */
public record EffectiveRegistry(RuleCatalog catalog, List<RegisteredRule> open) {

    /**
     * Creates a registry over the built-in catalog and the rules the open groups contribute.
     *
     * @param catalog the built-in rules the JAR carries
     * @param open    the rule IDs the project repository contributes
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
            .map(rule -> new RegisteredRule(rule.id(), RuleOrigin.BUILT_IN, declared(rule)))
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

    /**
     * Says whether the registry knows a rule ID.
     *
     * @param identifier the rule ID to look for
     * @return the origin of the rule, or an empty result when no rule carries that ID
     */
    public Optional<RuleOrigin> originOf(RuleId identifier) {
        return this.rule(identifier).map(RegisteredRule::origin);
    }
}
