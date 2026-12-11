package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import java.util.Map;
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

    private static final Map<RuleId, Set<RuleId>> INCOMPATIBLE = new CarriedJson("languagetool-policy").parsed()
        .get("unavailableWhileEnabled").valueStream().collect(
            Collectors.toUnmodifiableMap(
                entry -> RuleId.written(entry.get("rule").asString()).orElseThrow(),
                entry -> entry.get("ids").valueStream().map(id -> RuleId.of("LanguageTool", id.asString()))
                    .collect(Collectors.toUnmodifiableSet())
            )
        );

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
     * Catalog compatibility applies after explicit rule and category settings, so conflicting
     * recommendations never enter linting, availability or counts. Disabling the covering built-in
     * restores ordinary upstream selection. Shared engines retain their rule set.
     */
    private static boolean compatible(EffectiveConfiguration configuration, RuleId identifier) {
        return INCOMPATIBLE.entrySet().stream().noneMatch(
            entry -> entry.getValue().contains(identifier) && configuration.enabled(entry.getKey())
        );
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
