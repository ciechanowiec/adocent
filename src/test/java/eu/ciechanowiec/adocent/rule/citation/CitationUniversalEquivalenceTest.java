package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Synthetic scope claims and quotations exercise all four English and Polish language pairs.
 */
@ParameterizedClass
@MethodSource("languages")
class CitationUniversalEquivalenceTest {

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

    CitationUniversalEquivalenceTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @ParameterizedTest
    @CsvFileSource(
        resources = {
            "/citation-universals/equivalent.csv", "/citation-absence/equivalent.csv",
            "/citation-superlatives/equivalent.csv", "/citation-ability/equivalent.csv"
        }, numLinesToSkip = 1
    )
    void acceptsSharedScopesAndPreservesSourceWording(String english, String polish) {
        String claim = text(this.claimLanguage, english, polish);
        String quote = text(this.quoteLanguage, english, polish);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed), claim + " / " + quote);
        assertEquals(List.of(), new Overreach().findings(parsed), claim + " / " + quote);
        assertTrue(parsed.document().source().text().contains("\"+" + quote + "+\""));
    }

    @ParameterizedTest
    @CsvFileSource(
        resources = {
            "/citation-universals/mismatched.csv", "/citation-absence/mismatched.csv",
            "/citation-superlatives/mismatched.csv", "/citation-ability/mismatched.csv"
        }, numLinesToSkip = 1
    )
    void retainsUnsupportedScopeClaims(
        String englishClaim, String polishClaim, String englishQuote, String polishQuote
    ) {
        String claim = text(this.claimLanguage, englishClaim, polishClaim);
        String quote = text(this.quoteLanguage, englishQuote, polishQuote);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(1, new InferencePrefix().findings(parsed).size(), claim + " / " + quote);
        assertEquals(1, new Overreach().findings(parsed).size(), claim + " / " + quote);
    }

    @Test
    void equatesEachAndEveryWithinTheSameUniversalGroup() {
        String claim = text(this.claimLanguage, "Each panel fits.", "Każdy panel pasuje.");
        String quote = text(this.quoteLanguage, "Every panel fits.", "Każdy panel pasuje.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(claim, quote)));
        assertEquals(List.of(), new Overreach().findings(this.cited(claim, quote)));
    }

    @ParameterizedTest
    @CsvFileSource(
        resources = {"/citation-superlatives/synonyms.csv", "/citation-ability/synonyms.csv"}, numLinesToSkip = 1
    )
    void acceptsEquivalentScopes(String englishClaim, String polishClaim, String englishQuote, String polishQuote) {
        String claim = text(this.claimLanguage, englishClaim, polishClaim);
        String quote = text(this.quoteLanguage, englishQuote, polishQuote);
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(claim, quote)));
        assertEquals(List.of(), new Overreach().findings(this.cited(claim, quote)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Inspect every valve first.|Najpierw sprawdź każdy zawór.|Inspect each valve first.",
            "The largest panel fits.|Największy panel pasuje.|The biggest panel fits.",
            "The smallest panel fits.|Najmniejszy panel pasuje.|The smallest panel fits.",
            "The fastest runner arrived.|Najszybszy biegacz przybył.|The quickest runner arrived.",
            "The slowest runner arrived.|Najwolniejszy biegacz przybył.|The slowest runner arrived.",
            "Anyone can open the box.|Każdy może otworzyć pudełko.|The box can be opened by anybody.",
            "The bell can be rung by anybody.|Każdy może zadzwonić dzwonkiem.|Anyone can ring the bell."
        }
    )
    void preservesSharedScopesAcrossNamedFootnoteReuse(String englishClaim, String polish, String englishQuote) {
        String claim = text(this.claimLanguage, englishClaim, polish);
        String quote = text(this.quoteLanguage, englishQuote, polish);
        ParsedDocument parsed = this.parsed(
            claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]\n\n"
                + claim + "footnote:proof[]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void combinesIndependentScopesFromAdjacentQuotedItems() {
        String claim = text(this.claimLanguage, "Every lamp has all covers.", "Każda lampa ma wszystkie osłony.");
        String first = text(this.quoteLanguage, "Each lamp", "Każda lampa");
        String second = text(this.quoteLanguage, "All covers", "Wszystkie osłony");
        ParsedDocument parsed = this.parsed(
            claim + "footnote:proof[<<record>>, row: \"+" + first
                + "+\"; <<record>>, row: \"+" + second + "+\".]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void combinesDifferentRankingsFromAdjacentQuotedItems() {
        String claim = text(
            this.claimLanguage, "The largest and smallest panels fit.", "Największy i najmniejszy panel pasują."
        );
        String first = text(this.quoteLanguage, "The biggest panel fits.", "Największy panel pasuje.");
        String second = text(this.quoteLanguage, "The smallest panel fits.", "Najmniejszy panel pasuje.");
        ParsedDocument parsed = this.parsed(
            claim + "footnote:proof[<<record>>, row: \"+" + first
                + "+\"; <<record>>, row: \"+" + second + "+\".]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void preservesOtherLanguageSpecificScopes() {
        String claim = text(this.claimLanguage, "Only the lamp works.", "Tylko lampa działa.");
        String quote = text(this.quoteLanguage, "Only the lamp works.", "Tylko lampa działa.");
        int expected = this.claimLanguage == this.quoteLanguage ? 0 : 1;
        assertEquals(expected, new InferencePrefix().findings(this.cited(claim, quote)).size());
        assertEquals(expected, new Overreach().findings(this.cited(claim, quote)).size());
    }

    @ParameterizedTest
    @CsvSource({"each,każdy", "none,żaden", "nothing,nic", "largest,największy", "slowest,najwolniejszy"})
    void doesNotReadCodeLabelsAsAuthoredUniversals(String english, String polish) {
        String claim = text(
            this.claimLanguage, "The label is `%s`.".formatted(english), "Etykieta to `%s`.".formatted(polish)
        );
        String quote = text(this.quoteLanguage, "The label exists.", "Etykieta istnieje.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(claim, quote)));
        assertEquals(List.of(), new Overreach().findings(this.cited(claim, quote)));
    }

    @Test
    void preservesAbsenceAcrossNamedFootnoteReuse() {
        String claim = text(this.claimLanguage, "None of the panels moved.", "Żaden panel się nie poruszył.");
        String quote = text(this.quoteLanguage, "Nothing moved.", "Nic się nie poruszyło.");
        ParsedDocument parsed = this.parsed(
            claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]\n\n"
                + claim + "footnote:proof[]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void retainsUnsupportedSuperlatives() {
        String claim = text(this.claimLanguage, "The largest panel fits.", "Największy panel pasuje.");
        String quote = text(this.quoteLanguage, "The panel fits.", "Panel pasuje.");
        assertEquals(1, new InferencePrefix().findings(this.cited(claim, quote)).size());
        assertEquals(1, new Overreach().findings(this.cited(claim, quote)).size());
    }

    @Test
    void acceptsOrdinaryWordsWithoutAScopeSignal() {
        String claim = text(this.claimLanguage, "The tenant arrived first.", "Najemca przybył najpierw.");
        String quote = text(this.quoteLanguage, "The visitor arrived.", "Gość przybył.");
        assertEquals(List.of(), new InferencePrefix().findings(this.cited(claim, quote)));
        assertEquals(List.of(), new Overreach().findings(this.cited(claim, quote)));
    }

    private ParsedDocument cited(String claim, String quote) {
        return this.parsed(claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]");
    }

    private ParsedDocument parsed(String body) {
        return new CitationWorkspace(this.root, this.claimLanguage).parsed("= Lamps\n\n" + body + SOURCES);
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
