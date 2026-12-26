package eu.ciechanowiec.adocent.rule.citation;

import static eu.ciechanowiec.adocent.rule.citation.CitationPair.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.citation.signal.CountReading;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Named legal dates keep Unicode spaces without becoming numeric support for a claim.
 */
@ParameterizedClass
@MethodSource("eu.ciechanowiec.adocent.rule.citation.CitationPair#languages")
class CaseDateCountTest {

    private final Language claimLanguage;

    private final Language quoteLanguage;

    @TempDir
    private Path root;

    CaseDateCountTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @ParameterizedTest
    @ValueSource(strings = {"[U+00A0]", "[U+202F]", "[U+2009]"})
    void excludesDateAndSignatureDigitsInClaimsAndQuotes(@ConvertWith(CodePointText.class) String space) {
        String claim = "7" + space + "marca" + space + "2019 r. (III CZP 74/18)";
        String quote = "7" + space + "March" + space + "2019 (C-106/16)";
        assertEquals(List.of(), new CountReading(claim, this.claimLanguage, false).matches());
        assertEquals(List.of(), new CountReading(quote, this.quoteLanguage, false).matches());
        String prose = text(this.claimLanguage, "The ruling of ", "Orzeczenie z ")
            + date(space, this.claimLanguage) + " (III CZP 74/18).";
        ParsedDocument parsed = this.pair().cited(prose, text(this.quoteLanguage, "The court ruled.", "Sąd orzekł."));
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[U+00A0]", "[U+202F]", "[U+2009]"})
    void refusesDateDigitsAsEvidenceForRealQuantities(@ConvertWith(CodePointText.class) String space) {
        for (String quantity : List.of("7", "2019")) {
            this.assertDateDigits(space, quantity);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"[U+00A0]", "[U+202F]", "[U+2009]"})
    void retainsRealQuantitiesBeforeAndAfterTheDateAndSignature(@ConvertWith(CodePointText.class) String space) {
        String date = date(space, this.claimLanguage) + " (III CZP 74/18)";
        String quote = text(this.quoteLanguage, "The court ruled.", "Sąd orzekł.");
        for (
            String claim : List.of(
                text(
                    this.claimLanguage, "The 12 members cited the ruling of ",
                    "Wspólnicy w liczbie 12 przywołali orzeczenie z "
                )
                    + date + ".",
                text(this.claimLanguage, "The ruling of ", "Orzeczenie z ") + date
                    + text(this.claimLanguage, " concerns 12 members.", " dotyczy 12 wspólników."),
                text(this.claimLanguage, "The company had 12 members on ", "Spółka miała 12 wspólników ")
                    + date(space, this.claimLanguage) + space
                    + text(this.claimLanguage, "according to the note.", "według notatki.")
            )
        ) {
            this.assertMissingQuantity(claim, quote);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "[U+00A0]", "[U+202F]", "[U+2009]"})
    void preservesARealSentenceEndingAtTheYearMarker(@ConvertWith(CodePointText.class) String space) {
        String claim = text(
            this.claimLanguage,
            "The first company had 5 members on 7 March 2019.",
            "Pierwsza spółka miała 5 wspólników 7 marca 2019 r."
        ) + space
            + text(this.claimLanguage, "The second company operates.", "Druga spółka działa.");
        String quote = text(this.quoteLanguage, "The second company operates.", "Druga spółka działa.");
        assertEquals(List.of(), new InferencePrefix().findings(this.pair().cited(claim, quote)));
    }

    private static String date(String space, Language language) {
        return text(language, "7 March 2019", "7 marca 2019 r.").replace(" ", space);
    }

    private CitationPair pair() {
        return new CitationPair(this.root, "Evidence", this.claimLanguage, this.quoteLanguage);
    }

    private void assertDateDigits(String space, String quantity) {
        String claim = text(this.claimLanguage, "There are %s members.", "Występuje %s wspólników.")
            .formatted(quantity);
        String quote = text(this.quoteLanguage, "The ruling of ", "Orzeczenie z ")
            + date(space, this.quoteLanguage) + " (III CZP 74/18).";
        assertEquals(1, new InferencePrefix().findings(this.pair().cited(claim, quote)).size(), quote);
    }

    private void assertMissingQuantity(String claim, String quote) {
        assertEquals(1, new InferencePrefix().findings(this.pair().cited(claim, quote)).size(), claim);
    }
}
