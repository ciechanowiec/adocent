package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LanguageSupport;
import eu.ciechanowiec.adocent.facts.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.NativeBlock;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default lint reports selected-engine membership without trusting authored validation claims.
 */
class CodeLanguageCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ENGLISH = "en";

    private static final String UNKNOWN = "notalanguage";

    private static final String CODERAY = "coderay";

    private static final String RULE = "Markup.LanguageTaggedListing";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, "pl"})
    @SneakyThrows
    void rejectsTheUnsupportedMutationAndRestoresTheCompleteDefaultVerdict(String language) {
        String original = code("python");
        CommandRun run = this.prepared(language, original);
        assertEquals(
            Optional.of(new LanguageSupport("python", CODERAY, true)),
            this.blocks(language).getFirst().origin().language()
        );
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        Path file = this.root.resolve(INCLUDED);
        String control = Files.readString(file);
        String mutation = code(UNKNOWN);
        Files.writeString(file, control.replace(original, mutation));
        this.configured(run, language, mutation);
        NativeBlock block = this.blocks(language).getFirst();
        assertEquals(
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false)), block.origin().language()
        );
        List<JsonNode> findings = CitationFormCommandTest.findings(run, language);
        assertEquals(List.of(RULE), rules(findings));
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(block.block().span().startLine(), findings.getFirst().get("line").asInt());
        assertEquals(1, findings.getFirst().get("column").asInt());
        assertEquals("error", findings.getFirst().get("severity").asString());
        assertEquals(
            WordingCatalog.carried().formatted(
                MarkupBlockMessage.UNSUPPORTED_LANGUAGE, "pl".equals(language) ? Language.POLISH : Language.ENGLISH,
                "notalanguage", "coderay"
            ),
            findings.getFirst().get("message").asString()
        );
        Files.writeString(file, control);
        this.configured(run, language, original);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @Test
    void retainsActualAliasesAndTextDeclarationsWithoutClaimingCodeValidity() {
        String body = Stream.of("java", "Java", "js", "c++", "text", "plain", "plaintext")
            .map(CodeLanguageCommandTest::code).collect(Collectors.joining("\n\n"));
        CommandRun run = this.prepared(ENGLISH, body);
        assertEquals(7, this.blocks(ENGLISH).size());
        assertEquals(List.of(), CitationFormCommandTest.findings(run, ENGLISH));
    }

    @Test
    @SneakyThrows
    void retainsFreshLanguageFactsAndPhysicalOwnershipAtRepeatedIncludes() {
        String body = ":tag: python\n\ninclude::code.adoc[]\n\n:tag: notalanguage\n\ninclude::code.adoc[]";
        CommandRun run = this.prepared(ENGLISH, body);
        Files.writeString(this.root.resolve("bibliography/code.adoc"), code("{tag}") + "\n");
        String expanded = body.replace("include::code.adoc[]", code("{tag}"));
        this.configured(run, ENGLISH, expanded);
        List<NativeBlock> blocks = this.blocks(ENGLISH);
        assertEquals(2, blocks.size());
        assertEquals(
            Optional.of(new LanguageSupport("python", CODERAY, true)),
            blocks.getFirst().origin().language()
        );
        assertEquals(
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false)),
            blocks.getLast().origin().language()
        );
        List<JsonNode> findings = CitationFormCommandTest.findings(run, ENGLISH);
        assertEquals(List.of(RULE), rules(findings));
        assertEquals("bibliography/code.adoc", findings.getFirst().get("path").asString());
        assertEquals(3, findings.getFirst().get("line").asInt());
        assertEquals(1, findings.getFirst().get("column").asInt());
    }

    @Test
    void refusesAnAuthoredLanguageSupportAttribute() {
        String body = code(UNKNOWN).replace("notalanguage]", "notalanguage,adocent-language-support=true]");
        CommandRun run = this.prepared(ENGLISH, body);
        assertEquals(
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false)),
            this.blocks(ENGLISH).getFirst().origin().language()
        );
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(ENGLISH), "--json");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains("adocent-language-support"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("is no suppression"), outcome.diagnostics());
    }

    @SneakyThrows
    private CommandRun prepared(String language, String body) {
        CommandRun run = QualifierRetirementCommandTest.prepared(this.root, language, body);
        Path file = this.root.resolve(INCLUDED);
        String text = Files.readString(file);
        int end = text.indexOf("\n\n");
        Files.writeString(file, text.substring(0, end) + "\n:source-highlighter: coderay" + text.substring(end));
        this.configured(run, language, body);
        return run;
    }

    @SneakyThrows
    private void configured(CommandRun run, String language, String body) {
        String header = Files.readString(this.root.resolve(INCLUDED)).lines().skip(1).takeWhile(line -> !line.isBlank())
            .collect(Collectors.joining("\n"));
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        run.configured(
            "document:\n  header: |-\n" + header.indent(4) + "  about: |-\n"
                + (heading + "\n\n" + body).indent(4) + "rules: {}\n"
        );
    }

    private List<NativeBlock> blocks(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchiveIdentityCommandTest.document(language))),
            "pl".equals(language) ? Language.POLISH : Language.ENGLISH
        ).parsed().facts().blocks();
    }

    private static String code(String tag) {
        return "[source," + tag + "]\n----\nprint(1)\n----";
    }

    private static List<String> rules(List<JsonNode> findings) {
        return findings.stream().map(row -> row.get("rule").asString()).toList();
    }
}
