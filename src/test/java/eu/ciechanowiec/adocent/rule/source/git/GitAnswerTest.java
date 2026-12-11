package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What version control says about a document and its sources is read once and handed to the rule
 * about the state the document is in: a committed document with an untracked source is reported
 * as pinned with one source unpinned. A failed Git read cannot establish pinning.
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
        assertTrue(pinning.commit().isPresent());
        assertEquals(1, pinning.reported(GitMode.PINNED).size());
        assertTrue(pinning.reported(GitMode.DRAFT).isEmpty());
    }

    @Test
    void failsWhenTheDeclaredRepositoryCannotAnswer(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root).reading(DOCUMENT);
        assertThrows(FailedRunException.class, () -> GitAnswer.of(reading));
    }
}
