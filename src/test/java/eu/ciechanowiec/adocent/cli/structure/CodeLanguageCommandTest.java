package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.config.BuiltInDefaults;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default lint reads source languages under the Rouge highlighter the required header selects.
 *
 * <p>No project can select another highlighter: a configured header that names one is refused, and
 * a document that names one after its header receives a finding. The language assessment of the
 * CodeRay adapter therefore never runs in lint, and its parse-level tests cover it alone.
 */
class CodeLanguageCommandTest {

    private static final String ENGLISH = "en";

    private static final String CODERAY = ":source-highlighter: coderay";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void refusesAConfigurationThatSelectsCodeRay(String language) {
        CommandRun run = SentenceProject.prepared(this.root, language, code("python"));
        String header = new BuiltInDefaults().fragment("header").orElseThrow()
            .replace(":source-highlighter: rouge", CODERAY);
        run.configured("document:\n  header: |-\n" + header.indent(4) + "rules: {}\n");
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(language), "--json");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertTrue(
            outcome.diagnostics().contains("`:source-highlighter: rouge` in place of `" + CODERAY + "`"),
            outcome.diagnostics()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    void reportsADocumentThatSelectsCodeRayAfterItsHeader(String language) {
        CommandRun run = SentenceProject.prepared(
            this.root, language, CODERAY + "\n\n" + code("python")
        );
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(List.of("Structure.DocumentHeader"), rules(findings));
        assertEquals(
            WordingCatalog.carried().formatted(
                StructureMessage.HEADER_REDECLARED, "pl".equals(language) ? Language.POLISH : Language.ENGLISH,
                "source-highlighter"
            ),
            findings.getFirst().get("message").asString()
        );
    }

    @Test
    void retainsActualAliasesAndTextDeclarationsWithoutClaimingCodeValidity() {
        String body = Stream.of("java", "Java", "js", "c++", "text", "plain", "plaintext")
            .map(CodeLanguageCommandTest::code).collect(Collectors.joining("\n\n"));
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, body);
        List<NativeBlock> blocks = this.blocks();
        assertEquals(7, blocks.size());
        assertTrue(blocks.stream().allMatch(block -> block.origin().language().equals(Optional.empty())));
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @Test
    void refusesAnAuthoredLanguageSupportAttribute() {
        String body = code("notalanguage").replace("notalanguage]", "notalanguage,adocent-language-support=true]");
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, body);
        assertEquals(Optional.empty(), this.blocks().getFirst().origin().language());
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(ENGLISH), "--json");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains("adocent-language-support"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("is no suppression"), outcome.diagnostics());
    }

    private List<NativeBlock> blocks() {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(ENGLISH))),
            Language.ENGLISH
        ).parsed().facts().blocks();
    }

    private static String code(String tag) {
        return "[source," + tag + "]\n----\nprint(1)\n----";
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }
}
