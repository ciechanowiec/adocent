package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;

/**
 * Whether a name written where a rule is expected names a rule at all.
 *
 * <p>A configuration entry and a suppression directive address a rule the same way, so both are
 * answered here. The two open groups answer differently from the closed ones: a custom rule is in the
 * effective registry by the time anything is read, while a LanguageTool rule is known to the pinned
 * engine rather than to the registry, and is asked of that instead.
 *
 * @param registry     the rules available to the run
 * @param languageTool what the pinned LanguageTool version declares
 */
public record RuleNames(EffectiveRegistry registry, LanguageToolRules languageTool) {

    private static final String UPSTREAM = "LanguageTool.";

    /**
     * Asks the pinned LanguageTool version of this release.
     *
     * @param registry the rules available to the run
     */
    public RuleNames(EffectiveRegistry registry) {
        this(registry, new EmbeddedLanguageToolRules());
    }

    /**
     * Says whether a written name names a rule of this run.
     *
     * @param written the name as it appears in a configuration file or a suppression directive
     * @return whether a rule carries that name
     */
    public boolean knows(String written) {
        if (written.startsWith(UPSTREAM)) {
            return this.languageTool().declares(written.substring(UPSTREAM.length()));
        }
        return RuleId.written(written).flatMap(this.registry()::originOf).isPresent();
    }
}
