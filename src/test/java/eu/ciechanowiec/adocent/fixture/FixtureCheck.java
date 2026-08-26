package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.lint.Suppressions;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.convention.ConventionChecks;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import eu.ciechanowiec.adocent.rule.terminology.TerminologyChecks;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The one rule a fixture is about, run over the fixture document.
 *
 * <p>The rule is looked up among every built-in check there is, so a fixture names a rule the way a
 * user names it and the lookup fails loudly when nothing runs it. What surrounds the rule is what
 * turns a finding into a reported one: the catalog decides the severity, and the directives written
 * in the document silence what they say they silence, and the declared languages of the rule decide
 * whether it runs at all. Gating on the language here is what lets a fixture prove that a rule
 * stands down against a document it does not apply to.
 *
 * @param configuration the effective configuration the rule reads its settings from
 * @param rule          the rule the fixture is about
 */
record FixtureCheck(EffectiveConfiguration configuration, RuleId rule) {

    private static final String EMPTY = "{}";

    /**
     * Runs the rule over one document.
     *
     * @param document the document to check
     * @return the findings that survive suppression, in the order a report writes them
     */
    List<RaisedFinding> surviving(Document document) {
        BuiltInRule declared = this.configuration().catalog().rule(this.rule()).orElseThrow(
            () -> new IllegalStateException("The catalog carries no %s".formatted(this.rule()))
        );
        return Optional.of(declared)
            .filter(applicable -> applicable.appliesTo(document.language()))
            .map(applicable -> this.surviving(applicable, document))
            .orElseGet(List::of);
    }

    private List<RaisedFinding> surviving(BuiltInRule declared, Document document) {
        List<RaisedFinding> raised = this.checked().findings(document).stream()
            .map(finding -> new RaisedFinding(declared.id(), finding, declared.severity()))
            .toList();
        return new Suppressions(
            document.source(), new RuleNames(new EffectiveRegistry(new RuleCatalog()))
        ).surviving(raised).stream().sorted().toList();
    }

    /**
     * Gives the group of every rule a built-in check runs.
     *
     * <p>A group named here is a group the corpus owes fixtures for, which is what keeps a corpus
     * that lost the fixtures of a whole group from passing for a complete one. The group grows into
     * this set when its first check is written rather than when its first fixture is, so the two
     * cannot drift apart in either direction.
     *
     * @return the names of the groups, each named once
     */
    static Set<String> covered() {
        EffectiveConfiguration neutral = new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), Language.ENGLISH
        );
        return all(neutral)
            .map(check -> check.id().group())
            .collect(Collectors.toUnmodifiableSet());
    }

    private BuiltInCheck checked() {
        return all(this.configuration())
            .filter(candidate -> candidate.id().equals(this.rule()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No check runs %s".formatted(this.rule())));
    }

    private static Stream<BuiltInCheck> all(EffectiveConfiguration configuration) {
        return Stream.of(
            new StructureChecks(configuration).all(),
            new MarkupChecks().all(),
            new ProseChecks().all(),
            new TerminologyChecks().all(),
            new ConventionChecks().all()
        ).flatMap(List::stream);
    }
}
