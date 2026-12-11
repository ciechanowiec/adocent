package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectStructureTest {

    private static final String CONTENT = "project-owned content\n";

    private static final String VISUALS = ".adocent/resources/visuals";

    private static final String SOURCES = ".adocent/resources/sources";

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

    @ParameterizedTest
    @ValueSource(strings = {VISUALS, SOURCES, VISUALS + "/nested/more", SOURCES + "/nested/more"})
    @SneakyThrows
    void rejectsIdenticalSiblingFiles(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path directory = Files.createDirectories(workspace.resolve(relative));
        Files.writeString(directory.resolve("figure.svg"), CONTENT);
        assertDoesNotThrow(structure::verified);
        Files.writeString(directory.resolve("copy.svg"), CONTENT);
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        String message = String.valueOf(failure.getMessage());
        assertTrue(message.contains(relative + "/copy.svg and " + relative + "/figure.svg"), message);
        assertTrue(message.contains("identical bytes"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {VISUALS, SOURCES})
    @SneakyThrows
    void namesEveryCopyOfAGroup(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path directory = workspace.resolve(relative);
        Files.writeString(directory.resolve("other.txt"), CONTENT + "else");
        for (String name : List.of("c.txt", "a.txt", "b.txt")) {
            Files.writeString(directory.resolve(name), CONTENT);
        }
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        String message = String.valueOf(failure.getMessage());
        assertTrue(
            message.contains("%1$s/a.txt, %1$s/b.txt and %1$s/c.txt hold".formatted(relative)), message
        );
        assertFalse(message.contains("other.txt"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {VISUALS, SOURCES})
    @SneakyThrows
    void rejectsTwoEmptySiblingFiles(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path directory = workspace.resolve(relative);
        Files.write(directory.resolve("first.txt"), new byte[0]);
        Files.write(directory.resolve("second.txt"), new byte[0]);
        FailedRunException failure = assertThrows(FailedRunException.class, structure::verified);
        assertTrue(String.valueOf(failure.getMessage()).contains("first.txt and"), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {VISUALS, SOURCES})
    @SneakyThrows
    void allowsIdenticalFilesInDifferentDirectories(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        assertDoesNotThrow(structure::verified);
        Path directory = workspace.resolve(relative);
        Path left = Files.createDirectories(directory.resolve("left"));
        Path right = Files.createDirectories(directory.resolve("right"));
        Files.writeString(directory.resolve("figure.png"), CONTENT);
        Files.writeString(left.resolve("figure.png"), CONTENT);
        Files.writeString(right.resolve("copy.png"), CONTENT);
        assertDoesNotThrow(structure::verified);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"project-owned content\r\n", "project-owned content\n\n", "project-owned-content\n"}
    )
    @SneakyThrows
    void allowsSiblingsThatDifferInAnyByte(String other, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        for (String relative : List.of(VISUALS, SOURCES)) {
            Path directory = workspace.resolve(relative);
            Files.writeString(directory.resolve("first.txt"), CONTENT);
            Files.writeString(directory.resolve("second.txt"), other);
        }
        assertDoesNotThrow(structure::verified);
    }

    @ParameterizedTest
    @ValueSource(strings = {VISUALS, SOURCES})
    @SneakyThrows
    void passesOverGitkeepAndSymbolicLinks(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        assertDoesNotThrow(structure::verified);
        Path directory = workspace.resolve(relative);
        assertEquals(0, Files.size(directory.resolve(".gitkeep")));
        Files.write(directory.resolve("empty.txt"), new byte[0]);
        Files.writeString(directory.resolve("figure.svg"), CONTENT);
        Files.createSymbolicLink(directory.resolve("link.svg"), directory.resolve("figure.svg"));
        assertDoesNotThrow(structure::verified);
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/resources/conversion", ".adocent/cache", "elsewhere"})
    @SneakyThrows
    void allowsIdenticalSiblingsOutsideTheMarkedDirectories(String relative, @TempDir Path workspace) {
        ProjectStructure structure = initialized(workspace);
        Path directory = Files.createDirectories(workspace.resolve(relative));
        Files.writeString(directory.resolve("theme.yml"), CONTENT);
        Files.writeString(directory.resolve("copy.yml"), CONTENT);
        assertDoesNotThrow(structure::verified);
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
