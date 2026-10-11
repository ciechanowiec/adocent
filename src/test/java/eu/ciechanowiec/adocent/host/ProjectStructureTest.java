package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectStructureTest {

    private static final String CONTENT = "project-owned content\n";

    @Test
    void acceptsANewProjectWithoutACache(@TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        assertDoesNotThrow(structure::verified);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/notes.txt", ".adocent/adocent.schema.json", ".adocent/wording.json",
            ".adocent/.DS_Store", ".adocent/resources/extra.txt", ".adocent/resources/.gitkeep"
        }
    )
    @SneakyThrows
    void rejectsExtraFilesInClosedDirectories(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Files.writeString(workspace.resolve(relative), CONTENT);
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains(relative), failure.getMessage());
        assertTrue(String.valueOf(failure.getMessage()).contains("Remove it or move it"), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/rules", ".adocent/tmp", ".adocent/resources/other"})
    @SneakyThrows
    void rejectsExtraDirectories(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Files.createDirectory(workspace.resolve(relative));
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains(relative), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/adocent.yaml", ".adocent/vocabulary.txt",
            ".adocent/resources/conversion/.gitkeep", ".adocent/resources/sources/.gitkeep",
            ".adocent/resources/visuals/.gitkeep"
        }
    )
    @SneakyThrows
    void requiresEachProjectFileToRemainARegularFile(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path required = workspace.resolve(relative);
        Files.delete(required);
        FailedRunException missing = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(missing.getMessage()).contains(relative), missing.getMessage());
        Files.createDirectory(required);
        FailedRunException directory = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(directory.getMessage()).contains("regular file"), directory.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent", ".adocent/resources", ".adocent/resources/conversion",
            ".adocent/resources/sources", ".adocent/resources/visuals"
        }
    )
    @SneakyThrows
    void requiresEachProjectDirectory(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path required = workspace.resolve(relative);
        Files.move(required, workspace.resolve("saved"));
        FailedRunException missing = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(missing.getMessage()).contains(relative), missing.getMessage());
        Files.writeString(required, CONTENT);
        FailedRunException file = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(file.getMessage()).contains("directory"), file.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/resources/conversion", ".adocent/resources/sources",
            ".adocent/resources/visuals", ".adocent/cache"
        }
    )
    @SneakyThrows
    void allowsArbitraryNestedResourceAndCacheContents(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path nested = Files.createDirectories(workspace.resolve(relative).resolve("nested/more"));
        Files.writeString(nested.resolve("anything.bin"), CONTENT);
        Files.createSymbolicLink(nested.resolve("unused-link"), workspace.resolve("absent"));
        assertDoesNotThrow(structure::verified);
        Files.delete(nested.resolve("anything.bin"));
        Files.move(nested, nested.resolveSibling("renamed"));
        assertDoesNotThrow(structure::verified);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/resources/conversion/.gitkeep", ".adocent/resources/sources/.gitkeep",
            ".adocent/resources/visuals/.gitkeep"
        }
    )
    @SneakyThrows
    void allowsEditedGitkeepContents(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Files.writeString(workspace.resolve(relative), CONTENT);
        assertDoesNotThrow(structure::verified);
    }

    @Test
    @SneakyThrows
    void requiresAnExistingCacheToBeADirectory(@TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Files.writeString(workspace.resolve(".adocent/cache"), CONTENT);
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains(".adocent/cache"), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {".adocent/resources/sources", ".adocent/resources/visuals/.gitkeep", ".adocent/cache"}
    )
    @SneakyThrows
    void rejectsSymbolicLinksAtNamedLayoutPaths(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path required = workspace.resolve(relative);
        Path saved = workspace.resolve("saved");
        if (Files.exists(required)) {
            Files.move(required, saved);
        }
        Files.createSymbolicLink(required, saved);
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains("Project path safety rejected"), failure.getMessage());
    }

    @Test
    @SneakyThrows
    void leavesTheRestOfTheRepositoryUnrestricted(@TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Files.writeString(workspace.resolve("notes.txt"), CONTENT);
        Files.createDirectories(workspace.resolve("other/files"));
        assertDoesNotThrow(structure::verified);
    }

    private static ProjectStructure initialized(Path workspace) {
        new Initialization(workspace, IsolatedAccount.configured()).performed();
        return new ProjectStructure(new ProjectRepository(workspace));
    }
}
