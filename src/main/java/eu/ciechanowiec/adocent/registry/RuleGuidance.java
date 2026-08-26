package eu.ciechanowiec.adocent.registry;

import java.util.Optional;

/**
 * What the catalog says about one built-in rule beyond what the rule does.
 *
 * <p>The three pieces travel together because they answer one question between them: why the rule
 * exists. They are grouped rather than declared on the rule itself so that a rule states what it is
 * in its own components and what it is for in one.
 *
 * @param rationale      the reason the rule exists
 * @param reference      where the rule is written down, in the guideline or in the specification
 * @param failingExample a short piece of AsciiDoc the rule rejects
 */
public record RuleGuidance(
    Optional<String> rationale, Optional<String> reference, Optional<String> failingExample
) {
}
