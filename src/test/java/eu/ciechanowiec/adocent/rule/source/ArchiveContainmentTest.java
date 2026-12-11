package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.rule.source.entry.ArchiveWorkspace;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.git.GitAnswer;
import eu.ciechanowiec.adocent.rule.source.git.GitMode;
import eu.ciechanowiec.adocent.rule.source.git.GitState;
import eu.ciechanowiec.adocent.rule.source.git.PinnedSources;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Archive containment uses normalized repository-relative paths at every reader boundary.
 */
class ArchiveContainmentTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/resources/sources/record.bin", "./.adocent/resources/sources/record.bin",
            ".adocent/./resources/sources/record.bin", ".adocent/resources/sources/nested/../record.bin",
            ".adocent/resources/sources/../sources/record.bin", ".adocent/resources/sources/nested/zażółć name.bin"
        }
    )
    void acceptsNormalizedRegularFilesWithinTheArchive(String path, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        Path file = workspace.archive(Path.of(path).normalize().toString(), new byte[0]);
        SourceReading reading = workspace.reading(entry(path), Language.ENGLISH);
        assertEquals(Optional.of(file.normalize()), reading.file(reading.entries().getFirst()));
        assertEquals(List.of(), new FileExists(reading.repository()).findings(reading.parsed()));
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.parsed()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".adocent/resources/sources/../../../else.txt", "else.txt",
            "prefix/.adocent/resources/sources/record.bin", ".adocent/resources/sources-other/record.bin",
            "../else.txt"
        }
    )
    void rejectsRealFilesOutsideTheCanonicalArchive(String path, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root.resolve("repository"));
        workspace.archive(Path.of(path).normalize().toString(), new byte[0]);
        SourceReading reading = workspace.reading(entry(path), Language.POLISH);
        assertEquals(Optional.empty(), reading.file(reading.entries().getFirst()));
        assertRejected(reading);
        assertTrue(new DigestMatches(new ProjectEvidence(reading.repository())).findings(reading.parsed()).isEmpty());
        assertTrue(new QuoteEvidence(reading).checks().isEmpty());
        GitAnswer answer = new PinnedSources(reading, new GitState(reading.repository())).answer(GitMode.DRAFT);
        assertTrue(answer.unpinned().isEmpty());
        assertTrue(answer.lineEndings().isEmpty());
    }

    @Test
    void rejectsAnAbsolutePathEvenInsideTheArchive(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        Path file = workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        SourceReading reading = workspace.reading(entry(file.toString()), Language.ENGLISH);
        assertRejected(reading);
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/resources/sources", ".adocent/resources/sources/", "missing.bin", ""})
    void rejectsMissingAndDirectoryPaths(String path, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        assertRejected(workspace.reading(entry(path), Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"record-link.bin", "linked/record.bin", "outside/else.bin"})
    @SneakyThrows
    void rejectsSurvivingSymlinkComponentsIncludingInternalTargets(String path, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root.resolve("repository"));
        Path file = workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        Path directory = workspace.root().resolve(".adocent/resources/sources");
        Path outside = workspace.archive("../else.bin", new byte[0]).normalize();
        Files.createSymbolicLink(directory.resolve("record-link.bin"), file);
        Files.createSymbolicLink(directory.resolve("linked"), directory);
        Files.createSymbolicLink(directory.resolve("outside"), outside.getParent());
        String relative = ".adocent/resources/sources/" + path;
        SourceReading linked = workspace.reading(entry(relative), Language.ENGLISH);
        assertRejected(linked);
        assertTrue(new QuoteEvidence(linked).checks().isEmpty());
        assertTrue(linked.repository().verified(directory.resolve(path)).isEmpty());
    }

    @Test
    @SneakyThrows
    void preservesNormalizationBeforeSymlinkChecks(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        Path file = workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        Files.createSymbolicLink(root.resolve(".adocent/resources/sources/link"), root);
        SourceReading reading = workspace.reading(
            entry(".adocent/resources/sources/link/../record.bin"), Language.ENGLISH
        );
        assertEquals(Optional.of(file), reading.file(reading.entries().getFirst()));
    }

    @Test
    @SneakyThrows
    void reportsTheOriginalIncludedArchiveField(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive("else.txt", new byte[0]);
        Files.createDirectories(root.resolve("bibliography"));
        Files.writeString(root.resolve("bibliography/entry.adoc"), entry("else.txt"));
        SourceReading reading = workspace.reading("include::../bibliography/entry.adoc[]\n", Language.ENGLISH);
        Finding finding = new FileExists(reading.repository()).findings(reading.parsed()).getFirst();
        assertEquals(Path.of("bibliography/entry.adoc"), finding.span().path());
        assertEquals(5, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
    }

    @Test
    void usesNormalizedValidatedPathsForGitPinning(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        SourceReading reading = workspace.reading(
            entry(".adocent/resources/sources/nested/../record.bin"), Language.ENGLISH
        );
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record archive bytes");
        GitAnswer answer = new PinnedSources(reading, new GitState(reading.repository())).answer(GitMode.DRAFT);
        assertEquals(List.of(), answer.unpinned());
        assertEquals(List.of(), answer.lineEndings());
    }

    @Test
    @SneakyThrows
    void rejectsASpecialFileWithoutTryingToReadItsBytes(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        Path file = workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        Files.delete(file);
        Process process = new ProcessBuilder("mkfifo", file.toString()).start();
        assertEquals(0, process.waitFor());
        SourceReading reading = workspace.reading(entry(ArchiveWorkspace.ARCHIVE), Language.ENGLISH);
        assertRejected(reading);
        assertEquals(
            List.of(), new DigestMatches(new ProjectEvidence(reading.repository())).findings(reading.parsed())
        );
    }

    @Test
    void quoteReadersCannotReadAnArchiveOutsideTheSubtree(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive("else.txt", new byte[0]);
        SourceReading reading = workspace.reading(
            entry("else.txt") + "The gate is open.footnote:gate[<<record>>, line 1: \"+The gate is open.+\".]\n",
            Language.ENGLISH
        );
        assertEquals(List.of(), new QuoteEvidence(reading).checks());
    }

    private static String entry(String path) {
        return ArchiveWorkspace.entry("record", path, ArchiveWorkspace.EMPTY_DIGEST);
    }

    private static void assertRejected(SourceReading reading) {
        List<Finding> findings = new FileExists(reading.repository()).findings(reading.parsed());
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains(" .adocent/resources/sources/ "));
        assertEquals(10, findings.getFirst().span().startLine());
    }
}
