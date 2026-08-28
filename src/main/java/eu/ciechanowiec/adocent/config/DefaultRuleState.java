package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.api.RuleId;
import java.util.Set;

/**
 * The state one rule carries where the configuration file names neither it nor its category.
 *
 * <p>Nearly every rule is on, because the rule set nobody has been asked to think about is the one
 * the specification ships. What the specification leaves off is a LanguageTool rule that contradicts
 * a built-in rule. LanguageTool writes the two sides of a house-style choice as a pair of rules and
 * leaves the choosing to whoever runs it, so turning on the side the built-in rules argue against
 * would object to the very writing another rule of the same shipped set requires, and no document
 * could pass both.
 *
 * <p>Such a rule stays in the registry rather than being excluded from it, so a project that holds
 * the opposite house style may turn the rule on and the built-in rule it argues with off.
 *
 * @param identifier the rule to give the state of
 */
record DefaultRuleState(RuleId identifier) {

    /*
     * Prose.OxfordComma requires the serial comma and SERIAL_COMMA_OFF objects to it. The
     * counterpart of that rule, SERIAL_COMMA_ON, asks for what Prose.OxfordComma asks for and
     * contradicts nothing, so it belongs in neither this set nor the reasoning behind it.
     */
    private static final Set<String> CONTRADICTING = Set.of("SERIAL_COMMA_OFF");

    private static final String LANGUAGE_TOOL = "LanguageTool";

    /**
     * Says whether the rule runs against a document the configuration file says nothing about.
     *
     * @return whether the rule is on
     */
    boolean on() {
        return !LANGUAGE_TOOL.equals(this.identifier().group())
            || !CONTRADICTING.contains(this.identifier().name());
    }
}
