package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The binary batch grammar refuses absent, malformed, truncated and unexpected object records.
 */
class GitBlobsTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "other blob 0\n\n", "object tree 0\n\n", "object blob 2\nx\n", "object blob 1\nx!",
            "object blob 0\n\nextra", "object blob -1\n", "object blob invalid\n", "object missing", ""
        }
    )
    @SneakyThrows
    void refusesIncompleteOrUnexpectedBlobEvidence(String output, @TempDir Path root) {
        Files.write(root.resolve("archive.bin"), new byte[0]);
        GitBlobs blobs = new GitBlobs(output.getBytes(StandardCharsets.US_ASCII));
        assertThrows(
            FailedRunException.class,
            () -> blobs.compared(new ProjectRepository(root), Map.of("archive.bin", "object"))
        );
    }
}
