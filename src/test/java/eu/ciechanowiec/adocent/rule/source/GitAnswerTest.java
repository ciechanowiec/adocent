package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What version control says about a document and its sources is read once and handed to the rule
 * about the state the document is in: a committed document with an untracked source is reported
 * as pinned with one source unpinned, and a document under no version control has nothing to
 * report to either rule.
 */
class GitAnswerTest {

    private static final String ARCHIVE = ".adocent/resources/sources/source.txt";

    private static final String DOCUMENT = """
        = Notes

        The period is stated.footnote:key[<<copy>>.]

        [[sources]]
        == Sources

        . [[copy,Source Copy]]_Source Copy_
        [horizontal.source-fields]
        Title:: Source copy
        Type:: System output
        System:: Test fixture
        Archived as:: `.adocent/resources/sources/source.txt`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    @Test
    @SneakyThrows
    void reportsAnUntrackedSourceOfACommittedDocumentAsPinned(@TempDir Path root) {
        Path archive = root.resolve(ARCHIVE);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, "The source.");
        SourceReading reading = new SourceWorkspace(root).reading(DOCUMENT);
        new GitCommand(root).said("init", "-q");
        new GitCommand(root).said("add", "--", reading.document().input().toString());
        new GitCommand(root).said("commit", "-q", "-m", "The document as it stands");
        GitAnswer pinning = GitAnswer.of(reading);
        assertEquals(GitMode.PINNED, pinning.mode());
        assertEquals(1, pinning.reported(GitMode.PINNED).size());
        assertTrue(pinning.reported(GitMode.DRAFT).isEmpty());
    }

    @Test
    void reportsNothingOutsideVersionControl(@TempDir Path root) {
        GitAnswer pinning = GitAnswer.of(new SourceWorkspace(root).reading(DOCUMENT));
        assertEquals(GitMode.NONE, pinning.mode());
        assertTrue(pinning.reported(GitMode.PINNED).isEmpty());
        assertTrue(pinning.reported(GitMode.DRAFT).isEmpty());
    }
}
