package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.lint.BuiltInChecks;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.lint.Suppressions;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;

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
 * @param repository    the project repository the rule reaches the files of the project through
 * @param rule          the rule the fixture is about
 * @param vocabulary    the vocabulary the fixture document declares its own terms in
 */
record FixtureCheck(
    EffectiveConfiguration configuration,
    ProjectRepository repository,
    RuleId rule,
    Vocabulary vocabulary
) {

    private static final String LANGUAGE_TOOL = "LanguageTool";

    /**
     * Runs the rule over one document.
     *
     * @param document the document to check
     * @return the findings that survive suppression, in the order a report writes them
     */
    List<RaisedFinding> surviving(ParsedDocument document) {
        if (LANGUAGE_TOOL.equals(this.rule().group())) {
            return this.grammar(document);
        }
        BuiltInRule declared = this.configuration().catalog().rule(this.rule()).orElseThrow(
            () -> new IllegalStateException("The catalog carries no %s".formatted(this.rule()))
        );
        return Optional.of(declared)
            .filter(applicable -> applicable.appliesTo(document.document().language()))
            .map(applicable -> this.surviving(applicable, document))
            .orElseGet(List::of);
    }

    private List<RaisedFinding> surviving(BuiltInRule declared, ParsedDocument document) {
        List<RaisedFinding> raised = this.checked().findings(document).stream()
            .map(finding -> new RaisedFinding(declared.id(), finding, declared.severity()))
            .toList();
        return this.suppressed(raised, document);
    }

    private List<RaisedFinding> grammar(ParsedDocument document) {
        RuleSelection selection = RuleSelection.of(this.configuration());
        List<RaisedFinding> raised = new LanguageToolCheck(document, this.vocabulary()).raised().stream()
            .filter(finding -> finding.rule().equals(this.rule()) && selection.contains(finding.rule()))
            .map(finding -> new RaisedFinding(finding.rule(), finding.finding(), Severity.ERROR)).toList();
        return this.suppressed(raised, document);
    }

    private List<RaisedFinding> suppressed(List<RaisedFinding> raised, ParsedDocument document) {
        return new Suppressions(
            document.document().source(), new RuleNames(new EffectiveRegistry(new RuleCatalog()))
        ).surviving(raised).stream().sorted().toList();
    }

    private BuiltInCheck checked() {
        return new BuiltInChecks(this.configuration(), this.repository(), this.vocabulary())
            .all()
            .stream()
            .filter(candidate -> candidate.id().equals(this.rule()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No check runs %s".formatted(this.rule())));
    }
}
