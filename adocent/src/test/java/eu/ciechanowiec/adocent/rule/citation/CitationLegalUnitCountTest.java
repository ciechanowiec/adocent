package eu.ciechanowiec.adocent.rule.citation;

import static eu.ciechanowiec.adocent.rule.citation.CitationPair.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.CodePointText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Numeric legal references neither demand count evidence nor supply it, in either language.
 */
@ParameterizedClass
@MethodSource("eu.ciechanowiec.adocent.rule.citation.CitationPair#languages")
class CitationLegalUnitCountTest {

    private final Language claimLanguage;

    private final Language quoteLanguage;

    @TempDir
    private Path root;

    CitationLegalUnitCountTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @ParameterizedTest
    @ValueSource(strings = {"art.", "§", "ust.", "pkt", "ppkt", "lit.", "zd.", "tiret", "poz.", "Nr", "nr", "t.", "s."})
    void excludesEveryCatalogUnitFromClaimCounts(String keyword) {
        String claim = text(
            this.claimLanguage, "The provision in %s 210 concerns the board.",
            "Przepis %s 210 dotyczy zarządu."
        ).formatted(keyword);
        this.assertSupported(claim, this.ordinaryQuote());
    }

    @ParameterizedTest
    @ValueSource(strings = {"art.", "§", "ust.", "pkt", "ppkt", "lit.", "zd.", "tiret", "poz.", "Nr", "nr", "t.", "s."})
    void refusesEveryCatalogUnitAsEvidenceForARealQuantity(String keyword) {
        String claim = this.spelledClaim();
        String quote = text(
            this.quoteLanguage, "The provision in %s 210 concerns the board.",
            "Przepis %s 210 dotyczy zarządu."
        ).formatted(keyword);
        this.assertUnsupported(claim, quote, this.spelledCount(), true);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "art. 21^2^", "art. 21^2^a", "art. 21²", "art. 21²a", "art. 21^1^-21^16^",
            "art. 21^1^a-21^16^b", "art. 21¹-21¹⁶", "art. 210-211", "art. 210 i 211",
            "art. 210, 211 i 212", "art. 210 and 211", "art. 210, 211, and 212", "ust. 2 i 2a",
            "pkt 2, 4 oraz 7", "art. 21a-21c", "art. 21 § 2 ust. 3 pkt 4 zd. 5",
            "art.[U+00A0]21^2^", "art.[U+202F]21^2^", "art. 21\n-\n23", "art.\n21^2^",
            "§ 1^1^-1^3^", "§ 1 i 3", "§ 1, 2 oraz 3", "§ 1 ust. 2 pkt 3"
        }
    )
    void excludesSuperscriptsLetterSuffixesRangesListsAndNestedUnits(
        @ConvertWith(CodePointText.class) String reference
    ) {
        String claim = text(
            this.claimLanguage, "The provisions in %s concern the board.",
            "Przepisy %s dotyczą zarządu."
        ).formatted(reference);
        this.assertSupported(claim, this.ordinaryQuote());
    }

    @Test
    void preservesTheReportedArticleListScenario() {
        String claim = text(
            this.claimLanguage, "The provisions of art. 210 i 211 k.s.h. concern the board.",
            "Przepisy art. 210 i 211 k.s.h. dotyczą zarządu."
        );
        this.assertSupported(claim, this.ordinaryQuote());
    }

    @Test
    void keepsTheOriginalQuantityComparisonWithoutAUnitLabel() {
        String claim = text(this.claimLanguage, "The company has 210 members.", "Spółka ma 210 wspólników.");
        this.assertUnsupported(claim, this.ordinaryQuote(), "210", false);
    }

    @Test
    void reportsARealDigitQuantityAfterAReferenceAtItsOriginalColumns() {
        String claim = text(
            this.claimLanguage, "Under art. 21^2^ the company has 210 members.",
            "Według art. 21^2^ spółka ma 210 wspólników."
        );
        this.assertUnsupported(claim, this.ordinaryQuote(), "210", false);
    }

    @Test
    void reportsARealSpelledQuantityBeforeAReferenceAtItsOriginalColumns() {
        String claim = text(
            this.claimLanguage, "The company has two hundred ten members under art. 21^2^.",
            "Spółka ma dwieście dziesięć wspólników zgodnie z art. 21^2^."
        );
        this.assertUnsupported(claim, this.ordinaryQuote(), this.spelledCount(), true);
    }

    @Test
    void acceptsARealQuantityBesideDifferentUnitIdentifiersInTheEvidence() {
        String claim = text(
            this.claimLanguage, "Under art. 21^2^ the company has two hundred ten members.",
            "Według art. 21^2^ spółka ma dwieście dziesięć wspólników."
        );
        String quote = text(
            this.quoteLanguage, "Under art. 58 § 2 the company has 210 members.",
            "Według art. 58 § 2 spółka ma 210 wspólników."
        );
        this.assertSupported(claim, quote);
    }

    @Test
    void doesNotUseAnIdentifierAtTheEndOfAListAsQuantityEvidence() {
        String quote = text(
            this.quoteLanguage, "The provisions in art. 21^1^-21^16^ and 210 concern the board.",
            "Przepisy art. 21^1^-21^16^ i 210 dotyczą zarządu."
        );
        this.assertUnsupported(this.spelledClaim(), quote, this.spelledCount(), true);
    }

    @Test
    void keepsRealSentenceBoundariesBesideUnitAbbreviations() {
        String claim = text(
            this.claimLanguage, "The company has two hundred ten members. The provision in art. 21^2^ applies.",
            "Spółka ma dwieście dziesięć wspólników. Przepis art. 21^2^ ma zastosowanie."
        );
        this.assertSupported(claim, this.ordinaryQuote());
    }

    @Test
    void reportsOnlyTheQuantityInTheCitedSentenceAfterARealSentenceBoundary() {
        String claim = text(
            this.claimLanguage,
            "The company has two hundred ten members. Under art. 21^2^ the board needs eleven votes.",
            "Spółka ma dwieście dziesięć wspólników. Według art. 21^2^ zarząd potrzebuje jedenastu głosów."
        );
        this.assertUnsupported(
            claim, this.ordinaryQuote(), text(this.claimLanguage, "eleven", "jedenastu"), true
        );
    }

    private String spelledClaim() {
        return text(
            this.claimLanguage, "The company has two hundred ten members.",
            "Spółka ma dwieście dziesięć wspólników."
        );
    }

    private String spelledCount() {
        return text(this.claimLanguage, "two hundred ten", "dwieście dziesięć");
    }

    private String ordinaryQuote() {
        return text(this.quoteLanguage, "The provision concerns the board.", "Przepis dotyczy zarządu.");
    }

    private void assertSupported(String claim, String quote) {
        ParsedDocument parsed = this.pair().cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
        assertEquals(
            quote, new CitationReading(parsed).citations().getFirst().items().getFirst().quote().orElseThrow()
        );
    }

    private void assertUnsupported(String claim, String quote, String count, boolean spelled) {
        ParsedDocument parsed = this.pair().cited(claim, quote);
        List<Finding> inference = new InferencePrefix().findings(parsed);
        assertEquals(1, inference.size());
        assertEquals(claim.indexOf(count) + 1, inference.getFirst().span().startColumn());
        assertEquals(claim.indexOf(count) + count.length(), inference.getFirst().span().endColumn());
        List<Finding> overreach = new Overreach().findings(parsed);
        assertEquals(spelled ? 1 : 0, overreach.size());
        if (spelled) {
            assertEquals(inference.getFirst().span(), overreach.getFirst().span());
        }
    }

    private CitationPair pair() {
        return new CitationPair(this.root, "Legal references", this.claimLanguage, this.quoteLanguage);
    }
}
