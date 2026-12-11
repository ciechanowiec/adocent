package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.ArchiveWorkspace;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.extraction.ExtractedText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Recorded hashes bind raw bytes independently of metadata, extracted text and other entries.
 */
class DigestMatchesTest {

    private static final int DIGEST_LINE = 11;

    private static final int SECOND_DIGEST_LINE = 18;

    private static final String ORIGINAL = "first";

    private static final String REPLACEMENT = "other";

    @ParameterizedTest
    @EnumSource(Language.class)
    void comparesEmptyTextAndBinaryBytesInBothLanguages(Language language, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        List<byte[]> contents = List.of(new byte[0], bytes(ORIGINAL), HexFormat.of().parseHex("00ff0180"));
        for (byte[] content : contents) {
            workspace.archive(ArchiveWorkspace.ARCHIVE, content);
            SourceReading matching = workspace.reading(entry(digest(content).toUpperCase(Locale.ROOT)), language);
            assertEquals(List.of(), findings(matching));
            SourceReading mismatching = workspace.reading(entry(ArchiveWorkspace.WRONG_DIGEST), language);
            List<Finding> found = findings(mismatching);
            assertEquals(1, found.size());
            assertEquals(DIGEST_LINE, found.getFirst().span().startLine());
            assertEquals(1, found.getFirst().span().startColumn());
            assertEquals(Path.of("documents/notes.adoc"), found.getFirst().span().path());
            assertTrue(found.getFirst().message().contains(digest(content)));
        }
    }

    @Test
    @SneakyThrows
    void rejectsChangedBytesWithTheSameSizeAndModificationTimeAfterCachedExtraction(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        Path file = workspace.archive(ArchiveWorkspace.ARCHIVE, bytes(ORIGINAL));
        SourceReading reading = workspace.reading(entry(digest(bytes(ORIGINAL))), Language.ENGLISH);
        RecognitionCache cache = new RecognitionCache(reading.repository());
        assertEquals(ORIGINAL, new ExtractedText(file, cache).read().text().orElseThrow());
        assertEquals(List.of(), findings(reading));
        FileTime modified = Files.getLastModifiedTime(file);
        Files.write(file, bytes(REPLACEMENT));
        Files.setLastModifiedTime(file, modified);
        assertEquals(bytes(ORIGINAL).length, Files.size(file));
        assertEquals(modified, Files.getLastModifiedTime(file));
        assertEquals(1, findings(reading).size());
        Files.write(file, bytes(ORIGINAL));
        assertEquals(List.of(), findings(reading));
    }

