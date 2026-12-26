package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * The default pipeline finishes a document that ends with an AsciiDoc table cell holding an include.
 *
 * <p>The renderer reads such an include inside the cell and, when it can't open the file, puts a
 * line of its own in place of the directive. That line is longer than the written one, so its extent
 * has to end with the written line, or it would run past the end of the document and fail the whole
 * run instead of reporting the unread include.
 */
class CellIncludeCommandTest {

    private static final String SEPARATOR = "|";

    @Test
    void reportsTheUnreadIncludeOfATableCellThatEndsTheDocument(@TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, "en");
        String name = ArchivedSourceProject.document("en");
        run.document(name, "include::../bibliography/entry.adoc[]\n\n|===\n|Plan\n\na|include::x[]\n|===\n");
        Outcome outcome = run.perform("lint", name, "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.output() + outcome.diagnostics());
        List<JsonNode> findings = LintAnswer.findings(outcome.output()).valueStream()
            .toList();
        assertEquals(
            List.of("Structure.HTMLFooter|bibliography/entry.adoc|63|1", "Markup.RenderDiagnostics|" + name + "|6|1"),
            findings.stream()
                .map(
                    row -> String.join(
                        SEPARATOR, row.get("rule").asString(), row.get("path").asString(), row.get("line").asString(),
                        row.get("column").asString()
                    )
                ).toList()
        );
        String message = findings.getLast().get("message").asString();
        assertTrue(
            message.startsWith("The renderer complained while reading the document: include file not found: ")
                && message.endsWith("/x"),
            message
        );
    }
}
