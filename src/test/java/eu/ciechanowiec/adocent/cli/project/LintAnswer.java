package eu.ciechanowiec.adocent.cli.project;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import java.util.List;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The findings of a lint answer, which is where every reading of what a run raised starts.
 */
@UtilityClass
public final class LintAnswer {

    public static JsonNode parsed(Outcome outcome) {
        return findings(outcome.output());
    }

    public static JsonNode findings(String answer) {
        return new ObjectMapper().readTree(answer).required("findings");
    }

    /*
     * Lints the document of an archived-source project and holds the exit code to what the run found.
     */
    public static List<JsonNode> findings(CommandRun run, String language) {
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(language), "--json");
        List<JsonNode> findings = findings(outcome.output()).valueStream()
            .toList();
        assertEquals(
            findings.isEmpty() ? ExitCode.COMPLETED : ExitCode.ERROR_FINDINGS,
            outcome.code(), outcome.output() + outcome.diagnostics()
        );
        return findings;
    }
}
