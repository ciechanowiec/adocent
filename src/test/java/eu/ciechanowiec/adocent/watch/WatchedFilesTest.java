package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SeparatedRepositories;
import eu.ciechanowiec.adocent.preview.FileDigest;
import eu.ciechanowiec.adocent.preview.FileDigests;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WatchedFilesTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String PART = "part.adoc";

    private static final String TITLE = "= Title\n";

    private static final Duration LATER = Duration.ofMinutes(1);

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    private static final String HEAD = ".git/HEAD";

    private static final String BRANCH = ".git/refs/heads/main";

    private static final String ON_BRANCH = "ref: refs/heads/main\n";

    private static final String FIRST_COMMIT = "1111111111111111111111111111111111111111\n";

    private static final String SECOND_COMMIT = "2222222222222222222222222222222222222222\n";

    @Test
    @SneakyThrows
    void watchesTheDocumentAndTheFilesThatDecideHowItIsRendered(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        FileDigests states = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root)).current();
        assertEquals(List.of(CONFIGURATION, VOCABULARY, HEAD, DOCUMENT), List.copyOf(states.states().keySet()));
        assertEquals(FileDigest.ABSENT, states.states().get(CONFIGURATION));
    }

    @Test
    @SneakyThrows
    void readsAChangeOfTheBytesAsAnotherState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        Files.writeString(document, "= Title\n\nA new paragraph.\n");
        assertNotEquals(before, watched.current());
    }

    @ParameterizedTest
    @ValueSource(strings = {DOCUMENT, CONFIGURATION, VOCABULARY, "parts/chapter.adoc", "images/picture.png"})
    @SneakyThrows
    void readsChangedBytesWhenSizeAndModificationTimeStayTheSame(String path, @TempDir Path root) {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "before\n");
        FileTime modified = Files.getLastModifiedTime(file);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        watched.referencing(List.of(path));
        FileDigests before = watched.current();
        Files.writeString(file, "after!\n");
        Files.setLastModifiedTime(file, modified);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsADeletedFileAndItsRecreation(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        Files.delete(document);
        assertNotEquals(before, watched.current());
        assertEquals(FileDigest.ABSENT, watched.current().states().get(DOCUMENT));
        Files.writeString(document, TITLE);
        assertEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsAWriteOfTheSameBytesAsTheSameState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        Files.writeString(document, TITLE);
        Files.setLastModifiedTime(document, FileTime.from(Instant.now().plus(LATER)));
        assertEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsAReplacedFileAsAnotherState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        Path replacement = root.resolve("README.adoc.tmp");
        Files.writeString(replacement, "= Other\n");
        Files.move(replacement, document, StandardCopyOption.REPLACE_EXISTING);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void watchesEveryFileTheLatestRenderingRead(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        watched.referencing(List.of(DOCUMENT, "parts/chapter.adoc"));
        FileDigests before = watched.current();
        assertEquals(FileDigest.ABSENT, before.states().get("parts/chapter.adoc"));
        Files.createDirectories(root.resolve("parts"));
        Files.writeString(root.resolve("parts/chapter.adoc"), "A chapter.\n");
        FileDigests after = watched.current();
        assertNotEquals(before, after);
        assertNotEquals(FileDigest.ABSENT, after.states().get("parts/chapter.adoc"));
    }

    @Test
    @SneakyThrows
    void readsADirectoryStandingWhereAFileWasAsAbsent(@TempDir Path root) {
        Files.createDirectory(root.resolve(DOCUMENT));
        assertEquals(
            FileDigest.ABSENT, new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root)).current().states().get(
                DOCUMENT
            )
        );
    }

    @Test
    @SneakyThrows
    void readsANewCommitOfTheBranchAsAnotherState(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        written(root, HEAD, ON_BRANCH);
        written(root, BRANCH, FIRST_COMMIT);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        assertTrue(before.states().containsKey(BRANCH), before.toString());
        written(root, BRANCH, SECOND_COMMIT);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsTheFirstCommitOfABranchAsAnotherState(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        written(root, HEAD, ON_BRANCH);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        assertEquals(FileDigest.ABSENT, before.states().get(BRANCH));
        written(root, BRANCH, FIRST_COMMIT);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsAMovedDetachedHeadAsAnotherState(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        written(root, HEAD, FIRST_COMMIT);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests before = watched.current();
        assertEquals(List.of(CONFIGURATION, VOCABULARY, HEAD, DOCUMENT), List.copyOf(before.states().keySet()));
        written(root, HEAD, SECOND_COMMIT);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsNoBranchFileOutsideTheGitDirectory(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        written(root, HEAD, "ref: refs/heads/../../../README.adoc\n");
        FileDigests states = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root)).current();
        assertEquals(List.of(CONFIGURATION, VOCABULARY, HEAD, DOCUMENT), List.copyOf(states.states().keySet()));
    }

    /*
     * A linked worktree keeps its HEAD file and its branch outside the repository, where the reading
     * of the .git directory at the root found neither, so a commit there left the marks as they were.
     */
    @Test
    @SneakyThrows
    void readsANewCommitOfALinkedWorktreeAsAnotherState(@TempDir Path workspace) {
        Path linked = SeparatedRepositories.worktree(workspace);
        GitDirectories git = GitDirectories.of(new ProjectRepository(linked), IsolatedAccount.configured().git());
        WatchedFiles watched = new WatchedFiles(linked, DOCUMENT, git);
        FileDigests before = watched.current();
        assertTrue(before.states().containsKey(git.git().resolve("HEAD").toString()), before.toString());
        assertTrue(before.states().containsKey(git.common().resolve("refs/heads/draft").toString()), before.toString());
        SeparatedRepositories.commitAll(linked, "Draft the next chapter");
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void sharesWithTheOtherSideOnlyTheFilesInsideTheRepository(@TempDir Path workspace) {
        Path linked = SeparatedRepositories.worktree(workspace);
        GitDirectories git = GitDirectories.of(new ProjectRepository(linked), IsolatedAccount.configured().git());
        FileDigests states = new WatchedFiles(linked, DOCUMENT, git).current();
        assertEquals(
            List.of(CONFIGURATION, VOCABULARY, DOCUMENT), List.copyOf(WatchedFiles.shared(states).states().keySet())
        );
        assertEquals(states.states().get(DOCUMENT), WatchedFiles.shared(states).states().get(DOCUMENT));
    }

    @Test
    @SneakyThrows
    void sharesTheGitFilesOfAnOrdinaryCloneWithTheOtherSide(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        written(root, HEAD, ON_BRANCH);
        written(root, BRANCH, FIRST_COMMIT);
        FileDigests states = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root)).current();
        assertEquals(states, WatchedFiles.shared(states));
    }

    @SneakyThrows
    private static void written(Path root, String path, String content) {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    @SneakyThrows
    void readsAFileARenderingAddedInItsPresentStateWhenNothingChangedItMeanwhile(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        Files.writeString(root.resolve(PART), TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests asked = watched.current();
        watched.referencing(List.of(DOCUMENT, PART));
        assertEquals(watched.current(), watched.read(asked, Instant.now().plus(LATER)));
    }

    @Test
    @SneakyThrows
    void leavesOutAFileARenderingAddedThatChangedMeanwhile(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        Files.writeString(root.resolve(PART), TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests asked = watched.current();
        watched.referencing(List.of(DOCUMENT, PART));
        assertEquals(asked, watched.read(asked, Instant.now()));
    }

    @Test
    @SneakyThrows
    void keepsTheStateARenderingWasAskedForWithWhenTheFileChangedSince(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        FileDigests asked = watched.current();
        Files.writeString(root.resolve(DOCUMENT), "= Other\n");
        FileDigests read = watched.read(asked, Instant.now().plus(LATER));
        assertEquals(asked, read);
        assertNotEquals(watched.current(), read);
    }

    @Test
    @SneakyThrows
    void forgetsAFileTheLatestRenderingNoLongerRead(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        Files.writeString(root.resolve(PART), TITLE);
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT, GitDirectories.inRoot(root));
        watched.referencing(List.of(DOCUMENT, PART));
        FileDigests asked = watched.current();
        watched.referencing(List.of(DOCUMENT));
        assertEquals(watched.current(), watched.read(asked, Instant.now()));
    }
}
