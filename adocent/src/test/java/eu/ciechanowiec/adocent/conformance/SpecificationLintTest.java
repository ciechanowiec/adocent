package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The current build's lint command enforcing its own specification and writing guidelines.
 *
 * <p>The real repository configuration and document sources are copied into an isolated workspace.
 * The commands run the classes Maven just compiled, so no installed adocent supplies the verdict.
 * Any finding, including a warning, fails the build. Reports retain every finding for repair.
 */
class SpecificationLintTest {

    private static final String LINT = "lint";

    /*
     * The machine answer rather than the report, because what this reads is the shape of a finding
     * the specification fixes rather than the way a person is shown it.
     */
    private static final String JSON = "--json";

    private static final Path RECORDS = Path.of("target", "conformance");

    /*
     * Linting a whole repository document takes about a minute on an otherwise idle machine, which leaves
     * the project-wide ceiling no headroom once the machine does other work. The reading is about the
     * documents meeting their rules rather than about lint speed, so each document gets three minutes.
     */
    @ParameterizedTest
    @MethodSource("documents")
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    @SneakyThrows
    void lintsTheRepositoryDocumentWithoutAnyFinding(String document, @TempDir Path workspace) {
        Outcome completion = SpecificationRun.over(workspace).performed(LINT, document, JSON);
        assertTrue(completion.finished(), completion.written());
        Findings raised = new Findings(completion.output());
        assertTrue(raised.wellFormed(), completion.written());
        assertTrue(raised.located(), completion.output());
        Files.createDirectories(RECORDS);
        Files.writeString(
            RECORDS.resolve(document + "-findings.txt"),
            "Findings raised against %s: %d%n%s%n".formatted(
                document, raised.count(), raised.stated()
            )
        );
        assertEquals(ExitCode.COMPLETED, completion.code(), raised.stated());
        assertEquals(0, raised.count(), raised.stated());
    }

    private static Stream<String> documents() {
        return SpecificationRun.DOCUMENTS.stream();
    }
}
