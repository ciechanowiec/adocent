package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.RuleId;
import org.languagetool.rules.Rule;

/**
 * One rule of the pinned LanguageTool version, as adocent names it.
 *
 * <p>The identity is LanguageTool's own: the rule ID is the upstream identifier under the
 * {@code LanguageTool} group, and the category is the category LanguageTool files the rule under
 * rather than one of the eleven built-in groups. Both are read off the engine so that a rule an
 * author names in a configuration file is the rule the engine will run.
 *
 * @param id       the rule ID, which is the upstream identifier under the LanguageTool group
 * @param category the LanguageTool category the rule belongs to
 * @param summary  what LanguageTool says the rule checks
 */
public record LanguageToolRule(RuleId id, String category, String summary) {

    private static final String GROUP = "LanguageTool";

    /**
     * Reads a rule of a started engine.
     *
     * @param declared the rule as LanguageTool declares it
     * @return the rule as adocent names it
     */
    public static LanguageToolRule of(Rule declared) {
        return new LanguageToolRule(
            RuleId.of(GROUP, declared.getId()),
            declared.getCategory().getId().toString(),
            declared.getDescription()
        );
    }

    /**
     * Gives the upstream identifier, which is the rule ID without the group.
     *
     * @return the identifier LanguageTool declares the rule under
     */
    public String upstreamId() {
        return this.id().name();
    }
}
