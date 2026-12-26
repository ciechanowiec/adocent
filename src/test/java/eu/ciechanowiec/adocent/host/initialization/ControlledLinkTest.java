package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The one symbolic link adocent writes, through the two commands that touch it: initialization, which
 * creates and repairs it, and the preflight of lint, which requires it.
 */
class ControlledLinkTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String LINK = ".claude/skills/guideline-review";

    private static final Path TARGET = Path.of("../../.agents/skills/guideline-review");

    private static final String SKILL = "SKILL.md";

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    private static final String CONTENT = "written by the author\n";

    @Test
    @SneakyThrows
    void leadsClaudeCodeToTheSkillOfEveryOtherAgent(@TempDir Path root) {
        assertEquals(Synchronization.Change.CREATED, change(root));
        assertEquals(TARGET, Files.readSymbolicLink(root.resolve(LINK)));
        assertTrue(Files.isSameFile(root.resolve(LINK), root.resolve(".agents/skills/guideline-review")));
        assertDoesNotThrow(new ControlledFiles(root)::verified);
        assertEquals(Synchronization.Change.UNCHANGED, change(root));
    }

    @Test
    @SneakyThrows
    void replacesADirectoryThatHoldsOnlyTheSkillFile(@TempDir Path root) {
        Path link = occupied(root);
        Files.writeString(link.resolve(SKILL), CONTENT);
        assertRefused(root);
        assertEquals(Synchronization.Change.UPDATED, change(root));
        assertEquals(TARGET, Files.readSymbolicLink(link));
        assertDoesNotThrow(new ControlledFiles(root)::verified);
    }

    @Test
    @SneakyThrows
    void correctsALinkThatLeadsElsewhereAndLeavesItsTargetAlone(@TempDir Path root, @TempDir Path outside) {
        Files.writeString(outside.resolve(SKILL), CONTENT);
        new Initialization(root, ACCOUNT).performed();
        Path link = root.resolve(LINK);
        Files.delete(link);
        Files.createSymbolicLink(link, outside);
        assertRefused(root);
        assertEquals(Synchronization.Change.UPDATED, change(root));
        assertEquals(TARGET, Files.readSymbolicLink(link));
        assertEquals(CONTENT, Files.readString(outside.resolve(SKILL)));
    }

    @Test
    @SneakyThrows
    void requiresTheLinkBeforeLint(@TempDir Path root) {
        new Initialization(root, ACCOUNT).performed();
        Files.delete(root.resolve(LINK));
        assertRefused(root);
    }

    @Test
    @SneakyThrows
    void keepsOtherFilesOfTheDirectoryAndChangesNothing(@TempDir Path root) {
        Path link = occupied(root);
        Files.writeString(link.resolve(SKILL), CONTENT);
        Files.writeString(link.resolve("notes.md"), CONTENT);
        Files.writeString(root.resolve(GUIDELINE), CONTENT);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertEquals(CONTENT, Files.readString(link.resolve(SKILL)));
        assertEquals(CONTENT, Files.readString(link.resolve("notes.md")));
        assertEquals(CONTENT, Files.readString(root.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void keepsADirectoryNamedLikeTheSkillFile(@TempDir Path root) {
        Path nested = Files.createDirectory(occupied(root).resolve(SKILL));
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertTrue(Files.isDirectory(nested));
    }

    @Test
    @SneakyThrows
    void keepsAFileThatOccupiesThePath(@TempDir Path root) {
        Path link = occupied(root);
        Files.delete(link);
        Files.writeString(link, CONTENT);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertEquals(CONTENT, Files.readString(link));
    }

    /*
     * A nonempty directory at the staged name makes the write of the link fail after every file was
     * synchronized, so the files have to return to what they held and the directory has to remain.
     */
    @Test
    @SneakyThrows
    void restoresTheFilesWhenTheLinkCannotBeWritten(@TempDir Path root) {
        Path link = occupied(root);
        Files.writeString(link.resolve(SKILL), CONTENT);
        Files.writeString(root.resolve(GUIDELINE), CONTENT);
        Path obstacle = Files.createDirectory(root.resolve(LINK + ".adocent-tmp"));
        Files.writeString(obstacle.resolve("keep.txt"), CONTENT);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertEquals(CONTENT, Files.readString(root.resolve(GUIDELINE)));
        assertEquals(CONTENT, Files.readString(link.resolve(SKILL)));
    }

    @Test
    @SneakyThrows
    void refusesALinkedDirectoryAboveTheLink(@TempDir Path root, @TempDir Path outside) {
        IsolatedAccount.repositoryAt(root);
        Files.createSymbolicLink(root.resolve(".claude"), outside);
        assertThrows(FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed());
        assertFalse(Files.exists(outside.resolve("skills"), LinkOption.NOFOLLOW_LINKS));
    }

    /*
     * The files seen through the linked directory are the review skill itself, so the refusal has to name
     * the linked directory rather than ask for those files to be moved.
     */
    @Test
    @SneakyThrows
    void namesTheLinkedDirectoryRatherThanTheSkillSeenThroughIt(@TempDir Path root) {
        new Initialization(root, ACCOUNT).performed();
        Path skills = root.resolve(".claude/skills");
        Files.delete(root.resolve(LINK));
        Files.delete(skills);
        Files.createSymbolicLink(skills, Path.of("../.agents/skills"));
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed()
        );
        assertTrue(
            String.valueOf(failure.getMessage()).contains("Project path safety rejected"), failure.getMessage()
        );
        assertTrue(Files.isRegularFile(root.resolve(".agents/skills/guideline-review").resolve(SKILL)));
    }

    /*
     * A project with a directory where the link belongs.
     */
    @SneakyThrows
    private static Path occupied(Path root) {
        new Initialization(root, ACCOUNT).performed();
        Path link = root.resolve(LINK);
        Files.delete(link);
        return Files.createDirectory(link);
    }

    private static void assertRefused(Path root) {
        FailedRunException failure = assertThrows(FailedRunException.class, new ControlledFiles(root)::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains(LINK), failure.getMessage());
    }

    private static Synchronization.Change change(Path root) {
        List<Synchronization.File> files = new Initialization(root, ACCOUNT).performed().files();
        return files.stream().filter(file -> file.path().equals(root.resolve(LINK))).findFirst().orElseThrow().change();
    }
}