    @Test
    void rejectsAOneByteChange(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, bytes(ORIGINAL));
        SourceReading reading = workspace.reading(entry(digest(bytes(ORIGINAL))), Language.ENGLISH);
        workspace.archive(ArchiveWorkspace.ARCHIVE, bytes("First"));
        assertEquals(1, findings(reading).size());
    }

    @Test
    void checksEveryEntryEvenWhenTheyShareOneArchive(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        String correct = ArchiveWorkspace.entry("correct", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.EMPTY_DIGEST);
        String wrong = ArchiveWorkspace.entry("wrong", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.WRONG_DIGEST);
        String another = ArchiveWorkspace.entry("another", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.EMPTY_DIGEST);
        SourceReading reading = workspace.reading(correct + wrong + another, Language.ENGLISH);
        List<Finding> found = findings(reading);
        assertEquals(1, found.size());
        assertEquals(SECOND_DIGEST_LINE, found.getFirst().span().startLine());
        assertEquals(List.of(), findings(workspace.reading(correct + another, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "xyz", "abcd", "unknown", "+00+"})
    void leavesMalformedDigestsToTheFieldSchema(String malformed, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        SourceReading reading = workspace.reading(entry(malformed), Language.ENGLISH);
        assertEquals(List.of(), findings(reading));
        List<Finding> schema = new FieldSchema(reading.repository()).findings(reading.parsed());
        assertEquals(1, schema.size());
        assertEquals(DIGEST_LINE, schema.getFirst().span().startLine());
    }

    @Test
    void leavesMissingFieldsToTheTypeSchema(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        String entries = entry(ArchiveWorkspace.EMPTY_DIGEST).replaceAll("(?m)^SHA-256::.*\\n", "");
        SourceReading reading = workspace.reading(entries, Language.ENGLISH);
        assertEquals(List.of(), findings(reading));
        assertTrue(
            new TypeSchema(reading.repository()).findings(reading.parsed()).stream()
                .anyMatch(finding -> finding.message().contains("SHA-256"))
        );
        SourceReading missingPath = workspace.reading(
            entry(ArchiveWorkspace.EMPTY_DIGEST).replaceAll("(?m)^Archived as::.*\\n", ""), Language.ENGLISH
        );
        assertEquals(List.of(), findings(missingPath));
        assertTrue(
            new TypeSchema(missingPath.repository()).findings(missingPath.parsed()).stream()
                .anyMatch(finding -> finding.message().contains("Archived as"))
        );
    }

    @Test
    @SneakyThrows
    void resolvesIncludedEntriesFromTheRepositoryRootAndReportsTheIncludedDigest(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        Files.createDirectories(root.resolve("bibliography"));
        Path included = root.resolve("bibliography/entry.adoc");
        Files.writeString(included, entry(ArchiveWorkspace.EMPTY_DIGEST));
        assertEquals(
            List.of(), findings(workspace.reading("include::../bibliography/entry.adoc[]\n", Language.POLISH))
        );
        Files.writeString(included, entry(ArchiveWorkspace.WRONG_DIGEST));
        SourceReading reading = workspace.reading("include::../bibliography/entry.adoc[]\n", Language.POLISH);
        List<Finding> found = findings(reading);
        assertEquals(1, found.size());
        assertEquals(Path.of("bibliography/entry.adoc"), found.getFirst().span().path());
        assertEquals(6, found.getFirst().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Type:: Report\nURL:: https://example.invalid/report\nAccessed:: 20 September 2026\n",
            "Request of:: 20 September 2026\nBy:: Author\n",
            "Type:: Report\nNot archived:: Paper copy\n"
        }
    )
    void imposesNoArchiveRequirementsOnOtherClasses(String fields, @TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        SourceReading reading = workspace.reading(
            ". [[record,Record]]_Record_\n[horizontal.source-fields]\nTitle:: Record\n" + fields, Language.ENGLISH
        );
        assertEquals(List.of(), findings(reading));
        assertEquals(List.of(), new FileExists(reading.repository()).findings(reading.parsed()));
        assertEquals(List.of(), new TypeSchema(reading.repository()).findings(reading.parsed()));
    }

    @Test
    void leavesMixedClassesToTheClassSchemaAndDisplayedEntriesOutsideTheRules(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        String archived = entry(ArchiveWorkspace.WRONG_DIGEST);
        SourceReading mixed = workspace.reading(
            archived.strip() + "\nURL:: https://example.invalid/\n", Language.ENGLISH
        );
        assertEquals(List.of(), findings(mixed));
        assertEquals(1, new ClassSchema(mixed.repository()).findings(mixed.parsed()).size());
        SourceReading displayed = workspace.reading(
            "[source,asciidoc]\n----\n" + archived + "----\n", Language.ENGLISH
        );
        assertEquals(List.of(), displayed.entries());
        assertEquals(List.of(), findings(displayed));
        assertEquals(List.of(), new FileExists(displayed.repository()).findings(displayed.parsed()));
    }

    private static List<Finding> findings(SourceReading reading) {
        return new DigestMatches(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private static String entry(String digest) {
        return ArchiveWorkspace.entry("record", ArchiveWorkspace.ARCHIVE, digest);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @SneakyThrows
    private static String digest(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
