package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The narrow quote-less form permitted for visual evidence from an image.
 */
class InferencePrefixVisualEvidenceTest {

    private static final String IMAGE = """
        . [[image,Database Image]]_Database Image_
        [horizontal.source-fields]
        Title:: Database row
        Type:: Image
        Depicts:: The database and its displayed size
        Archived as:: `.adocent/resources/sources/database.png`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    private static final String SYSTEM_OUTPUT = """
        . [[output,Database Output]]_Database Output_
        [horizontal.source-fields]
        Title:: Database output
        Type:: System output
        System:: Database
        Archived as:: `.adocent/resources/sources/database.txt`
        SHA-256:: `+bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb+`
        """;

    @Test
    void leavesAClaimSupportedOnlyByAnUnquotedImageToItsVisualEvidence(@TempDir Path workspace) {
        String document = document(
            "The database is 159 MB.footnote:database[<<image>>, the database row.]",
            IMAGE
        );
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void rejectsAnUnquotedSourceThatIsNotAnImage(@TempDir Path workspace) {
        String document = document(
            "The database is 159 MB.footnote:database[<<output>>, the database row.]",
            SYSTEM_OUTPUT
        );
        assertEquals(
            List.of(
                "The claim states \"159\", which no quote the footnote cites states, so the claim "
                    + "is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    @Test
    void keepsMixedQuotedAndVisualEvidenceComparable(@TempDir Path workspace) {
        String claim = "The run performs 12 checks.footnote:checks[<<output>>, row: \"+11 checks+\".]"
            + "footnote:screen[<<image>>, the check-count region.]";
        String document = document(claim, SYSTEM_OUTPUT + System.lineSeparator() + IMAGE);
        assertEquals(
            List.of(
                "The claim states \"12\", which no quote the footnote cites states, so the claim "
                    + "is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    private static String document(String claim, String entries) {
        return "= Notes%n%n%s%n%n[[sources]]%n== Sources%n%n%s%n".formatted(claim, entries);
    }

    private static List<String> raised(Path workspace, String document) {
        return new CitationWorkspace(workspace).raised(document, new InferencePrefix());
    }
}
