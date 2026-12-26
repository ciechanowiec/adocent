package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Synthetic measurements retain decimal notation without inventing or hiding integer counts.
 */
class InferencePrefixDecimalTest {

    private static final String UNSUPPORTED = "47";

    @ParameterizedTest
    @CsvFileSource(resources = "/citation/decimal/passing.csv", numLinesToSkip = 1)
    void acceptsMeasurementsAndSupportedCountsWithoutChangingQuotedEvidence(
        Language language,
        String claim,
        String quote,
        @TempDir Path root
    ) {
        ParsedDocument parsed = parsed(root, language, claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(
            quote, new CitationReading(parsed).citations().getFirst().items().getFirst().quote().orElseThrow()
        );
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation/decimal/failing.csv", numLinesToSkip = 1)
    void reportsAnUnsupportedIntegerAtItsOriginalColumnBesideMeasurements(
        Language language,
        String claim,
        String quote,
        @TempDir Path root
    ) {
        List<Finding> findings = new InferencePrefix().findings(parsed(root, language, claim, quote));
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertTrue(finding.message().contains('"' + UNSUPPORTED + '"'), finding.message());
        assertEquals(claim.indexOf(UNSUPPORTED) + 1, finding.span().startColumn());
    }

    private static ParsedDocument parsed(Path root, Language language, String claim, String quote) {
        return new CitationWorkspace(root, language).parsed(
            """
                = Laboratory Notes

                %s.footnote:measurement[<<record>>, row: "+%s+".]

                [[sources]]
                == Sources

                . [[record,Laboratory Record]]_Laboratory Record_
                [horizontal.source-fields]
                Type:: Report
                """.formatted(claim, quote)
        );
    }
}
