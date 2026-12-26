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
 * A whole amount of money in quoted evidence supports the same amount in a claim, whatever notation
 * the source groups and closes it with.
 */
class InferencePrefixAmountTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/citation/amount/passing.csv", numLinesToSkip = 1)
    void acceptsAnAmountTheQuoteWritesInAnotherNotation(
        Language language,
        String claim,
        String quote
    ) {
        ParsedDocument parsed = this.parsed(language, claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(
            quote, new CitationReading(parsed).citations().getFirst().items().getFirst().quote().orElseThrow()
        );
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation/amount/failing.csv", numLinesToSkip = 1)
    void reportsAnAmountTheQuoteDoesNotStateAsAWholeAmountOfMoney(
        Language language,
        String claim,
        String quote,
        String unsupported
    ) {
        List<Finding> findings = new InferencePrefix().findings(this.parsed(language, claim, quote));
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertTrue(finding.message().contains('"' + unsupported + '"'), finding.message());
        assertEquals(claim.indexOf(unsupported) + 1, finding.span().startColumn());
    }

    private ParsedDocument parsed(Language language, String claim, String quote) {
        return new CitationWorkspace(this.root, language).parsed(
            """
                = Payment Notes

                %s.footnote:payment[<<record>>, row: "+%s+".]

                [[sources]]
                == Sources

                . [[record,Payment Record]]_Payment Record_
                [horizontal.source-fields]
                Type:: Report
                """.formatted(claim, quote)
        );
    }
}
