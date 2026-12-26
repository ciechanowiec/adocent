package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import java.util.Optional;

/**
 * One rule of the eleven closed groups, as the specification fixes it.
 *
 * <p>Everything here is settled by the specification rather than by a project: which languages the
 * rule applies to, how much a finding weighs, and which setting the rule reads. A project repository
 * decides only whether the rule runs and what its setting holds.
 *
 * @param id        the rule ID
 * @param languages the declared applicability, one of {@code en}, {@code pl}, or {@code any}
 * @param severity  the severity every finding of the rule carries
 * @param summary   what the rule flags
 * @param setting   the setting the rule declares, absent for a rule that declares none
 * @param guidance  the reason the rule exists, where it is written down, and what it rejects
 */
public record BuiltInRule(
    RuleId id,
    String languages,
    Severity severity,
    String summary,
    Optional<RuleSetting> setting,
    RuleGuidance guidance
) {

    private static final String ANY = "any";

    /**
     * Says whether the rule can run against a document of one language.
     *
     * @param language the language of the document
     * @return whether the rule applies to that language
     */
    public boolean appliesTo(Language language) {
        return ANY.equals(this.languages) || language.label().equals(this.languages);
    }
}
