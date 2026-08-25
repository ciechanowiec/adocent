package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RegisteredRule;
import eu.ciechanowiec.adocent.registry.RuleOrigin;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/*
 * One rule of the effective registry, read the same way whatever its origin.
 *
 * A built-in rule and a custom rule declare themselves in different types, and the effective
 * registry output states both in one shape. Reading each origin into this shape once is what lets
 * the writing of a rule be written once, rather than once per origin with the field names repeated.
 */
record RuleShape(RegisteredRule registered, RuleFacts facts, RuleProse prose) {

    static RuleShape of(BuiltInRule rule) {
        return new RuleShape(
            new RegisteredRule(rule.id(), RuleOrigin.BUILT_IN),
            new RuleFacts(declared(rule), rule.severity(), rule.setting()),
            new RuleProse(
                Optional.of(rule.summary()), Optional.empty(), Optional.empty(), Optional.empty()
            )
        );
    }

    static RuleShape of(RuleDescriptor descriptor) {
        return new RuleShape(
            new RegisteredRule(descriptor.id(), RuleOrigin.PROJECT),
            new RuleFacts(descriptor.languages(), Severity.ERROR, Optional.empty()),
            new RuleProse(
                Optional.of(descriptor.summary()),
                Optional.of(descriptor.rationale()),
                Optional.empty(),
                Optional.of(descriptor.failingExample())
            )
        );
    }

    private static Set<Language> declared(BuiltInRule rule) {
        return Arrays.stream(Language.values())
            .filter(rule::appliesTo)
            .collect(Collectors.toUnmodifiableSet());
    }
}
