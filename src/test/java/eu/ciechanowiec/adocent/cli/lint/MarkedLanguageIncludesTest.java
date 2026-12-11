package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Original rule identities and physical locations survive included paragraph-language scopes.
 */
class MarkedLanguageIncludesTest {

    private static final String DOCUMENT = "notes.pl.adoc";

    private static final String ARTICLE = "LanguageTool.EN_A_VS_AN";

    private static final int ARTICLE_COLUMN = 18;

    @Test
    void retainsIncludedFileLocationsAndOriginalSuppressions(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String included = "examples/english.adoc";
        run.document(included, "[.lang-en]\nThe report lists a apple.\n");
        run.document(DOCUMENT, "= Test\n\ninclude::examples/english.adoc[]\n");
        JsonNode finding = MarkedLanguageCommandTest.findings(run, DOCUMENT).stream()
            .filter(found -> ARTICLE.equals(found.get("rule").asString()))
            .findFirst().orElseThrow();
        assertEquals(included, finding.get("path").asString());
        assertEquals(2, finding.get("line").asInt());
        assertEquals(ARTICLE_COLUMN, finding.get("column").asInt());
        run.document(
            included,
            "[.lang-en]\n// adocent-disable-next-line " + ARTICLE + "\nThe report lists a apple.\n"
        );
        assertEquals(List.of(), MarkedLanguageCommandTest.findings(run, DOCUMENT));
    }

    @Test
    void reportsRepeatedIncludesWithoutDuplicatingWordsOrDiagnosticPositions(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document("english.adoc", "[.lang-en]\nThe report lists a apple.\n");
        run.document(
            DOCUMENT, """
                = Test

                ====
                include::english.adoc[]
                ====

                ====
                include::english.adoc[]
                ====
                """
        );
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        JsonNode answer = new ObjectMapper().readTree(outcome.output());
        List<JsonNode> articles = answer.get("findings").valueStream()
            .filter(finding -> ARTICLE.equals(finding.get("rule").asString())).toList();
        assertEquals(1, articles.size(), articles.toString());
        assertEquals("english.adoc", articles.getFirst().get("path").asString());
        assertEquals(2, articles.getFirst().get("line").asInt());
        assertEquals(ARTICLE_COLUMN, articles.getFirst().get("column").asInt());
        assertEquals(10, answer.get("words").asInt());
        assertEquals(2, answer.get("sentences").asInt());
    }
}
