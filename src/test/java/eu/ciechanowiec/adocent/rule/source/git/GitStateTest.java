package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Real committed blobs, index changes and literal paths determine pinning independently of status.
 */
class GitStateTest {

    private static final String CLEAN = "sources/clean.txt";

    private static final String CHANGED = "sources/changed.txt";

    private static final String SPACED = "sources/zażółć name.txt";

    private static final String ABSENT = "sources/absent.txt";

    private static final String MOVED = "sources/moved.txt";

    private static final String WRITTEN = "written\n";

    private static final int MANY = 1200;

    @Test
    void tellsCommittedPathsFromUntrackedOnesInOneQuestion(@TempDir Path root) {
        GitState git = committed(root, List.of(CLEAN, CHANGED, SPACED));
        written(root.resolve(ABSENT));
        assertEquals(Set.of(CLEAN, CHANGED, SPACED), git.pinned(List.of(CLEAN, CHANGED, SPACED, ABSENT)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsChangedArchiveBytesWhetherStagedOrUnstaged(boolean staged, @TempDir Path root) {
        committed(root, List.of(CLEAN, CHANGED, SPACED));
        written(root.resolve(CHANGED));
        written(root.resolve(SPACED));
        if (staged) {
            staged(root);
        }
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(CLEAN), git.pinned(List.of(CLEAN, CHANGED, SPACED)));
    }

    @Test
    @SneakyThrows
    void rejectsStagedReplacementEvenWhenWorkingBytesMatchTheCommit(@TempDir Path root) {
        committed(root, List.of(CLEAN));
        written(root.resolve(CLEAN));
        staged(root);
        Files.writeString(root.resolve(CLEAN), WRITTEN);
        GitState git = new GitState(new ProjectRepository(root));
        assertEquals(Set.of(), git.pinned(List.of(CLEAN)));
    }

    /*
     * Git names a changed file from the top of its repository unless it is told otherwise, and a
     * project further down names its files from its own root.
     */
    @Test
    @SneakyThrows
    void rejectsStagedReplacementInAProjectBelowTheTop(@TempDir Path root) {
        Path project = root.resolve("docs");
        written(project.resolve(CHANGED));
        committed(root, List.of("docs/" + CLEAN));
        written(project.resolve(CHANGED));
        staged(root);
        Files.writeString(project.resolve(CHANGED), WRITTEN);
        GitState git = new GitState(new ProjectRepository(project));
        assertEquals(Set.of(CLEAN), git.pinned(List.of(CLEAN, CHANGED)));
    }

    @Test
    void rejectsBothPathsOfAStagedRename(@TempDir Path root) {
        GitState git = committed(root, List.of(CHANGED, CLEAN));
        new GitCommand(root).said("mv", "--", CHANGED, MOVED);
        assertEquals(Set.of(CLEAN), git.pinned(List.of(MOVED, CLEAN, CHANGED)));
    }

    @Test
    void asksAboutMorePathsThanOneGroupHoldsWithoutLosingAny(@TempDir Path root) {
        List<String> paths = IntStream.range(0, MANY).mapToObj("sources/%d.txt"::formatted).toList();
        GitState git = committed(root, List.of(paths.getFirst(), paths.getLast()));
        assertEquals(Set.of(paths.getFirst(), paths.getLast()), git.pinned(paths));
    }

    @Test
    void distinguishesAnUnbornRepositoryFromAGitFailure(@TempDir Path root) {
        assertThrows(FailedRunException.class, () -> new GitState(new ProjectRepository(root)));
        new GitCommand(root).said("init", "-q");
        GitState git = new GitState(new ProjectRepository(root));
        written(root.resolve(CLEAN));
        staged(root);
        assertTrue(git.commit().isEmpty());
        assertEquals(Set.of(), git.pinned(List.of(CLEAN)));
    }

    @Test
    void keepsTheResolvedCommitWhenHeadMoves(@TempDir Path root) {
        GitState original = committed(root, List.of(CLEAN));
        changedCommit(root);
        GitState latest = new GitState(new ProjectRepository(root));
        assertTrue(original.commit().isPresent());
        assertTrue(latest.commit().isPresent());
        assertNotEquals(original.commit(), latest.commit());
        assertEquals(Set.of(), original.pinned(List.of(CLEAN)));
        assertEquals(Set.of(CLEAN), latest.pinned(List.of(CLEAN)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sources/*.txt", "sources/[abc].txt", ":(glob)*", "sources/line\nname.txt"})
    void treatsPathspecCharactersAndNewlinesAsLiteralFilenameBytes(String name, @TempDir Path root) {
        GitState git = committed(root, List.of(CLEAN));
        written(root.resolve(name));
        assertEquals(Set.of(), git.pinned(List.of(name)));
        new GitCommand(root).said("--literal-pathspecs", "add", "--", name);
        new GitCommand(root).said("commit", "-q", "-m", "Record literal filename");
        assertEquals(Set.of(name), new GitState(new ProjectRepository(root)).pinned(List.of(name)));
    }

    private static void staged(Path root) {
        new GitCommand(root).said("add", ".");
    }

    private static void changedCommit(Path root) {
        written(root.resolve(CLEAN));
        staged(root);
        new GitCommand(root).said("commit", "-q", "-m", "Record changed archive");
    }

    static GitState committed(Path root, List<String> paths) {
        paths.forEach(path -> written(root.resolve(path)));
        GitCommand command = new GitCommand(root);
        command.said("init", "-q");
        command.said("add", ".");
        command.said("commit", "-q", "-m", "Record source bytes");
        return new GitState(new ProjectRepository(root));
    }

    @SneakyThrows
    private static void written(Path file) {
        Files.createDirectories(file.getParent());
        Files.writeString(file, WRITTEN, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
