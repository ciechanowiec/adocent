package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.registry.RuleSetting;
import java.util.Optional;

/*
 * What a rule fixes about itself, whatever a project repository configures.
 *
 * Which languages the rule declares is not here: that is part of the rule as the registry registers
 * it, and reading it from one place is what keeps the output and the configuration check answering
 * the same question about the same rule.
 */
record RuleFacts(Severity severity, Optional<RuleSetting> setting) {
}
