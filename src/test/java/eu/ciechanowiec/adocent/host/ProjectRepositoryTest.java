package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectRepositoryTest {

    private static final String GIT_MARKER = ".git";

    private static final String DOCUMENT = "README.adoc";

    @Test
    @SneakyThrows
    void findsRepositoryOfDirectoryCarryingGitDirectory(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(workspace);
        assertEquals(Optional.of(new ProjectRepository(workspace)), found);
    }

    @Test
    @SneakyThrows
    void findsRepositoryOfFileInsideIt(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Path document = documentIn(workspace);
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(document);
        assertEquals(Optional.of(new ProjectRepository(workspace)), found);
    }

    @Test
    @SneakyThrows
    void findsRepositoryFromNestedSubdirectory(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Path nested = Files.createDirectories(workspace.resolve("chapters").resolve("deep"));
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(nested);
        assertEquals(Optional.of(new ProjectRepository(workspace)), found);
    }

    @Test
    @SneakyThrows
    void acceptsWorktreeMarkerFileAsGitMarker(@TempDir Path workspace) {
        Files.writeString(
            workspace.resolve(GIT_MARKER),
            "gitdir: /elsewhere/.git/worktrees/adocent\n"
        );
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(workspace);
        assertEquals(Optional.of(new ProjectRepository(workspace)), found);
    }

    @Test
    void findsNoRepositoryWhenNoAncestorCarriesGitMarker(@TempDir Path workspace) {
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(workspace);
        assertEquals(Optional.empty(), found);
    }

    @Test
    void verifiesPathThatDoesNotExistYet(@TempDir Path workspace) {
        ProjectRepository repository = new ProjectRepository(workspace);
        Path planned = workspace.resolve("build").resolve("README.pdf");
        assertEquals(Optional.of(new SafePath(planned)), repository.verified(planned));
    }

    @Test
    void verifiesTheRepositoryRootItself(@TempDir Path workspace) {
        ProjectRepository repository = new ProjectRepository(workspace);
        assertEquals(Optional.of(new SafePath(workspace)), repository.verified(workspace));
    }

    @Test
    @SneakyThrows
    void normalizesAVerifiedPathBeforeHandingItOn(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve("chapters"));
        ProjectRepository repository = new ProjectRepository(workspace);
        Path written = workspace.resolve("chapters").resolve("..").resolve(DOCUMENT);
        Optional<SafePath> verified = repository.verified(written);
        assertEquals(Optional.of(new SafePath(workspace.resolve(DOCUMENT))), verified);
    }

    @Test
    void rejectsPathAboveTheRepositoryRoot(@TempDir Path workspace) {
        ProjectRepository repository = new ProjectRepository(workspace);
        Path escaping = workspace.resolve("..").resolve("outside.adoc");
        assertEquals(Optional.empty(), repository.verified(escaping));
    }

    @Test
    void rejectsPathOutsideTheRepositoryEntirely(@TempDir Path workspace, @TempDir Path elsewhere) {
        ProjectRepository repository = new ProjectRepository(workspace);
        assertEquals(Optional.empty(), repository.verified(elsewhere.resolve(DOCUMENT)));
    }

    @Test
    @SneakyThrows
    void rejectsPathPassingThroughASymbolicLink(@TempDir Path workspace) {
        Path real = Files.createDirectory(workspace.resolve("real"));
        Files.createSymbolicLink(workspace.resolve("link"), real);
        ProjectRepository repository = new ProjectRepository(workspace);
        Path through = workspace.resolve("link").resolve(DOCUMENT);
        assertEquals(Optional.empty(), repository.verified(through));
    }

    @Test
    @SneakyThrows
    void rejectsPathThatIsItselfASymbolicLink(@TempDir Path workspace) {
        Path document = documentIn(workspace);
        Path link = workspace.resolve("alias.adoc");
        Files.createSymbolicLink(link, document);
        ProjectRepository repository = new ProjectRepository(workspace);
        assertEquals(Optional.empty(), repository.verified(link));
    }

    @Test
    @SneakyThrows
    void reportsTheRootOfTheRepositoryItFound(@TempDir Path workspace) {
        Files.createDirectory(workspace.resolve(GIT_MARKER));
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(workspace);
        assertTrue(found.map(ProjectRepository::root).filter(workspace::equals).isPresent());
    }

    @SneakyThrows
    private static Path documentIn(Path workspace) {
        Path document = workspace.resolve(DOCUMENT);
        Files.writeString(document, "= Title\n");
        return document;
    }
}
