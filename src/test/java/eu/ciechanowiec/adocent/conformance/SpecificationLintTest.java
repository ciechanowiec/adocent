package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The lint command run over the specification of this project.
 *
 * <p>The reading is about the run rather than about the document. What it asks is that linting a
 * real document of real length reaches a verdict, writes one well-formed result, and locates every
 * finding well enough for an author to open it. What the specification is found to say is written
 * into the build directory for whoever reads the build, and decides nothing: a document is not
 * required to be free of findings for the command over it to be correct, and silencing a finding by
 * editing the document would prove the opposite of what this reads for.
 */
class SpecificationLintTest {

    private static final String LINT = "lint";

    /*
     * The machine answer rather than the report, because what this reads is the shape of a finding
     * the specification fixes rather than the way a person is shown it.
     */
    private static final String JSON = "--json";

    private static final Path RECORD
        = Path.of("target", "conformance", "specification-findings.txt");

    @Test
    @SneakyThrows
    void reachesAVerdictOverTheSpecificationAndWritesOneWellFormedResult(@TempDir Path workspace) {
        Completion completion = SpecificationRun.over(workspace)
            .performed(LINT, SpecificationRun.SPECIFICATION, JSON);
        assertTrue(completion.finished(), completion.written());
        Findings raised = new Findings(completion.output());
        assertTrue(raised.wellFormed(), completion.written());
        assertTrue(raised.located(), completion.output());
        Files.createDirectories(RECORD.getParent());
        Files.writeString(
            RECORD,
            "Findings raised against %s: %d%n%s%n".formatted(
                SpecificationRun.SPECIFICATION, raised.count(), raised.stated()
            )
        );
    }
}
