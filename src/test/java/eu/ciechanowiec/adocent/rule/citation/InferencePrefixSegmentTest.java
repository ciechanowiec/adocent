package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Citation footnotes that collectively support one claim segment.
 */
class InferencePrefixSegmentTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[files,Files]]_Files_
        [horizontal.source-fields]
        Type:: Report

        . [[database,Database]]_Database_
        [horizontal.source-fields]
        Type:: Report

        . [[log,Log]]_Log_
        [horizontal.source-fields]
        Type:: Report
        """;

    @Test
    void combinesTheQuotesOfAdjacentDirectCitations(@TempDir Path workspace) {
        String line = "There are 25 directories and 23 plugins."
            + "footnote:dirs[<<files>>, rows: \"+25 directories+\".]"
            + "footnote:plugins[<<database>>, rows: \"+23 plugins+\".]";
        String document = notes(line);
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAnInferenceMarkerOnAnAdjacentCitation(@TempDir Path workspace) {
        String line = "One error recurs across 288 entries."
            + "footnote:error[<<log>>, row: \"+the recurring error+\".]"
            + "footnote:count[Inferred from: <<log>>, matching rows: \"+288 entries+\".]";
        String document = notes(line);
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void reportsASignalMissingFromAllAdjacentQuotes(@TempDir Path workspace) {
        String line = "There are 25 directories and 23 plugins."
            + "footnote:dirs[<<files>>, rows: \"+25 directories+\".]"
            + "footnote:plugins[<<database>>, rows: \"+22 plugins+\".]";
        String document = notes(line);
        assertEquals(
            List.of(
                "The claim states \"23\", which no quote the footnote cites states, so the claim "
                    + "is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    @Test
    void combinesTheQuotesOfAdjacentReuses(@TempDir Path workspace) {
        String document = """
            = Notes

            The file list has 25 directories.footnote:dirs[<<files>>, rows: "+25 directories+".]

            The database has 23 plugins.footnote:plugins[<<database>>, rows: "+23 plugins+".]

            The snapshots carry 25 directories and 23 plugins.footnote:dirs[]footnote:plugins[]
            """;
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void carriesAnInferenceClassificationThroughAReuse(@TempDir Path workspace) {
        String document = """
            = Notes

            The log holds 288 matching entries.footnote:count[Inferred from: <<log>>, rows: "+matching entries+".]

            The same log still holds 288 entries.footnote:count[]
            """;
        assertEquals(List.of(), raised(workspace, document));
    }

    private static List<String> raised(Path workspace, String document) {
        return new CitationWorkspace(workspace).raised(document + SOURCES, new InferencePrefix());
    }

    private static String notes(String line) {
        return "= Notes%n%n%s%n".formatted(line);
    }
}
