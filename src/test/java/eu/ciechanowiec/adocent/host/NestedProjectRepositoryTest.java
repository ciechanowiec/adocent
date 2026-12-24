package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * Which project a path belongs to when a Git repository holds one below its top.
 */
class NestedProjectRepositoryTest {

    private static final String GIT_MARKER = ".git";

    private static final String PROJECT_MARKER = ".adocent";

    private static final String NESTED = "docs";

    private static final String DOCUMENT = "README.adoc";

    @Test
    @SneakyThrows
    void findsTheNearestProjectBelowTheTopOfTheGitRepository(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Path chapters = Files.createDirectory(nested.resolve("chapters"));
        ProjectRepository expected = new ProjectRepository(nested);
        assertEquals(Optional.of(expected), ProjectRepository.discoveredFrom(nested));
        assertEquals(Optional.of(expected), ProjectRepository.discoveredFrom(chapters));
        assertEquals(Optional.of(expected), ProjectRepository.discoveredFrom(nested.resolve(DOCUMENT)));
        assertEquals(workspace, expected.top());
    }

    @Test
    @SneakyThrows
    void leavesASiblingOfANestedProjectToTheTopOfTheGitRepository(@TempDir Path workspace) {
        nestedIn(workspace);
        Path sibling = Files.createDirectory(workspace.resolve("manual"));
        assertEquals(Optional.of(new ProjectRepository(workspace)), ProjectRepository.discoveredFrom(sibling));
    }

    /*
     * A project directory that lost its files, or that a link replaced, still settles which project a
     * document belongs to, so the document is not quietly governed by the project around it.
     */
    @Test
    @SneakyThrows
    void findsAProjectWhoseDirectoryIsALinkToNothing(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Path nested = Files.createDirectory(workspace.resolve(NESTED));
        Files.createSymbolicLink(nested.resolve(PROJECT_MARKER), workspace.resolve("absent"));
        assertEquals(Optional.of(new ProjectRepository(nested)), ProjectRepository.discoveredFrom(nested));
    }

    /*
     * The link lies above the root of the project it leads to, so the root alone does not show it.
     */
    @ParameterizedTest
    @ValueSource(strings = {"docs", "docs/manual"})
    @SneakyThrows
    void rejectsAProjectReachedThroughALinkBelowTheTop(
        String project, @TempDir Path workspace, @TempDir Path elsewhere
    ) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Files.createSymbolicLink(workspace.resolve(NESTED), elsewhere);
        Path linked = workspace.resolve(project);
        Files.createDirectories(linked.resolve(PROJECT_MARKER));
        ProjectRepository found = ProjectRepository.requiredAt(linked);
        assertEquals(new ProjectRepository(linked), found);
        assertEquals(Optional.empty(), found.verified(linked.resolve(DOCUMENT)));
    }

    @Test
    @SneakyThrows
    void acceptsAProjectInARepositoryReachedThroughALink(@TempDir Path workspace, @TempDir Path elsewhere) {
        nestedIn(elsewhere);
        Path top = Files.createSymbolicLink(workspace.resolve("checkout"), elsewhere);
        Path document = top.resolve(NESTED).resolve(DOCUMENT);
        Optional<SafePath> verified = ProjectRepository.requiredAt(document).verified(document);
        assertEquals(Optional.of(document), verified.map(SafePath::value));
    }

    @Test
    @SneakyThrows
    void stopsTheSearchAtTheTopOfTheGitRepository(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(PROJECT_MARKER));
        assertEquals(Optional.empty(), ProjectRepository.discoveredFrom(workspace));
        Path inner = Files.createDirectory(workspace.resolve("inner"));
        Files.createDirectory(inner.resolve(GIT_MARKER));
        ProjectRepository found = ProjectRepository.requiredAt(inner);
        assertEquals(new ProjectRepository(inner), found);
        assertEquals(Optional.empty(), found.enclosing());
    }

    @Test
    @SneakyThrows
    void namesTheProjectAroundANestedOneOnlyWhereThereIsOne(@TempDir Path workspace) {
        ProjectRepository nested = new ProjectRepository(nestedIn(workspace));
        assertEquals(Optional.empty(), nested.enclosing());
        Files.createDirectory(workspace.resolve(PROJECT_MARKER));
        assertEquals(Optional.of(new ProjectRepository(workspace)), nested.enclosing());
        assertEquals(Optional.empty(), new ProjectRepository(workspace).enclosing());
    }

    @ParameterizedTest
    @CsvSource(
        {
            ".git/hooks,true", ".adocent,true", "docs/.adocent/resources/visuals,true", "docs,false", "docs/git,false",
            "'',false"
        }
    )
    @SneakyThrows
    void tellsADirectoryThatHoldsNoProject(String relative, boolean reserved, @TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Path directory = Files.createDirectories(workspace.resolve(relative));
        assertEquals(reserved, new ProjectRepository(directory).insideReservedDirectory());
    }

    @Test
    void namesTheRootInTheInstructionToSynchronize(@TempDir Path workspace) {
        assertEquals("Run 'adocent init' in " + workspace, new ProjectRepository(workspace).remedy());
    }

    @SneakyThrows
    private static Path nestedIn(Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Path nested = Files.createDirectory(workspace.resolve(NESTED));
        Files.createDirectory(nested.resolve(PROJECT_MARKER));
        return nested;
    }
}
