package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The state one rule carries where the configuration file names neither it nor its category.
 *
 * <p>Nearly every rule is on, because the rule set nobody has been asked to think about is the one
 * the specification ships. What the specification leaves off is a LanguageTool rule of one of two
 * kinds.
 *
 * <p>The first contradicts a built-in rule. LanguageTool writes the two sides of a house-style
 * choice as a pair of rules and leaves the choosing to whoever runs it, so turning on the side the
 * built-in rules argue against would object to the very writing another rule of the same shipped set
 * requires, and no document could pass both.
 *
 * <p>The second objects to sound documentation more often than it finds a defect in one. Such a rule
 * reads a term the document defines as the dictionary word that term is spelled like, or reads a
 * sentence of some length as the shorter sentence it opens with, and what it asks for in answer
 * costs a reader more than what it objects to.
 *
 * <p>A rule of either kind stays recognized for configuration, so a project
 * wanting the rule may turn it on, and a project holding the opposite house style may turn a rule of
 * the first kind on and the built-in rule it argues with off.
 *
 * @param identifier the rule to give the state of
 */
record DefaultRuleState(RuleId identifier) {

    private static final Set<String> DISABLED = new CarriedJson("languagetool-policy").parsed()
        .get("disabledByDefault").valueStream().map(entry -> entry.get("id").asString())
        .collect(Collectors.toUnmodifiableSet());

    private static final String LANGUAGE_TOOL = "LanguageTool";

    /**
     * Says whether the rule runs against a document the configuration file says nothing about.
     *
     * @return whether the rule is on
     */
    boolean on() {
        return !LANGUAGE_TOOL.equals(this.identifier().group()) || shipped(this.identifier().name());
    }

    private static boolean shipped(String name) {
        return !DISABLED.contains(name);
    }
}
