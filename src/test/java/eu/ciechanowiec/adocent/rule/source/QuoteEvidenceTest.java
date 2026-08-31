package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Citation markup escapes that are not characters of the quoted source wording.
 */
class QuoteEvidenceTest {

    @Test
    @SneakyThrows
    void removesTheFootnoteEscapeFromAQuotedClosingBracket(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.txt");
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, "array['key']");
        String document = """
            = Notes

            The array carries a key.footnote:key[<<copy>>, line 1: "+array['key'\\]+".]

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
        List<QuoteOutcome> outcomes = new QuoteEvidence(new SourceWorkspace(workspace).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes);
    }
}
