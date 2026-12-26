package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InitializationTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final long CREATED_FILES = 14L;

    private static final long RETAINED_FILES = 12L;

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    private static final String GITATTRIBUTES = ".gitattributes";

    private static final String HAND_EDIT = "hand edited\n";

    private static final String ADOCENT = ".adocent";

    @Test
    @SneakyThrows
    void createsEveryDirectoryAndFileTheLayoutNames(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        ProjectLayout layout = new ProjectLayout();
        layout.directories().forEach(
            relative -> assertTrue(Files.isDirectory(workspace.resolve(relative)), relative)
        );
        Stream.of(layout.controlledFiles(), layout.initializedFiles(), layout.guardedFiles())
            .flatMap(List::stream)
            .forEach(relative -> assertTrue(Files.isRegularFile(workspace.resolve(relative)), relative));
    }

    @Test
    @SneakyThrows
    void reportsWhatItDidToEachFile(@TempDir Path workspace) {
        repositoryAt(workspace);
        assertEquals(
            List.of(CREATED_FILES), changes(
                new Initialization(workspace, ACCOUNT).performed(), Synchronization.Change.CREATED
            )
        );
        Files.writeString(workspace.resolve(GUIDELINE), "Edited by hand\n");
        Files.writeString(workspace.resolve(".adocent/vocabulary.txt"), "adocent\n");
        Synchronization again = new Initialization(workspace, ACCOUNT).performed();
        assertEquals(List.of(1L), changes(again, Synchronization.Change.UPDATED));
        assertEquals(List.of(RETAINED_FILES), changes(again, Synchronization.Change.UNCHANGED));
    }

    private static List<Long> changes(Synchronization synchronization, Synchronization.Change change) {
        return List.of(synchronization.files().stream().filter(file -> file.change() == change).count());
    }

    @Test
    @SneakyThrows
    void overwritesAHandEditedControlledFileOnTheNextRun(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        Files.writeString(workspace.resolve(GUIDELINE), HAND_EDIT);
        Files.writeString(workspace.resolve(GITATTRIBUTES), HAND_EDIT);
        new Initialization(workspace, ACCOUNT).performed();
        assertNotEquals(HAND_EDIT, Files.readString(workspace.resolve(GUIDELINE)));
        String carried = new CarriedResource("/initialization/.gitattributes.asset").text();
        assertEquals(carried, Files.readString(workspace.resolve(GITATTRIBUTES)));
    }

    @Test
    @SneakyThrows
    void writesTheEditorConfigurationByteForByte(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(
            """
                root = true

                [*]
                end_of_line = lf
                insert_final_newline = true
                charset = utf-8
                trim_trailing_whitespace = true
                indent_style = space
                indent_size = 4
                max_line_length = 120

                [*.{yml,yaml,ts,tsx,mts,cts,js,jsx,mjs,cjs,json,jsonc}]
                indent_size = 2

                # A Markdown paragraph is one source line however long it runs, as the Markdown \
                check requires, so an editor
                # wrapping Markdown at the limit above would cut the paragraph the check then \
                refuses.
                [*.md]
                max_line_length = off

                # Formats whose syntax or own formatter requires a tab: a make recipe, the \
                submodule list that git writes, gofmt
                # output, and a Caddyfile as caddy fmt writes it, which Caddy warns about \
                at startup when it departs from that.
                [{Makefile,makefile,GNUmakefile,*.mk,.gitmodules,*.go,Caddyfile,*.Caddyfile,\
                *.caddyfile}]
                indent_style = tab
                """,
            Files.readString(workspace.resolve(".editorconfig"))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            CONFIGURATION,
            ".adocent/resources/conversion/.gitkeep",
            ".adocent/resources/sources/.gitkeep",
            ".adocent/resources/visuals/.gitkeep"
        }
    )
    @SneakyThrows
    void keepsAnEditedInitializedFileOnTheNextRun(String relative, @TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        String content = CONFIGURATION.equals(relative) ? "version: previous\n# hand edited\n" : HAND_EDIT;
        Files.writeString(workspace.resolve(relative), content);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(content, Files.readString(workspace.resolve(relative)));
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/notes.txt", ".adocent/adocent.schema.json"})
    @SneakyThrows
    void neitherWritesNorDeletesAForeignFile(String relative, @TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        Path foreign = workspace.resolve(relative);
        Files.writeString(foreign, HAND_EDIT);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(HAND_EDIT, Files.readString(foreign));
    }

    @Test
    @SneakyThrows
    void refusesADirectoryWhereATargetFileBelongs(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(GUIDELINE));
        assertThrows(FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed());
    }

    @Test
    @SneakyThrows
    void refusesADirectoryWhereTheIgnoreFileBelongs(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(".gitignore"));
        assertThrows(FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed());
        assertFalse(Files.exists(workspace.resolve(ADOCENT)));
    }

    @Test
    @SneakyThrows
    void refusesARegularFileWhereADirectoryBelongs(@TempDir Path workspace) {
        repositoryAt(workspace);
        Files.createDirectory(workspace.resolve(ADOCENT));
        Files.writeString(workspace.resolve(".adocent/resources"), HAND_EDIT);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed());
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
        new Initialization(workspace, ACCOUNT).performed();
        Files.writeString(workspace.resolve(GUIDELINE), HAND_EDIT);
        Path refused = workspace.resolve(".adocent/resources/conversion/.gitkeep");
        Files.delete(refused);
        Files.createDirectory(refused);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed());
        assertEquals(HAND_EDIT, Files.readString(workspace.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void refusesATargetReachedThroughASymbolicLink(@TempDir Path workspace, @TempDir Path outside) {
        repositoryAt(workspace);
        Files.createSymbolicLink(workspace.resolve(ADOCENT), outside);
        assertThrows(FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed());
    }

    @Test
    @SneakyThrows
    void writesTheGuidelineByteForByteFromTheJar(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        assertTrue(new InitializationResource(GUIDELINE).matches(workspace.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void initializesTheGitkeepFilesEmpty(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(0, Files.size(workspace.resolve(".adocent/resources/visuals/.gitkeep")));
    }

    @Test
    @SneakyThrows
    void leavesNoStagedFileBehind(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        try (Stream<Path> walk = Files.walk(workspace)) {
            assertTrue(walk.noneMatch(path -> path.toString().endsWith(".adocent-tmp")));
        }
    }

    @SneakyThrows
    private static void repositoryAt(Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
    }
}
