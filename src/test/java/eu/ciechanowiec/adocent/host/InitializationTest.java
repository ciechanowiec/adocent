package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InitializationTest {

    private static final String SCHEMA = ".adocent/adocent.schema.json";

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    private static final String HAND_EDIT = "hand edited\n";

    @Test
    @SneakyThrows
    void refusesToRunOutsideAGitRepository(@TempDir Path workspace) {
        assertThrows(FailedRunException.class, () -> new Initialization(workspace).performed());
    }

    @Test
    @SneakyThrows
    void createsEveryDirectoryAndFileTheLayoutNames(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        ProjectLayout layout = new ProjectLayout();
        layout.directories().forEach(
            relative -> assertTrue(Files.isDirectory(workspace.resolve(relative)), relative)
        );
        layout.controlledFiles().forEach(
            relative -> assertTrue(Files.isRegularFile(workspace.resolve(relative)), relative)
        );
        layout.initializedFiles().forEach(
            relative -> assertTrue(Files.isRegularFile(workspace.resolve(relative)), relative)
        );
    }

    @Test
    @SneakyThrows
    void reportsTheCountsOfWhatItWrote(@TempDir Path workspace) {
        repositoryAt(workspace);
        assertEquals(
            "Replaced 5 controlled files, created or retained 2 initialized files",
            new Initialization(workspace).performed()
        );
    }

    @Test
    @SneakyThrows
    void overwritesAHandEditedControlledFileOnTheNextRun(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        Files.writeString(workspace.resolve(SCHEMA), HAND_EDIT);
        new Initialization(workspace).performed();
        assertNotEquals(HAND_EDIT, Files.readString(workspace.resolve(SCHEMA)));
    }

    @Test
    @SneakyThrows
    void keepsAnEditedInitializedFileOnTheNextRun(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        Files.writeString(workspace.resolve(CONFIGURATION), HAND_EDIT);
        new Initialization(workspace).performed();
        assertEquals(HAND_EDIT, Files.readString(workspace.resolve(CONFIGURATION)));
    }

    @Test
    @SneakyThrows
    void neitherWritesNorDeletesAForeignFile(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        Path foreign = workspace.resolve(".adocent/notes.txt");
        Files.writeString(foreign, HAND_EDIT);
        new Initialization(workspace).performed();
        assertEquals(HAND_EDIT, Files.readString(foreign));
    }

    @Test
    @SneakyThrows
    void refusesADirectoryWhereATargetFileBelongs(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(SCHEMA));
        assertThrows(FailedRunException.class, () -> new Initialization(workspace).performed());
    }

    @Test
    @SneakyThrows
    void refusesARegularFileWhereADirectoryBelongs(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectory(workspace.resolve(".adocent"));
        Files.writeString(workspace.resolve(".adocent/resources"), HAND_EDIT);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace).performed());
    }

    /*
     * The command validates every target before it writes any of them, so a refusal discovered at the
     * last target leaves the files an earlier target would have replaced exactly as they were. That
     * ordering, rather than an undo, is what makes a refused run change nothing.
     */
    @Test
    @SneakyThrows
    void leavesEveryExistingFileUnchangedWhenALaterTargetIsRefused(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        Files.writeString(workspace.resolve(GUIDELINE), HAND_EDIT);
        Path refused = workspace.resolve(".adocent/resources/conversion/.gitkeep");
        Files.delete(refused);
        Files.createDirectory(refused);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace).performed());
        assertEquals(HAND_EDIT, Files.readString(workspace.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void refusesATargetReachedThroughASymbolicLink(@TempDir Path workspace, @TempDir Path outside) {
        repositoryAt(workspace);
        Files.createSymbolicLink(workspace.resolve(".adocent"), outside);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace).performed());
    }

    @Test
    @SneakyThrows
    void writesTheGuidelineByteForByteFromTheJar(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        assertTrue(new InitializationResource(GUIDELINE).matches(workspace.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void writesTheControlledGitkeepFilesEmpty(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        assertEquals(0, Files.size(workspace.resolve(".adocent/resources/visuals/.gitkeep")));
    }

    @Test
    @SneakyThrows
    void leavesNoStagedFileBehind(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace).performed();
        try (Stream<Path> walk = Files.walk(workspace)) {
            assertTrue(walk.noneMatch(path -> path.toString().endsWith(".adocent-tmp")));
        }
    }

    @SneakyThrows
    private static void repositoryAt(Path workspace) {
        Files.createDirectory(workspace.resolve(".git"));
        Files.writeString(workspace.resolve("README.adoc"), "= Title\n");
    }
}
