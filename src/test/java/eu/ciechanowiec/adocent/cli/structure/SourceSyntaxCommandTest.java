package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Complete normal verdicts reject only the mutated JSON or HTTP content and restore on repair.
 */
class SourceSyntaxCommandTest {

    private static final String ENGLISH = "en";

    private static final String POLISH = "pl";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String RULE = "Markup.SourceSyntax";

    private static final String HIGHLIGHTING = "Markup.SourceHighlighting";

    private static final String REQUEST = """
        POST /api/orders HTTP/1.1
        Host: shop.example.com
        Content-Type: application/json
        Authorization: Bearer eyJhbGciOi...
        """;

    private static final String BODY = "{\"customer_id\": \"C-4711\"}";

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("mutations")
    @SneakyThrows
    void rejectsOnlyTheMutatedContentAndRestoresTheCompleteDefaultVerdict(
        String language, String control, String mutation, SyntaxExpectation expected
    ) {
        CommandRun run = SentenceProject.prepared(this.root, language, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Path file = this.root.resolve(INCLUDED);
        String original = Files.readString(file);
        Files.writeString(file, original.replace(control, mutation));
        SentenceProject.configured(run, language, mutation);
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(expected.rules(), findings.stream().map(row -> row.get("rule").asString()).toList());
        JsonNode finding = findings.stream().filter(row -> RULE.equals(row.get("rule").asString())).findFirst()
            .orElseThrow();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            this.blocks(language).getFirst().span().startLine() + expected.offset(), finding.get("line").asInt()
        );
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertEquals(expected.message(), finding.get("message").asString());
        Files.writeString(file, original);
        SentenceProject.configured(run, language, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void leavesUnassessedDisplaysToTheHighlightingCheckInACompleteRun(String language) {
        String body = """
            [source,http]
            ----
            Authorization: Bearer abc
            ----

            [source,http]
            ----
            HTTP/2 200
            content-type: application/json

            {}
            ----

            [source,http]
            ----
            POST /a HTTP1.1
            Host: x
            ----

            [source,json]
            ----
            {"a": 1} // <1>
            ----
            <1> %s

            [source,jsonc]
            ----
            {"a": 1 /* c */}
            ----

            [source,json]
            ----
            {"a": 1, "a": 2}
            ----""".formatted(POLISH.equals(language) ? "Wartość." : "The value.");
        CommandRun run = SentenceProject.prepared(this.root, language, body);
        List<Block> blocks = this.blocks(language);
        assertEquals(6, blocks.size());
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(
            List.of(HIGHLIGHTING, HIGHLIGHTING, HIGHLIGHTING),
            findings.stream().map(row -> row.get("rule").asString()).toList()
        );
        assertEquals(
            blocks.subList(0, 3).stream().map(block -> block.span().startLine()).toList(),
            findings.stream().map(row -> row.get("line").asInt()).toList()
        );
    }

    @Test
    @SneakyThrows
    void placesTheFindingInASeparateIncludedCodeFileThroughMutationAndRestoration() {
        String include = "include::code.adoc[]";
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, include);
        Path code = this.root.resolve("bibliography/code.adoc");
        Files.writeString(code, "[source,json]\n----\n{\n\"a\": 1\n}\n----\n");
        SentenceProject.configured(run, ENGLISH, "[source,json]\n----\n{\n\"a\": 1\n}\n----");
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Files.writeString(code, "[source,json]\n----\n{\n\"a\": 1,\n}\n----\n");
        SentenceProject.configured(run, ENGLISH, "[source,json]\n----\n{\n\"a\": 1,\n}\n----");
        List<JsonNode> findings = LintAnswer.findings(run, ENGLISH);
        assertEquals(List.of(RULE), findings.stream().map(row -> row.get("rule").asString()).toList());
        assertEquals("bibliography/code.adoc", findings.getFirst().get("path").asString());
        assertEquals(5, findings.getFirst().get("line").asInt());
        Files.writeString(code, "[source,json]\n----\n{\n\"a\": 1\n}\n----\n");
        SentenceProject.configured(run, ENGLISH, "[source,json]\n----\n{\n\"a\": 1\n}\n----");
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    private List<Block> blocks(String language) {
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(language))),
            POLISH.equals(language) ? Language.POLISH : Language.ENGLISH
        ).model().body().blocks();
    }

    private static Stream<Arguments> mutations() {
        String json = "[source,json]\n----\n";
        String http = "[source,http]\n----\n";
        String end = "\n----";
        return Stream.of(ENGLISH, POLISH).flatMap(
            language -> Stream.of(
                Arguments.of(
                    language, json + "{\"a\": 1}" + end, json + "{\"a\": 1, ...}" + end,
                    new SyntaxExpectation(
                        POLISH.equals(language)
                            ? "Blok kodu oznaczony jako json nie jest poprawnym JSON-em (wiersz treści 1, kolumna 10)"
                            : "Source block declared as json is not valid JSON at content line 1, column 10",
                        0, List.of(HIGHLIGHTING, RULE)
                    )
                ),
                Arguments.of(
                    language, http + REQUEST + "Content-Length: 25\n\n" + BODY + end, http + REQUEST + "\n" + BODY
                        + end,
                    new SyntaxExpectation(
                        POLISH.equals(language)
                            ? "Blok kodu oznaczony jako http nie dzieli się na komunikaty HTTP/1.1 przy żadnym "
                                + "odczycie końców wierszy LF ani CRLF: treść po żądaniu bez Content-Length i bez "
                                + "Transfer-Encoding nie jest ani wierszem żądania, ani wierszem statusu"
                            : "Source block declared as http does not frame as HTTP/1.1 messages under any LF or CRLF "
                                + "reading: content after a request that declares neither Content-Length nor "
                                + "Transfer-Encoding is neither a request line nor a status line",
                        5, List.of(RULE)
                    )
                )
            )
        );
    }
}
