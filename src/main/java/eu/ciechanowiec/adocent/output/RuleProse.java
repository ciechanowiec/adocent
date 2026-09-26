package eu.ciechanowiec.adocent.output;

import java.util.Optional;

/*
 * The four pieces of prose a rule can carry in the effective registry output.
 *
 * Each is optional because the origins differ in what they state: a LanguageTool rule declares a
 * summary, may name a reference and names no rationale or failing example, while a built-in rule
 * states what the JAR carries about it. An unavailable piece is written as null rather than left out,
 * so every rule is read the same way whatever it happens to declare.
 */
record RuleProse(
    Optional<String> summary,
    Optional<String> rationale,
    Optional<String> reference,
    Optional<String> failingExample
) {
}
