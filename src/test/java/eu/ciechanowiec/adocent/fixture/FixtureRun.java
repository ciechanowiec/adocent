package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleNames;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.lint.Suppressions;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import lombok.SneakyThrows;

/**
 * One fixture document checked against the one rule the fixture is about.
 *
 * <p>Only that rule runs. A fixture is a small document written to exercise one check, so every
 * other rule would object to it for reasons the fixture is not about, and a corpus that had to
 * satisfy all seventeen rules at once could no longer isolate any of them. What does run around the
 * rule is everything that turns a finding into output: the catalog decides the severity, the
 * directives of the document are applied, and the findings are written as the command writes them.
 *
 * @param workspace the directory the fixture is copied into and read as a project repository from
 */
record FixtureRun(Path workspace) {

    private static final String EMPTY = "{}";

    /**
     * Runs one rule over one fixture document.
     *
     * @param fixture the document to check
     * @param rule    the rule to run over it
     * @return the findings that survive suppression, written as the lint command writes them
     */
    @SneakyThrows
    String findings(Path fixture, RuleId rule) {
        Path file = this.workspace().resolve(fixture.getFileName().toString());
        Files.copy(fixture, file, StandardCopyOption.REPLACE_EXISTING);
        ProjectRepository repository = new ProjectRepository(this.workspace());
        Document document = new DocumentParse(
            repository, repository.required(file), Language.ENGLISH
        ).model();
        EffectiveConfiguration configuration = new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), document.language()
        );
        return named(new FindingsJson(surviving(document, configuration, rule)).text(), file);
    }

    /*
     * The workspace is a fresh directory of every run, so the absolute path a finding carries
     * cannot be written into a file that is compared against. The name of the fixture stands in
     * its place, which is the one part of the path a fixture can be sure of.
     */
    private static String named(String written, Path file) {
        return written.replace(
            file.toString().replace("\\", "\\\\"), file.getFileName().toString()
        );
    }

    private static List<RaisedFinding> surviving(
        Document document, EffectiveConfiguration configuration, RuleId rule
    ) {
        BuiltInRule declared = configuration.catalog().rule(rule).orElseThrow(
            () -> new IllegalStateException("The catalog carries no %s".formatted(rule))
        );
        List<RaisedFinding> raised = checked(configuration, rule).findings(document).stream()
            .map(finding -> new RaisedFinding(declared.id(), finding, declared.severity()))
            .toList();
        return new Suppressions(
            document.source(), new RuleNames(new EffectiveRegistry(new RuleCatalog()))
        ).surviving(raised).stream().sorted().toList();
    }

    private static BuiltInCheck checked(EffectiveConfiguration configuration, RuleId rule) {
        return new StructureChecks(configuration).all().stream()
            .filter(candidate -> candidate.id().equals(rule))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No check runs %s".formatted(rule)));
    }
}
