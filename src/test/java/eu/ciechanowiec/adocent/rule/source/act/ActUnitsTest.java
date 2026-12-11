package eu.ciechanowiec.adocent.rule.source.act;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.notation.LegalLocator;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Statutory scopes retain their physical boundaries, ambiguity and superscript identity.
 */
class ActUnitsTest {

    private static final String ARTICLE_PARAGRAPH = "art. 1 § 1";

    private static final String ACT = """
        Front matter refers to Art. 99. It opens no article.
        Art. 21^2^. § 1. The board represents the company.
        Continuation across the page.
        § 1^1^. The representative signs.
        § 2. The director signs.
        Art. 212. § 1. The ordinary article applies.
        § 2. The board represents the company.
        Art. 213. 1. The rules apply:
        1) the first point;
        a) the first letter;
        b) the second letter;
        2) the second point.
        2. The last paragraph.
        """;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "art. 21^2^|The board represents the company.",
            "art. 21^2^ § 1|The board represents the company. Continuation across the page.",
            "art. 21^2^ § 1^1^|The representative signs.", "art. 212 § 1|The ordinary article applies.",
            "art. 213 ust. 1 pkt 1 lit. b|the second letter;", "art. 213 ust. 1 pkt 2|the second point.",
            "art. 213 ust. 2|The last paragraph.", "art. 21^2^ i 212 § 2|The board represents the company."
        }
    )
    void acceptsOnlyTheSelectedArticleAndNestedUnit(String locator, String quote) {
        assertEquals(Optional.empty(), fault(ACT, locator, quote));
    }

    @Test
    void namesTheActualProvisionWhenTheSameQuoteOccursElsewhere() {
        assertEquals(
            Optional.of(
                "The quote is not in art. 21^2^ § 2 of \"act.pdf\", but in art. 21^2^ § 1 and art. 212 § 2"
            ), fault(ACT, "art. 21^2^ § 2", "The board represents the company.")
        );
    }

    @Test
    void refusesAQuoteCrossingTheRequestedUnitBoundary() {
        assertTrue(
            fault(ACT, "art. 21^2^ § 1", "Continuation across the page. § 1^1^. The representative signs.")
                .orElseThrow().contains("but in art. 21^2^")
        );
    }

    @Test
    void continuesArticlesAcrossPageBreaksWithoutTreatingInlineReferencesAsHeadings() {
        String text
            = "Art. 1. First page refers to Art. 2. A reference.\fSecond page continues.\nArt. 2. Next article.";
        assertEquals(Optional.empty(), fault(text, "art. 1", "A reference. Second page continues."));
        assertTrue(fault(text, "art. 2", "Second page continues.").orElseThrow().contains("but in art. 1"));
        assertTrue(
            fault(text, "art. 1", "Second page continues. Art. 2. Next article.").orElseThrow()
                .contains("no established unit carries it whole")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"art. 1-3", "art. 1, 2 i 3", "art. 1 oraz 2 lub 3", "art. 1 and 2 or 3",
            "art. 1[U+00A0]-[U+00A0]3"}
    )
    void acceptsAWholeContiguousSelectionIncludingItsBoundaries(@ConvertWith(CodePointText.class) String locator) {
        assertEquals(
            Optional.empty(), fault(
                "Art. 1. Alpha.\nArt. 2. Beta.\nArt. 3. Gamma.", locator,
                "Alpha. Art. 2. Beta. Art. 3. Gamma."
            )
        );
    }

    @Test
    void neverJoinsDisjointSelectionsOrInventsMissingEndpoints() {
        String text = "Art. 1. Alpha.\nArt. 2. Gap.\nArt. 3. Gamma.";
        assertTrue(fault(text, "art. 1 i 3", "Alpha. Art. 2. Gap. Art. 3. Gamma.").isPresent());
        assertTrue(fault(text, "art. 1 i 3", "Alpha. Gamma.").isPresent());
        assertTrue(fault(text, "art. 3-1", "Gamma.").orElseThrow().contains("backwards"));
        assertTrue(fault(text, "art. 1-4", "Alpha.").orElseThrow().contains("no reliable heading"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"art. 1", ARTICLE_PARAGRAPH, "art. 1-2", "art. 1 i 2"})
    void refusesDuplicateArticlesEvenWhenOnlyOneOccurrenceContainsTheQuote(String locator) {
        String text = "Art. 1. § 1. Quoted amendment.\nArt. 1. § 1. Actual provision.\nArt. 2. End.";
        assertTrue(fault(text, locator, "Actual provision.").orElseThrow().contains("ambiguous"));
    }

    @Test
    void refusesAmbiguousIntermediateRangeUnitsAndOmittedParents() {
        String repeated = "Art. 1. First.\nArt. 2. Quoted.\nArt. 2. Actual.\nArt. 3. Last.";
        assertTrue(fault(repeated, "art. 1-3", "Actual.").orElseThrow().contains("ambiguous"));
        String nested = "Art. 1. § 1. 1. First.\n§ 2. 1. Second.\n2. Last.";
        assertTrue(fault(nested, "art. 1 ust. 1", "First.").orElseThrow().contains("ambiguous"));
        String separate = "Art. 1. § 1. 1. First.\n§ 2. 2. Last.";
        assertTrue(fault(separate, "art. 1 ust. 1-2", "First.").orElseThrow().contains("unnamed enclosing"));
    }

    @Test
    void readsTheOtherDeclaredUnitLevelsAndCountsDashBoundaries() {
        String text = "Art. 1. 1. 1) ppkt a) lit. b) Entries:\n- first entry;\n- second entry.\nArt. 2. End.";
        assertEquals(Optional.empty(), fault(text, "art. 1 ust. 1 pkt 1 ppkt a lit. b tiret drugie", "second entry."));
        assertTrue(fault(text, "art. 1 tiret pierwsze", "second entry.").isPresent());
        assertEquals(
            Optional.empty(), fault("Article 1\nzd. 1. First.\nzd. 2. Second.", "art. 1 zd. drugie", "Second.")
        );
        assertEquals(Optional.empty(), fault("Artykuł 1\nThe article applies.", "art. 1", "The article applies."));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "The first sentence applies. The next sentence differs.|The next sentence differs.",
            "Pierwsze zdanie obowiązuje. Drugie zdanie jest inne.|Drugie zdanie jest inne."
        }
    )
    void numbersUnambiguousLeafSentencesInEitherSourceLanguage(String body, String quote) {
        assertEquals(Optional.empty(), fault("Art. 1. § 1. " + body, "art. 1 § 1 zd. drugie", quote));
        assertTrue(
            fault("Art. 1. § 1. " + body, "art. 1 § 1 zd. 1", quote).orElseThrow()
                .contains("but in art. 1 § 1 zd. 2")
        );
        assertTrue(
            fault("Art. 1. § 1. " + body, "art. 1 zd. 2", quote).orElseThrow()
                .contains("no reliable heading or boundary")
        );
    }

    @Test
    void reportsLanguageDependentSentenceBoundariesWithoutGuessing() {
        String text = "Art. 1. Wskazano art. 2. Przepis obowiązuje.";
        assertTrue(
            fault(text, "art. 1 zd. 2", "Przepis obowiązuje.").orElseThrow()
                .contains("no reliable heading or boundary")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"[U+2003][U+2003]", "[U+00A0][U+00A0]", "\n\t\n"})
    void preservesSentenceOffsetsAcrossRepeatedUnicodeWhitespace(@ConvertWith(CodePointText.class) String whitespace) {
        String body = "First sentence." + whitespace + "Second sentence.";
        assertEquals(Optional.empty(), fault("Art. 1. " + body, "art. 1 zd. 2", "Second sentence."));
        assertTrue(fault("Art. 1. " + body, "art. 1 zd. 1", "Second sentence.").isPresent());
        assertTrue(fault("Art. 1. " + body, "art. 1 zd. 1", body).isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Art. 2.. Neighbor", "§2. Neighbor"})
    void stopsThePreviousScopeAtAnUnresolvedHeading(String heading) {
        String text = "Art. 1. § 1. First provision.\n" + heading + " carries a different provision.";
        assertEquals(Optional.empty(), fault(text, ARTICLE_PARAGRAPH, "First provision."));
        assertTrue(fault(text, ARTICLE_PARAGRAPH, "carries a different provision.").isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ust.2. Neighbor", "(2) Neighbor"})
    void preservesEnclosingUnitsWhenOnlyASubunitHeadingIsUncertain(String heading) {
        String text = "Art. 1. § 1. ust. 1. First.\n" + heading + " carries another subunit.";
        assertTrue(fault(text, "art. 1 § 1 ust. 1", "carries another subunit.").isPresent());
        assertEquals(Optional.empty(), fault(text, ARTICLE_PARAGRAPH, "carries another subunit."));
    }

    @Test
    void keepsWrappedArticleAndParagraphReferencesInsideTheCurrentProvision() {
        String text = """
            Art. 1. § 1. This rule refers to
            art. 210 and other rules; the text of
            § 2 does not apply here. The current provision continues.
            § 2. A new provision.\
            """;
        assertEquals(Optional.empty(), fault(text, ARTICLE_PARAGRAPH, "§ 2 does not apply here."));
        assertEquals(Optional.empty(), fault(text, ARTICLE_PARAGRAPH, "The current provision continues."));
        assertTrue(fault(text, ARTICLE_PARAGRAPH, "A new provision.").isPresent());
    }

    @Test
    void readsBareMarkersOnTheirOwnLinesAndAdjacentSuperscriptRuns() {
        String text = """
            Art. 300^9^^7^. 1.
            1)
            First point.
            a)
            First letter.
            b)
            Second letter.
            2)
            Second point.
            -
            First dash.
            -
            Second dash.\
            """;
        assertEquals(Optional.empty(), fault(text, "art. 300^97^ ust. 1 pkt 1 lit. b", "Second letter."));
        assertEquals(Optional.empty(), fault(text, "art. 300^97^ ust. 1 pkt 2 tiret drugie", "Second dash."));
        assertTrue(fault(text, "art. 300^97^ ust. 1 pkt 1", "Second point.").isPresent());
    }

    @Test
    void keepsInsertedHeadingsDistinctFromFlattenedNumbers() {
        assertTrue(fault(ACT, "art. 212 § 1", "The board represents the company.").isPresent());
        assertTrue(fault(ACT, "art. 21^2^ § 11", "The representative signs.").isPresent());
        assertEquals(Optional.empty(), fault("Art. 21². § 1¹. Preserved.", "art. 21^2^ § 1^1^", "Preserved."));
    }

    private static Optional<String> fault(String source, String locator, String quote) {
        return ActUnits.of(source).fault(
            LegalLocator.read(locator).orElseThrow(),
            SourceLines.of(quote).collapsed(), locator, "act.pdf"
        ).map(worded -> worded.in(Language.ENGLISH));
    }
}
