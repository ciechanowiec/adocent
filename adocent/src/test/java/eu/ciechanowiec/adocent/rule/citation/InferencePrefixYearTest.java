package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Equivalent Polish year notation in the supplied synthetic library plan.
 */
class InferencePrefixYearTest {

    private static final String CLAIM = "Remont biblioteki zaplanowano na %s";

    @ParameterizedTest
    @ValueSource(strings = {"2031r.", "2031 r.", "2031 rok"})
    void acceptsEquivalentYearNotationWithoutChangingTheQuote(String year, @TempDir Path root) {
        String quote = CLAIM.formatted(year);
        ParsedDocument parsed = parsed(root, "2031 rok", quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(
            quote, new CitationReading(parsed).citations().getFirst().items().getFirst().quote().orElseThrow()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"2032 rok", "2032r.", "2032 r."})
    void reportsADifferentYearAtItsOriginalSourceColumn(String year, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, year, CLAIM.formatted("2031r."));
        List<Finding> findings = new InferencePrefix().findings(parsed);
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertTrue(finding.message().contains("\"2032\""), finding.message());
        assertEquals(CLAIM.formatted("").length() + 1, finding.span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2031rpm", "2031r", "2031r.foo", "ID2031r.", "ID-2031r.", "2031r.2", "2031r.-ID"})
    void doesNotReadIdentifiersOrArbitrarySuffixesAsYearEvidence(String identifier, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, "2031 rok", CLAIM.formatted(identifier));
        assertEquals(1, new InferencePrefix().findings(parsed).size());
    }

    @Test
    void preservesColumnsAfterAnAbbreviatedYear(@TempDir Path root) {
        String claim = "2031r. oraz 2032 rok";
        List<Finding> findings = new InferencePrefix().findings(parsed(root, claim, CLAIM.formatted("2031r.")));
        assertEquals(1, findings.size());
        assertEquals(CLAIM.formatted("2031r. oraz ").length() + 1, findings.getFirst().span().startColumn());
    }

    private static ParsedDocument parsed(Path root, String year, String quote) {
        String claim = CLAIM.formatted(year);
        return new CitationWorkspace(root).parsed(
            """
                = Notes

                %sfootnote:plan[<<source>>, line 1: "+%s+".]

                [[sources]]
                == Sources

                . [[source,Source]]_Source_
                [horizontal.source-fields]
                Type:: Report
                """.formatted(claim.endsWith(".") ? claim : claim + ".", quote)
        );
    }
}
