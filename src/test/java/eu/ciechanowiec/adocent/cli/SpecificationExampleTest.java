package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/*
 * The worked example of the specification, compiled and run as the custom rule it claims to be. The
 * example is read out of the specification itself, so a change there that the API no longer supports
 * fails here rather than being noticed by a reader.
 */
class SpecificationExampleTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String DECLARATION = "public final class PartyNaming implements Rule {";

    private static final String DELIMITER = "----";

    private static final String PROSE = """
        = Title

        The delivery is accepted once the client signs it.
        """;

    @Test
    void runsTheWorkedExampleOfTheSpecificationAsACustomRule(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT, PROSE);
        run.rule("PartyNaming", specified());
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        JsonNode finding = LintCommandTest.parsed(outcome).get(0);
        assertEquals("Project.PartyNaming", finding.get("rule").asString());
        assertEquals("Write 'the customer'.", finding.get("message").asString());
    }

    @Test
    void carriesTheWorkedExampleOfTheSpecificationInTheJar() {
        assertEquals(
            specified(), new CarriedResource("/rule/custom-rule-example.txt").text().strip()
        );
    }

    @Test
    void writesTheWorkedExampleOfTheSpecificationAsPartOfTheApi(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform("rule", "api");
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains(specified()), outcome.output());
    }

    @SneakyThrows
    private static String specified() {
        List<String> lines = Files.readAllLines(Path.of(DOCUMENT));
        int declaration = lines.indexOf(DECLARATION);
        int opening = lines.subList(0, declaration).lastIndexOf(DELIMITER);
        int closing = lines.subList(opening + 1, lines.size()).indexOf(DELIMITER) + opening + 1;
        return String.join("\n", lines.subList(opening + 1, closing)).strip();
    }
}
