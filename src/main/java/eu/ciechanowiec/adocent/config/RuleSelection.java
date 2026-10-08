package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The distinct rule identities selected to check documents of one language.
 *
 * <p>Selection reads configuration and the normal engine policy without reading a document.
 * Execution and both command reports use this same set, including rules that find nothing.
 * The LanguageTool catalog reuses the engine already needed for this language. Selection never
 * asks for the other language.
 *
 * @param configuration the resolved settings for the document language
 * @param identifiers   the selected rule IDs, each counted once
 */
public record RuleSelection(EffectiveConfiguration configuration, Set<RuleId> identifiers) {

    private static final RuleId PLAIN_HYPHENS = RuleId.of("Markup", "NoDashes");

    private static final RuleId EN_DASHES = RuleId.of("LanguageTool", "HYPHEN_TO_EN");

    /**
     * Copies the identities so that execution and reporting retain the same selection.
     */
    public RuleSelection {
        identifiers = Set.copyOf(identifiers);
    }

    /**
     * Selects the available built-in and LanguageTool rules of one language.
     *
     * @param configuration the resolved settings for that language
     * @return the rules admitted by both configuration and the normal checking policy
     */
    public static RuleSelection of(EffectiveConfiguration configuration) {
        return new RuleSelection(
            configuration,
            Stream.concat(
                configuration.catalog().rules().stream()
                    .filter(rule -> rule.appliesTo(configuration.language()))
                    .map(BuiltInRule::id),
                new LanguageToolCatalog(configuration.language()).available().stream()
            ).filter(configuration::enabled)
                .filter(identifier -> compatible(configuration, identifier))
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    /*
     * Every HYPHEN_TO_EN pattern requests an en dash. The active plain-hyphen policy forbids that
     * replacement, irrespective of how the rule or its category was enabled. Applying this boundary
     * at selection keeps linting, availability and counts consistent, while a project that disables
     * NoDashes can still use the upstream typography rule. Shared engines retain their rule set.
     */
    private static boolean compatible(EffectiveConfiguration configuration, RuleId identifier) {
        return !EN_DASHES.equals(identifier) || !configuration.enabled(PLAIN_HYPHENS);
    }

    @Override
    public Set<RuleId> identifiers() {
        return Set.copyOf(this.identifiers);
    }

    /**
     * Says whether a rule was selected for the document language.
     *
     * @param identifier the rule ID to check
     * @return whether that rule is selected
     */
    public boolean contains(RuleId identifier) {
        return this.identifiers().contains(identifier);
    }
}
