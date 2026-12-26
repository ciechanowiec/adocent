package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/*
 * A warning is reported and yet leaves the run successful. The severity of a finding and the code
 * the run ends with are decided in two different places, so a reading that proves the severity
 * proves nothing about the code, and the two are read here over one run of the real command.
 */
class WarningSeverityTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String PROSE = """
        = Title

        The difference held at p = 0.000 across the runs.
        """;

    @Test
    void endsTheRunWithoutFindingsWhenOnlyAWarningIsRaised(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT, PROSE);
        run.withoutFragmentRules();
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        JsonNode finding = LintAnswer.parsed(outcome).get(0);
        assertEquals(1, LintAnswer.parsed(outcome).size(), outcome.output());
        assertEquals("Convention.DecimalPlaces", finding.get("rule").asString());
        assertEquals("warning", finding.get("severity").asString());
        assertEquals(ExitCode.COMPLETED, outcome.code());
    }
}
