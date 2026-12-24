package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.SeparatedRepositories;
import eu.ciechanowiec.adocent.preview.FileDigests;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What the preview watches for a project that stands below the top of its Git repository, whose Git
 * data therefore lies outside the project.
 */
class NestedProjectWatchTest {

    private static final String DOCUMENT = "README.adoc";

    @Test
    @SneakyThrows
    void readsANewCommitOfTheRepositoryAroundAProjectAsAnotherState(@TempDir Path workspace) {
        Path nested = Files.createDirectory(workspace.resolve("docs"));
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(nested.resolve(DOCUMENT), "= Title\n");
        WatchedFiles watched = new WatchedFiles(nested, DOCUMENT, GitDirectories.inRoot(workspace));
        FileDigests before = watched.current();
        assertEquals(
            List.of(".adocent/adocent.yaml", ".adocent/vocabulary.txt", DOCUMENT), List.copyOf(
                WatchedFiles.shared(before).states().keySet()
            )
        );
        SeparatedRepositories.commitAll(workspace, "Record the first chapter");
        assertNotEquals(before, watched.current());
    }
}
