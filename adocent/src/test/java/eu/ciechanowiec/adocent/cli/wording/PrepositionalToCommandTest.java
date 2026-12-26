package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Synthetic noun complements and genuine infinitive errors through the public lint command.
 */
class PrepositionalToCommandTest {

    private static final String RULE = "LanguageTool.TO_NON_BASE";

    private static final String DOCUMENT = "sample.adoc";

    private static final int PROSE_LINE = 3;

    private static final String DEFINITIONS = """
        [[filing-assistant]]A _filing assistant_ sorts mail.

        [[service-requests,requests]]A _service request_ asks for help.

        [[guests,guests]]A _guest_ holds a ticket.

        [[action]]An _action_ changes a record.
        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A routing label is a short marker that the filing assistant adds to requests from regional offices.",
            "The clerk attaches labels to orders from returning customers.",
            "The policy applies to requests submitted before noon.",
            "The help desk responds to requests.",
            "Admission is limited to guests with reservations.",
            "The assistant adds to guests with reservations.",
            "Access is restricted to visits during office hours.",
            "The result amounts to reports from local offices.",
            "The result amounted to reports from local offices.",
            "The clerk gives labels to guests with reservations.",
            "The clerk gave labels to guests with reservations.",
            "The clerk is giving labels to guests with reservations.",
            "Admission is limited to _guests_ with reservations.",
            "Admission is limited to __guests__ with reservations.",
            "Admission is limited to *guests* with reservations.",
            "Admission is limited to https://example.org/visitors[guests] with reservations.",
            "Admission is limited to link:visitors.html[guests] with reservations.",
            "Admission is limited to xref:#guests[guests] with reservations.",
            "Admission is limited to xref:#guests[] with reservations.",
            "Admission is limited to <<guests,guests>> with reservations.",
            "The gates open. Admission is limited to guests with reservations.",
            "The gates open.\nAdmission is limited to guests with reservations.",
            "Admission is limited to\nguests with reservations.",
            "Admission is limited to guests. The clerk reviews the list."
        }
    )
    void acceptsNounComplements(String prose, @TempDir Path root) {
        assertEquals(List.of(), findings(prepared(root, prose)), prose);
    }

    @Test
    void acceptsTheMarkedRoutingDefinitionWithMatchingAnchors(@TempDir Path root) {
        String prose = "[[routing-label]]A _routing label_ is a short marker that the "
            + "xref:#filing-assistant[filing assistant] adds to xref:#service-requests[requests] "
            + "from regional offices.";
        assertEquals(List.of(), findings(prepared(root, prose)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The clerk needs to attaches a label.|attaches",
            "The assistant tries to processes the order.|processes",
            "The coordinator plans to reviews the request.|reviews",
            "The clerk needs to guests with reservations.|guests",
            "The clerk plans to guests with reservations.|guests",
            "The clerk is expected to guests with reservations.|guests",
            "The clerk needs to reports from local offices.|reports",
            "The assistant tries to works with customers.|works",
            "The coordinator plans to reviews before noon.|reviews",
            "The clerk tries to visits during office hours.|visits",
            "The clerk is limited to processes the order.|processes",
            "The clerk adds to processes the order.|processes",
            "The clerk gives labels to processes the order.|processes",
            "The clerk tried not to attaches a label.|attaches",
            "The clerk was asked to processed the order.|processed",
            "The clerk needs to _attaches_ a label.|attaches",
            "The assistant tries to https://example.org/action[processes] the order.|processes",
            "The coordinator plans to xref:#action[reviews] the request.|reviews",
            "Admission is limited to guests with reservations. The clerk needs to attaches a label.|attaches",
            "The clerk needs to attaches a label. Admission is limited to guests with reservations.|attaches"
        }
    )
    void preservesInfinitiveDiagnosticsAndSourceColumns(String prose, String marked, @TempDir Path root) {
        List<JsonNode> raised = findings(prepared(root, prose));
        assertEquals(1, raised.size(), prose);
        JsonNode finding = raised.getFirst();
        assertEquals(DOCUMENT, finding.get("path").asString());
        assertEquals(PROSE_LINE, finding.get("line").asInt());
        assertEquals(prose.indexOf(marked) + 1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
        assertTrue(finding.get("message").asString().contains("base form"));
    }

    @Test
    void preservesAnErrorInTheFollowingParagraph(@TempDir Path root) {
        String error = "The coordinator plans to xref:#action[reviews] the request.";
        CommandRun run = prepared(root, "Admission is limited to guests with reservations.\n\n" + error);
        List<JsonNode> raised = findings(run);
        assertEquals(1, raised.size());
        assertEquals(PROSE_LINE + 2, raised.getFirst().get("line").asInt());
        assertEquals(error.indexOf("reviews") + 1, raised.getFirst().get("column").asInt());
    }

    @Test
    void retainsTheCorrectionWithTheRuleExplicitlyEnabled(@TempDir Path root) {
        CommandRun run = prepared(
            root, "Admission is limited to guests with reservations. The clerk needs to attaches a label."
        );
        run.configured("rules:\n" + CommandRun.FRAGMENT_RULES + "  " + RULE + ": on\n");
        assertEquals(1, findings(run).size());
    }

    private static CommandRun prepared(Path root, String prose) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Synthetic Sample\n\n" + prose + "\n\n" + DEFINITIONS);
        return run;
    }

    private static List<JsonNode> findings(CommandRun run) {
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertTrue(
            outcome.code() == ExitCode.COMPLETED || outcome.code() == ExitCode.ERROR_FINDINGS,
            outcome.diagnostics()
        );
        return LintAnswer.parsed(outcome).valueStream()
            .filter(finding -> RULE.equals(finding.get("rule").asString())).toList();
    }
}
