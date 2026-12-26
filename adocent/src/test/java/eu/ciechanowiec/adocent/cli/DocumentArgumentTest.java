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
 * What the commands taking a document path accept as one. The path has to name a document that is
 * there rather than nothing, a directory or a file of another kind, and the refusals are read here
 * because a command given any of them would otherwise reach a converter or a linter with something
 * to open that is not a document.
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
        Files.createDirectory(workspace.resolve("chapters.adoc"));
        DocumentArgument argument = new DocumentArgument(workspace);
        assertEquals(
            "chapters.adoc is a directory, but a document is one .adoc file",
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
            "notes.txt is not an AsciiDoc document, because its name does not end in .adoc",
            assertThrows(FailedRunException.class, () -> argument.resolved("notes.txt")).getMessage()
        );
    }

    /*
     * A path that names nothing is told as missing, and it is told so before the repository is looked
     * for. A missing directory on the way to the document would otherwise read as a path outside every
     * Git repository.
     */
    @Test
    void namesAMissingDocumentAsMissing(@TempDir Path workspace) {
        CommandRun.inRepositoryAt(workspace);
        DocumentArgument argument = new DocumentArgument(workspace);
        assertEquals(
            "No file exists at absent.adoc",
            assertThrows(FailedRunException.class, () -> argument.resolved("absent.adoc")).getMessage()
        );
    }

    @Test
    void namesAMissingDocumentInAMissingDirectoryAsMissing(@TempDir Path workspace) {
        DocumentArgument argument = new DocumentArgument(workspace);
        assertEquals(
            "No file exists at %s".formatted(Path.of("drafts", "absent.adoc")),
            assertThrows(FailedRunException.class, () -> argument.resolved("drafts/absent.adoc")).getMessage()
        );
    }
}
