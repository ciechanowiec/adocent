package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Marked paragraphs retain authored punctuation and never restore displayed footnotes as prose.
 */
class MarkedLanguageCharactersTest {

    private static final String DOCUMENT = "notes.pl.adoc";

    private static final String SEMICOLONS = "Prose.Semicolons";

    private static final String PUNCTUATED = "The gate is open; the report is final.";

    private static final int PARAGRAPH_COLUMN = 17;

    private static final int NOTE_COLUMN = 38;

    private static final String LISTING = """
        . Przykład:
        +
        [source,asciidoc]
        ----
        Text.footnote:[First part; second part.]
        ----
        """;

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void keepsDisplayedFootnotesOutsideTheMarkedLanguagePass(int paragraphs, @TempDir Path root) {
        CommandRun run = prepared(root);
        run.document(DOCUMENT, document(paragraphs, "The gate is open."));
        assertEquals(List.of(), semicolons(run));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void reportsMarkedSemicolonsAtTheirOriginalSourcePositions(int paragraphs, @TempDir Path root) {
        CommandRun run = prepared(root);
        run.document(DOCUMENT, document(paragraphs, PUNCTUATED));
        List<JsonNode> found = semicolons(run);
        assertEquals(1, found.size());
        assertEquals(DOCUMENT, found.getFirst().get("path").asString());
        assertEquals(4, found.getFirst().get("line").asInt());
        assertEquals(PARAGRAPH_COLUMN, found.getFirst().get("column").asInt());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void retainsSuppressionsOnMarkedSemicolons(int paragraphs, @TempDir Path root) {
        CommandRun run = prepared(root);
        run.document(
            DOCUMENT, document(paragraphs, "// adocent-disable-next-line " + SEMICOLONS + "\n" + PUNCTUATED)
        );
        assertEquals(List.of(), semicolons(run));
    }

    @Test
    void retainsOrdinaryNotesInsideMarkedParagraphsAndProtectsTheirCode(@TempDir Path root) {
        CommandRun run = prepared(root);
        run.document(
            DOCUMENT, document(1, "The gate is open.footnote:[First part; `second; part`.]")
        );
        List<JsonNode> found = semicolons(run);
        assertEquals(1, found.size());
        assertEquals(4, found.getFirst().get("line").asInt());
        assertEquals(NOTE_COLUMN, found.getFirst().get("column").asInt());
    }

    private static CommandRun prepared(Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES
                + "languages:\n  pl:\n    rules:\n      " + SEMICOLONS + ": off\n"
        );
        return run;
    }

    private static String document(int paragraphs, String first) {
        return "= Test\n\n[.lang-en]\n" + first + "\n\n"
            + "[.lang-en]\nThe report is final.\n\n".repeat(paragraphs - 1) + LISTING;
    }

    private static List<JsonNode> semicolons(CommandRun run) {
        return MarkedLanguageCommandTest.findings(run, DOCUMENT).stream()
            .filter(finding -> SEMICOLONS.equals(finding.get("rule").asString())).toList();
    }
}
