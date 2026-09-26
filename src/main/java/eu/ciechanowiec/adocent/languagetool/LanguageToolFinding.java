package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;

/**
 * One finding a LanguageTool rule raised, together with the rule that raised it.
 *
 * <p>The rule ID is carried beside the finding rather than inside it, because a finding names only
 * where and what for every origin adocent has. The identity of the rule is filled in by whoever ran
 * it, and that is here.
 *
 * @param rule    the rule ID the finding was raised under
 * @param finding what that rule objected to, and where
 */
public record LanguageToolFinding(RuleId rule, Finding finding) {
}
