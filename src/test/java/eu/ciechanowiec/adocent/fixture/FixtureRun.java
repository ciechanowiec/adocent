package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.SneakyThrows;

/**
 * One fixture document checked against the one rule the fixture is about.
 *
 * <p>Only that rule runs. A fixture is a small document written to exercise one check, so every
 * other rule would object to it for reasons the fixture is not about, and a corpus that had to
 * satisfy every rule at once could no longer isolate any of them. What does run around the rule is
 * everything that turns a finding into output: the document is parsed as a run parses it, and the
 * findings are written as the command writes them.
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
        return named(
            new FindingsJson(new FixtureCheck(configuration, rule).surviving(document)).text(), file
        );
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
}
