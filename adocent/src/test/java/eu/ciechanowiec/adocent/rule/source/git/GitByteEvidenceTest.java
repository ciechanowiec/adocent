package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Worktree caches and Git conversions cannot establish equality with raw committed bytes.
 */
class GitByteEvidenceTest {

    private static final int HASH_LENGTH = 40;

    private static final String FILE = "archive.bin";

    @ParameterizedTest
    @ValueSource(strings = {"--assume-unchanged", "--skip-worktree"})
    @SneakyThrows
    void readsBytesDespiteCleanIndexFlagsSizeAndMtime(String flag, @TempDir Path root) {
        GitStateTest.committed(root, List.of(FILE));
        new GitCommand(root).said("update-index", flag, "--", FILE);
        Path file = root.resolve(FILE);
        FileTime modified = Files.getLastModifiedTime(file);
        long size = Files.size(file);
        Files.writeString(file, "changed\n");
        Files.setLastModifiedTime(file, modified);
        assertEquals(size, Files.size(file));
        assertEquals(modified, Files.getLastModifiedTime(file));
        assertEquals("", status(root));
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(), git.pinned(List.of(FILE)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @SneakyThrows
    void comparesBinaryAndEmptyBlobsWithoutDecoding(boolean empty, @TempDir Path root) {
        GitStateTest.committed(root, List.of(FILE));
        byte[] bytes = empty ? new byte[0] : new byte[] {0, -1, -2, 1, 0};
        Files.write(root.resolve(FILE), bytes);
        GitCommand command = new GitCommand(root);
        command.said("add", ".");
        command.said("commit", "-q", "-m", "Record binary archive");
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(FILE), git.pinned(List.of(FILE)));
        Files.write(root.resolve(FILE), new byte[] {0, -2, -1, 1, 0});
        assertEquals(Set.of(), git.pinned(List.of(FILE)));
    }

    @Test
    @SneakyThrows
    void rejectsStatusCleanLineEndingConversion(@TempDir Path root) {
        GitStateTest.committed(root, List.of(FILE));
        Files.writeString(root.resolve(".gitattributes"), FILE + " text eol=crlf\n");
        Files.writeString(root.resolve(FILE), "written\r\n");
        GitCommand command = new GitCommand(root);
        command.said("add", ".");
        command.said("commit", "-q", "-m", "Record normalized line endings");
        assertEquals("", status(root));
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(), git.pinned(List.of(FILE)));
        assertEquals(new GitFileState(GitBytes.LINE_ENDINGS, false), git.assessed(List.of(FILE)).get(FILE));
        Files.writeString(root.resolve(FILE), "written\n");
        assertEquals(Set.of(FILE), git.pinned(List.of(FILE)));
    }

    @Test
    @SneakyThrows
    void comparesStoredFilterOutputWithoutRunningTheFilter(@TempDir Path root) {
        GitStateTest.committed(root, List.of(FILE));
        Files.writeString(root.resolve(".gitattributes"), FILE + " filter=archive\n");
        GitCommand command = new GitCommand(root);
        command.said("config", "filter.archive.clean", "tr a-z A-Z");
        command.said("add", "--renormalize", FILE);
        command.said("add", ".");
        command.said("commit", "-q", "-m", "Record filtered archive");
        assertEquals("", status(root));
        command.said("config", "filter.archive.clean", "false");
        command.said("config", "filter.archive.required", "true");
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(), git.pinned(List.of(FILE)));
        Files.writeString(root.resolve(FILE), "WRITTEN\n");
        assertEquals(Set.of(FILE), git.pinned(List.of(FILE)));
    }

    @Test
    @SneakyThrows
    void failsForACorruptObjectInsteadOfCallingItAbsent(@TempDir Path root) {
        GitState git = GitStateTest.committed(root, List.of(FILE));
        String object = output(root, "rev-parse", "HEAD:" + FILE).strip();
        Path loose = root.resolve(".git/objects").resolve(object.substring(0, 2)).resolve(object.substring(2));
        Files.delete(loose);
        assertThrows(FailedRunException.class, () -> git.pinned(List.of(FILE)));
    }

    @Test
    @SneakyThrows
    void failsForABrokenHeadInsteadOfCallingItUnborn(@TempDir Path root) {
        GitStateTest.committed(root, List.of(FILE));
        Files.writeString(root.resolve(".git/refs/heads/main"), "f".repeat(HASH_LENGTH) + "\n");
        assertThrows(FailedRunException.class, () -> new GitState(new ProjectRepository(root)));
    }

    @Test
    void rejectsStagedModeChanges(@TempDir Path root) {
        GitState git = GitStateTest.committed(root, List.of(FILE));
        new GitCommand(root).said("update-index", "--chmod=+x", "--", FILE);
        assertEquals(Set.of(), git.pinned(List.of(FILE)));
    }

    @Test
    @SneakyThrows
    void failsWhenTheIndexCannotBeRead(@TempDir Path root) {
        GitState git = GitStateTest.committed(root, List.of(FILE));
        Files.writeString(root.resolve(".git/index"), "invalid index");
        FailedRunException failure = assertThrows(FailedRunException.class, () -> git.pinned(List.of(FILE)));
        assertTrue(String.valueOf(failure.getMessage()).contains(".git/index"));
    }

    @Test
    @SneakyThrows
    void preservesGitFailureWhenItsDiagnosticContainsInvalidTextBytes(@TempDir Path root) {
        new GitCommand(root).said("init", "-q");
        ByteArrayOutputStream configuration = new ByteArrayOutputStream();
        configuration.writeBytes("[core]\n repositoryformatversion = invalid".getBytes(StandardCharsets.UTF_8));
        configuration.writeBytes(new byte[] {-1, '\n'});
        Files.write(root.resolve(".git/config"), configuration.toByteArray());
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new GitState(new ProjectRepository(root))
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("exit 128"));
        assertTrue(diagnostic.contains(StandardCharsets.UTF_8.newDecoder().replacement()));
    }

    @Test
    @SneakyThrows
    void resolvesOriginalObjectsDespiteReplacementReferences(@TempDir Path root) {
        GitState original = GitStateTest.committed(root, List.of(FILE));
        String replacement = replacement(root);
        GitCommand command = new GitCommand(root);
        command.said("reset", "--hard", original.commit().orElseThrow());
        command.said("replace", original.commit().orElseThrow(), replacement);
        GitState assessed = new GitState(new ProjectRepository(root));
        assertEquals(original.commit(), assessed.commit());
        assertEquals(Set.of(FILE), assessed.pinned(List.of(FILE)));
    }

    @SneakyThrows
    private static String replacement(Path root) {
        Files.writeString(root.resolve(FILE), "replacement bytes");
        GitCommand command = new GitCommand(root);
        command.said("add", ".");
        command.said("commit", "-q", "-m", "Record replacement commit");
        return output(root, "rev-parse", "HEAD").strip();
    }

    private static String status(Path root) {
        return output(root, "status", "--porcelain");
    }

    @SneakyThrows
    private static String output(Path root, String... arguments) {
        List<String> command = Stream.concat(
            Stream.of("git", "-C", root.toString()), Stream.of(arguments)
        ).toList();
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] bytes = process.getInputStream().readAllBytes();
        assertEquals(0, process.waitFor());
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
