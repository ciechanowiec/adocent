package eu.ciechanowiec.adocent.rule.citation;

import static eu.ciechanowiec.adocent.rule.citation.CitationPair.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Citation comparisons exclude signatures on both sides while retaining real quantities and claim boundaries.
 */
@ParameterizedClass
@MethodSource("eu.ciechanowiec.adocent.rule.citation.CitationPair#languages")
class CaseCitationCountsTest {

    private final Language claimLanguage;

    private final Language quoteLanguage;

    @TempDir
    private Path root;

    CaseCitationCountsTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @Test
    void acceptsDifferentSignaturesWithoutInventingQuantities() {
        ParsedDocument parsed = this.cited(
            "The case III CZP 74/18 concerns the board.", "Sprawa III CZP 74/18 dotyczy zarządu.",
            "The case I ACa 456/20 concerns the board.", "Sprawa I ACa 456/20 dotyczy zarządu."
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void retainsTheRealQuantityBeforeARegisterSignaturePeriod() {
        ParsedDocument parsed = this.cited(
            "There are twelve members in case BI.XII Ns-Rej. KRS 777/03/108.",
            "Występuje dwunastu wspólników w sprawie BI.XII Ns-Rej. KRS 777/03/108.",
            "The case concerns the board.", "Sprawa dotyczy zarządu."
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(1, new Overreach().findings(parsed).size());
    }

    @Test
    void refusesSignatureDigitsAsEvidenceForARealQuantity() {
        ParsedDocument parsed = this.cited(
            "There are twelve members.", "Występuje dwunastu wspólników.",
            "The case III CZP 12/18 concerns the board.", "Sprawa III CZP 12/18 dotyczy zarządu."
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(1, new Overreach().findings(parsed).size());
    }

    @Test
    void acceptsRealQuantitiesBesideDifferentSignatures() {
        ParsedDocument parsed = this.cited(
            "There are twelve members in case III CZP 74/18.", "Występuje dwunastu wspólników w sprawie III CZP 74/18.",
            "There are 12 members in case I ACa 456/20.", "Występuje 12 wspólników w sprawie I ACa 456/20."
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void refusesMalformedRomanSignatureDigitsAsQuantityEvidence() {
        for (String quantity : List.of("74", "18")) {
            this.assertRejectedCaseDigits(quantity);
        }
    }

    private ParsedDocument cited(String englishClaim, String polishClaim, String englishQuote, String polishQuote) {
        return new CitationPair(this.root, "Evidence", this.claimLanguage, this.quoteLanguage).cited(
            text(this.claimLanguage, englishClaim, polishClaim), text(this.quoteLanguage, englishQuote, polishQuote)
        );
    }

    private void assertRejectedCaseDigits(String quantity) {
        ParsedDocument parsed = this.cited(
            "There are " + quantity + " members.", "Występuje " + quantity + " wspólników.",
            "The case IIV CZP 74/18 concerns the board.", "Sprawa IIV CZP 74/18 dotyczy zarządu."
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size(), quantity);
    }
}
