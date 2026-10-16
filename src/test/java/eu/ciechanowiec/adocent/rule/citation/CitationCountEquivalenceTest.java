package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Synthetic quotations support matching quantities in all four English and Polish language pairs.
 */
@ParameterizedClass
@MethodSource("languages")
class CitationCountEquivalenceTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    private final Language claimLanguage;

    private final Language quoteLanguage;

    @TempDir
    private Path root;

    CitationCountEquivalenceTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-counts/equivalent.csv", numLinesToSkip = 1)
    void acceptsEqualQuantitiesAndPreservesTheVerbatimQuote(String english, String polish) {
        String claim = text(this.claimLanguage, english, polish);
        String quote = text(this.quoteLanguage, english, polish);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed), claim + " / " + quote);
        assertEquals(List.of(), new Overreach().findings(parsed), claim + " / " + quote);
        assertTrue(parsed.document().source().text().contains("\"+" + quote + "+\""));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-counts/mismatched.csv", numLinesToSkip = 1)
    void retainsDifferentCountsAndUnsupportedScopes(
        String englishClaim, String polishClaim, String englishQuote, String polishQuote
    ) {
        String claim = text(this.claimLanguage, englishClaim, polishClaim);
        String quote = text(this.quoteLanguage, englishQuote, polishQuote);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(1, new InferencePrefix().findings(parsed).size(), claim + " / " + quote);
        assertEquals(1, new Overreach().findings(parsed).size(), claim + " / " + quote);
    }

    @Test
    void acceptsDigitEvidenceForSpelledCountsAndTheReverse() {
        String words = text(this.claimLanguage, "The count is twelve.", "Liczba wynosi dwanaście.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(words, "12")));
        assertEquals(List.of(), new Overreach().findings(this.cited(words, "12")));
        String quote = text(this.quoteLanguage, "The count is twelve.", "Liczba wynosi dwanaście.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited("12.", quote)));
    }

    @Test
    void keepsTheOverreachExclusionForDigitOnlyClaims() {
        ParsedDocument parsed = this.cited("12.", "13");
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void keepsStandaloneOneAsEvidenceWithoutAddingAnAggregateTrigger() {
        String words = text(this.claimLanguage, "One lamp works.", "Jedna lampa działa.");
        String quote = text(this.quoteLanguage, "A lamp works.", "Lampa działa.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(words, quote)));
        assertEquals(List.of(), new Overreach().findings(this.cited(words, quote)));
        String evidence = text(this.quoteLanguage, "one", "jednej");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited("1.", evidence)));
        assertEquals(1, new InferencePrefix().findings(this.cited("2.", evidence)).size());
    }

    @Test
    void doesNotComposeNumbersAcrossDifferentQuotations() {
        String claim = text(this.claimLanguage, "The count is two hundred.", "Liczba wynosi dwieście.");
        String first = text(this.quoteLanguage, "two", "dwa");
        String second = text(this.quoteLanguage, "hundred", "sto");
        String document = "= Counts\n\n" + claim
            + "footnote:proof[<<record>>, row: \"+" + first + "+\"; <<record>>, row: \"+" + second + "+\".]\n";
        ParsedDocument parsed = new CitationWorkspace(this.root, this.claimLanguage).parsed(document + SOURCES);
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(1, new Overreach().findings(parsed).size());
    }

    @Test
    void preservesQuantityIdentityAcrossNamedFootnoteReuse() {
        String claim = text(this.claimLanguage, "The count is twenty-one.", "Liczba wynosi dwadzieścia jeden.");
        String quote = text(this.quoteLanguage, "twenty-one", "dwadzieścia jeden");
        String body = claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]\n\n" + claim + "footnote:proof[]";
        ParsedDocument parsed = new CitationWorkspace(this.root, this.claimLanguage).parsed(
            "= Counts\n\n" + body + SOURCES
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void excludesMonthDatesWithoutRequiringTheirYearsAsCountEvidence() {
        String claim = text(
            this.claimLanguage, "In October 2032 the count was 12.", "W październiku 2032 r. liczba wynosiła 12."
        );
        String quote = text(this.quoteLanguage, "The count was 12.", "Liczba wynosiła 12.");
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void refusesADateYearAsEvidenceForAQuantity() {
        String claim = text(this.claimLanguage, "The count was 2032.", "Liczba wynosiła 2032.");
        String quote = text(
            this.quoteLanguage, "In October 2032 the count was 12.", "W październiku 2032 r. liczba wynosiła 12."
        );
        List<Finding> findings = new InferencePrefix().findings(this.cited(claim, quote));
        assertEquals(1, findings.size());
        assertEquals(claim.indexOf("2032") + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void reportsUnsupportedQuantitiesFollowingCapitalizedVerbs() {
        String claim = text(this.claimLanguage, "Collected 2032 samples.", "Zebrano 2032 próbki.");
        String quote = text(this.quoteLanguage, "Collected 2031 samples.", "Zebrano 2031 próbek.");
        ParsedDocument parsed = this.cited(claim, quote);
        List<Finding> findings = new InferencePrefix().findings(parsed);
        assertEquals(1, findings.size());
        assertEquals(claim.indexOf("2032") + 1, findings.getFirst().span().startColumn());
        assertEquals(claim.indexOf("2032") + "2032".length(), findings.getFirst().span().endColumn());
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void readsQuantityEvidenceAfterCapitalizedVerbsWithoutChangingTheQuote() {
        String claim = text(this.claimLanguage, "The count was 2032.", "Liczba wynosiła 2032.");
        String quote = text(this.quoteLanguage, "Collected 2032 samples.", "Zebrano 2032 próbki.");
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(
            quote, new CitationReading(parsed).citations().getFirst().items().getFirst().quote().orElseThrow()
        );
    }

    private ParsedDocument cited(String claim, String quote) {
        String body = "= Counts\n\n" + claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]\n";
        return new CitationWorkspace(this.root, this.claimLanguage).parsed(body + SOURCES);
    }

    private static String text(Language language, String english, String polish) {
        return language == Language.ENGLISH ? english : polish;
    }

    static Stream<Arguments> languages() {
        return Stream.of(
            Arguments.of(Language.ENGLISH, Language.ENGLISH), Arguments.of(Language.ENGLISH, Language.POLISH),
            Arguments.of(Language.POLISH, Language.ENGLISH), Arguments.of(Language.POLISH, Language.POLISH)
        );
    }
}
