package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Written forms that preserve the identity of an integer count.
 */
class InferencePrefixNumericFormTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[source,Source]]_Source_
        [horizontal.source-fields]
        Type:: Report
        """;

    @Test
    void normalizesGroupingSeparatorsBeforeComparingCounts(@TempDir Path workspace) {
        String document = cited("The account records 412,806 visitors", "412806 visitors");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void reportsAGroupedCountMissingFromTheQuote(@TempDir Path workspace) {
        String document = cited("The account records 412,806 visitors", "412805 visitors");
        assertEquals(
            List.of(
                "The claim states \"412,806\", which no quote the footnote cites states, so the "
                    + "claim is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    @Test
    void acceptsAnIntegerBeforeSentencePunctuation(@TempDir Path workspace) {
        String document = cited("The report appears in Schedule 1", "The report appears in Schedule 1.");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAnIntegerInAHyphenatedModifier(@TempDir Path workspace) {
        String document = cited("The browser pauses for 5 seconds", "a 5-second pause");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAByteUnitWithOrWithoutSpacing(@TempDir Path workspace) {
        String document = cited("The cap is 24 GB", "the cap is 24GB");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void reportsADifferentByteQuantity(@TempDir Path workspace) {
        String document = cited("The cap is 24 GB", "the cap is 23GB");
        assertEquals(
            List.of(
                "The claim states \"24\", which no quote the footnote cites states, so the claim "
                    + "is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    private static String cited(String claim, String quote) {
        return "= Notes%n%n%s.footnote:evidence[<<source>>, row: \"+%s+\".]%n".formatted(claim, quote);
    }

    private static List<String> raised(Path workspace, String document) {
        return new CitationWorkspace(workspace).raised(document + SOURCES, new InferencePrefix());
    }
}
