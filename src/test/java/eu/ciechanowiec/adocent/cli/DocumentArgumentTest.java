package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What the commands taking a document path accept as one. The path has to name a document rather
 * than a directory or a file of another kind, and the two refusals are read here because a command
 * given a directory would otherwise reach a converter or a linter with something to open that is
 * not a document.
 */
class DocumentArgumentTest {

    private static final String DOCUMENT = "README.adoc";

    @Test
    void resolvesADocumentPathAgainstTheDirectoryTheInvocationWasMadeIn(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path document = run.document(DOCUMENT);
        assertEquals(document, new DocumentArgument(workspace).resolved(DOCUMENT).value());
    }

    @Test
    @SneakyThrows
    void refusesADirectoryEvenWhenItsOwnNameEndsInAdoc(@TempDir Path workspace) {
        CommandRun.inRepositoryAt(workspace);
        Path directory = Files.createDirectory(workspace.resolve("chapters.adoc"));
        DocumentArgument argument = new DocumentArgument(workspace);
        assertEquals(
            "The path %s names a directory, where a document is one .adoc file".formatted(directory),
            assertThrows(
                FailedRunException.class, () -> argument.resolved("chapters.adoc")
            ).getMessage()
        );
    }

    @Test
    void refusesAFileWhoseNameEndsInSomethingOtherThanAdoc(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document("notes.txt", "= Title\n");
        DocumentArgument argument = new DocumentArgument(workspace);
        assertEquals(
            "The path %s names no document, because a document filename ends in .adoc"
                .formatted(workspace.resolve("notes.txt")),
            assertThrows(FailedRunException.class, () -> argument.resolved("notes.txt")).getMessage()
        );
    }
}
