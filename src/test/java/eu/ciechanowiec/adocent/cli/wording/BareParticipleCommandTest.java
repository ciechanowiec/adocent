package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * The public command omits the bare-object false positive and retains a nearby real error at its source column.
 */
class BareParticipleCommandTest {

    private static final String DOCUMENT = "sample.adoc";

    private static final String RULE = "LanguageTool.NEEDS_FIXED";

    private static final String PROSE
        = "Save required _output_ with the sample files. The machine needs _fixed_.";

    private static final int PROSE_LINE = 3;

    @Test
    void reportsOnlyTheGenuineErrorWithItsOriginalSpan(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Synthetic Sample\n\n" + PROSE);
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
        List<JsonNode> found = StreamSupport.stream(LintAnswer.parsed(outcome).spliterator(), false)
            .filter(finding -> RULE.equals(finding.get("rule").asString())).toList();
        assertEquals(1, found.size());
        JsonNode finding = found.getFirst();
        assertEquals(DOCUMENT, finding.get("path").asString());
        assertEquals(PROSE_LINE, finding.get("line").asInt());
        assertEquals(PROSE.indexOf("fixed") + 1, finding.get("column").asInt());
    }
}
