package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.ArchiveWorkspace;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.git.GitAnswer;
import eu.ciechanowiec.adocent.rule.source.git.GitMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Committed context includes every source dependency while findings stay on original archive fields.
 */
@ParameterizedClass
@EnumSource(Language.class)
class GitDocumentTest {

    private static final String ADD = "add";

    private static final String PATHS = "--";

    private static final String QUIET = "-q";

    private static final String ROOT = "documents/notes.adoc";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String WRAPPER = "bibliography/wrapper.adoc";

    private static final String EMPTY = "bibliography/empty.adoc";

    private final Language language;

    GitDocumentTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void checksCommittedIncludesAndIgnoresUnrelatedDirtyFiles(@TempDir Path root) {
        prepared(root);
        Files.writeString(root.resolve("unrelated.txt"), "Untracked changes");
        Files.writeString(root.resolve("tracked.txt"), "Unstaged changes");
        new GitCommand(root).said(ADD, PATHS, "tracked.txt");
        SourceReading reading = read(root, ROOT);
        GitAnswer answer = GitAnswer.of(reading);
        assertEquals(GitMode.PINNED, answer.mode());
        Finding finding = answer.reported(GitMode.PINNED).getFirst();
        assertEquals(Path.of(INCLUDED), finding.span().path());
        assertEquals(5, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
        new GitCommand(root).said(ADD, PATHS, ArchiveWorkspace.ARCHIVE);
        assertEquals(1, GitAnswer.of(reading).reported(GitMode.PINNED).size());
        new GitCommand(root).said("commit", QUIET, "-m", "Record declared archive");
        assertEquals(List.of(), GitAnswer.of(reading).unpinned());
    }

    @ParameterizedTest
    @ValueSource(strings = {ROOT, INCLUDED, WRAPPER, EMPTY})
    @SneakyThrows
    void anyChangedDependencyRetainsDraftStatusBeforeAndAfterStaging(String dependency, @TempDir Path root) {
        SourceReading reading = prepared(root);
        Path file = root.resolve(dependency);
        String original = Files.readString(file);
        Files.writeString(file, original + "\n// Draft change\n");
        assertDraft(GitAnswer.of(reading));
        new GitCommand(root).said(ADD, PATHS, dependency);
        assertDraft(GitAnswer.of(reading));
        Files.writeString(file, original);
        assertDraft(GitAnswer.of(reading));
        new GitCommand(root).said("reset", QUIET, "HEAD", PATHS, dependency);
        assertEquals(GitMode.PINNED, GitAnswer.of(reading).mode());
    }

    @ParameterizedTest
    @ValueSource(strings = {ROOT, INCLUDED, WRAPPER, EMPTY})
    void untrackedDependencyRetainsDraftStatus(String dependency, @TempDir Path root) {
        SourceReading reading = prepared(root);
        new GitCommand(root).said("rm", "--cached", PATHS, dependency);
        new GitCommand(root).said("commit", QUIET, "-m", "Leave dependency untracked");
        assertDraft(GitAnswer.of(reading));
    }

    @Test
    @SneakyThrows
    void anEditOutsideSelectedIncludeLinesConservativelyRetainsDraftStatus(@TempDir Path root) {
        prepared(root);
        Files.writeString(root.resolve(WRAPPER), "include::entry.adoc[lines=1..6]\n");
        new GitCommand(root).said(ADD, PATHS, WRAPPER);
        new GitCommand(root).said("commit", QUIET, "-m", "Select bibliography lines");
        SourceReading reading = read(root, ROOT);
        assertEquals(GitMode.PINNED, GitAnswer.of(reading).mode());
        Path entry = root.resolve(INCLUDED);
        Files.writeString(entry, Files.readString(entry) + "// Unselected change\n");
        assertDraft(GitAnswer.of(reading));
    }

    @Test
    @SneakyThrows
    void renamedRootRemainsDraftUntilItsNewPathIsCommitted(@TempDir Path root) {
        prepared(root);
        GitCommand git = new GitCommand(root);
        git.said("mv", ROOT, "documents/renamed.adoc");
        SourceReading reading = read(root, "documents/renamed.adoc");
        assertDraft(GitAnswer.of(reading));
        git.said("commit", QUIET, "-m", "Record renamed document");
        assertEquals(GitMode.PINNED, GitAnswer.of(reading).mode());
    }

    @Test
    @SneakyThrows
    void missingWorkingArchiveRemainsOwnedByFileExists(@TempDir Path root) {
        prepared(root);
        new GitCommand(root).said(ADD, PATHS, ArchiveWorkspace.ARCHIVE);
        new GitCommand(root).said("commit", QUIET, "-m", "Record archived file");
        Files.delete(root.resolve(ArchiveWorkspace.ARCHIVE));
        SourceReading reading = read(root, ROOT);
        assertTrue(GitAnswer.of(reading).unpinned().isEmpty());
        assertEquals(1, new FileExists(reading.repository()).findings(reading.parsed()).size());
    }

    @Test
    @SneakyThrows
    void treatsStagedDocumentAndArchiveInAnUnbornRepositoryAsDraft(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        SourceReading reading = workspace.reading(
            ArchiveWorkspace.entry("record", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.EMPTY_DIGEST), this.language
        );
        assertDraft(GitAnswer.of(reading));
        new GitCommand(root).said(ADD, ".");
        assertDraft(GitAnswer.of(reading));
    }

    @SneakyThrows
    private SourceReading prepared(Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        Files.createDirectories(root.resolve("bibliography"));
        Files.writeString(
            root.resolve(INCLUDED),
            ArchiveWorkspace.entry("record", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.EMPTY_DIGEST)
        );
        Files.writeString(root.resolve(EMPTY), "");
        Files.writeString(root.resolve(WRAPPER), "include::entry.adoc[]\ninclude::empty.adoc[]\n");
        Files.writeString(root.resolve("tracked.txt"), "Unrelated baseline");
        workspace.reading("include::../bibliography/wrapper.adoc[]\n", this.language);
        GitCommand git = new GitCommand(root);
        git.said(ADD, PATHS, "documents", "bibliography", "tracked.txt");
        git.said("commit", QUIET, "-m", "Record document dependencies");
        return read(root, ROOT);
    }

    private SourceReading read(Path root, String input) {
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.required(root.resolve(input)), this.language
        ).parsed();
        return new SourceReading(document, repository);
    }

    private static void assertDraft(GitAnswer answer) {
        assertEquals(GitMode.DRAFT, answer.mode());
        assertEquals(1, answer.reported(GitMode.DRAFT).size());
        assertTrue(answer.reported(GitMode.PINNED).isEmpty());
    }
}
