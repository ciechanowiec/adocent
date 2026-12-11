package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Project-declared product names protect only complete occurrences of their required spelling.
 */
class DeclaredProductCommandTest {

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    private static final String DOCUMENT = "README.adoc";

    private static final String LIST = "Structure.GenuineList";

    private static final String ACRONYM = "Terminology.Acronyms";

    private static final String NAMES = "Azure App Service\nAzure Blob Storage\nVoice Access\nVoice Control\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". Azure App Service for the web pages,\n. Azure Blob Storage for the files.",
            ". Voice Access on Windows,\n. Voice Control on Mac."
        }
    )
    @SneakyThrows
    void preservesListNamesOnlyWhenTheProjectDeclaresThem(String items, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Title\n\nThe application uses the following services:\n\n" + items);
        assertEquals(2, findings(run, LIST).size());
        Files.writeString(root.resolve(VOCABULARY), NAMES);
        assertEquals(List.of(), findings(run, LIST));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Monthly Reports", "Voice access", "Voice", "Azure App"})
    @SneakyThrows
    void stillReportsAnOrdinaryOrUnmatchedOpening(String opening, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        Files.writeString(root.resolve(VOCABULARY), NAMES);
        run.document(DOCUMENT, "= Title\n\nThe list includes:\n\n. " + opening + ",\n. files.");
        List<JsonNode> found = findings(run, LIST);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().get("message").asString().contains("lowercase"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"POI", "Apache POIs", "apache POI", "Other POI"})
    @SneakyThrows
    void protectsTheCompleteLibraryNameWithoutExemptingItsAcronymElsewhere(String control, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        Files.writeString(root.resolve(VOCABULARY), "Apache POI\n");
        run.document(DOCUMENT, "= Title\n\nThe export uses the Apache POI library.");
        assertEquals(List.of(), findings(run, ACRONYM));
        run.document(DOCUMENT, "= Title\n\nThe export uses the " + control + " library.");
        assertEquals(1, findings(run, ACRONYM).size());
    }

    @Test
    void acceptsTheReportedPossessiveThroughTheCommand(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Title\n\nThe club puts its long list into the portal.");
        assertEquals(List.of(), findings(run, "LanguageTool.ITS_TO_IT_S"));
    }

    private static List<JsonNode> findings(CommandRun run, String rule) {
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertNotSame(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        return LintAnswer.findings(outcome.output()).valueStream()
            .filter(finding -> rule.equals(finding.get("rule").asString())).toList();
    }
}
