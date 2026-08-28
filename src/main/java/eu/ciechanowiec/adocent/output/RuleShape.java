package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEntry;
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
            new RegisteredRule(rule.id(), RuleOrigin.BUILT_IN, declared(rule)),
            new RuleFacts(rule.severity(), rule.setting()),
            new RuleProse(
                Optional.of(rule.summary()),
                rule.guidance().rationale(),
                rule.guidance().reference(),
                rule.guidance().failingExample()
            )
        );
    }

    static RuleShape of(RuleDescriptor descriptor) {
        return new RuleShape(
            new RegisteredRule(descriptor.id(), RuleOrigin.PROJECT, descriptor.languages()),
            new RuleFacts(Severity.ERROR, Optional.empty()),
            new RuleProse(
                Optional.of(descriptor.summary()),
                Optional.of(descriptor.rationale()),
                Optional.empty(),
                Optional.of(descriptor.failingExample())
            )
        );
    }

    static RuleShape of(LanguageToolEntry entry) {
        return new RuleShape(
            new RegisteredRule(entry.rule().id(), RuleOrigin.LANGUAGE_TOOL, entry.languages()),
            new RuleFacts(Severity.ERROR, Optional.empty()),
            new RuleProse(
                Optional.of(entry.rule().summary()),
                Optional.empty(),
                entry.rule().reference(),
                Optional.empty()
            )
        );
    }

    private static Set<Language> declared(BuiltInRule rule) {
        return Arrays.stream(Language.values())
            .filter(rule::appliesTo)
            .collect(Collectors.toUnmodifiableSet());
    }
}
