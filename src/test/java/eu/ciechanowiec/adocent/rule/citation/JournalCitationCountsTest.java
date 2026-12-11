package eu.ciechanowiec.adocent.rule.citation;

import static eu.ciechanowiec.adocent.rule.citation.CitationPair.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Journal identifiers never become quantities in any English and Polish citation pairing.
 */
@ParameterizedClass
@MethodSource("eu.ciechanowiec.adocent.rule.citation.CitationPair#languages")
class JournalCitationCountsTest {

    private static final String PERIOD = ".";

    private static final int OLD_EU = 3;

    private static final int NEW_EU = 4;

    private static final List<String> JOURNALS = List.of(
        "Dz. U. z 2024 r. poz. 18", "Dz. U. z 2000 r. Nr 94, poz. 1037", "M. P. z 2023 r. poz. 100",
        "Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46", "Dz. Urz. UE L, 2024/1689 z 12 lipca 2024 r.",
        "Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.", "Dz.U. 2024 poz. 18",
        "Dz.U. L, 2024/1967, 15.7.2024", "Dz.U. C, C/2025/4390, 9.9.2025", "Dz.U C, C/2025/4390, 9.9.2025"
    );

    private final Language claimLanguage;

    private final Language quoteLanguage;

    @TempDir
    private Path root;

    JournalCitationCountsTest(Language claimLanguage, Language quoteLanguage) {
        this.claimLanguage = claimLanguage;
        this.quoteLanguage = quoteLanguage;
    }

    @Test
    void acceptsJournalAddressesWithoutInventingQuantityClaims() {
        for (String journal : JOURNALS) {
            this.assertAddressWithoutQuantity(journal);
        }
    }

    @Test
    void retainsGenuineDigitQuantitiesBeforeAndAfterReferences() {
        for (String journal : JOURNALS) {
            this.assertDigits(
                "There are 3 members under " + journal + PERIOD, "Występuje 3 wspólników według " + journal + PERIOD,
                "The act concerns the board.", "Akt dotyczy zarządu."
            );
            this.assertDigits(
                "Under " + journal + " there are 3 members.", "Według " + journal + " występuje 3 wspólników.",
                "The act concerns the board.", "Akt dotyczy zarządu."
            );
        }
    }

    @Test
    void refusesJournalDigitsAsEvidenceAndPreservesTheQuotedCharacters() {
        for (String journal : JOURNALS) {
            this.assertJournalDigits(journal);
        }
        this.assertEuDigits();
    }

    @Test
    void acceptsRealQuantitiesBesideDifferentJournalAddresses() {
        ParsedDocument parsed = this.pair().cited(
            text(
                this.claimLanguage, "There are 3 members under " + JOURNALS.getFirst() + PERIOD,
                "Występuje 3 wspólników według " + JOURNALS.getFirst() + PERIOD
            ),
            text(
                this.quoteLanguage, "There are 3 members under " + JOURNALS.getLast() + PERIOD,
                "Występuje 3 wspólników według " + JOURNALS.getLast() + PERIOD
            )
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    @Test
    void retainsUnsupportedSpelledQuantitiesBesideJournalReferences() {
        this.pair().assertUnsupported(
            "There are three members under " + JOURNALS.getFirst() + PERIOD,
            "Występuje trzech wspólników według " + JOURNALS.getFirst() + PERIOD,
            "The reference is " + JOURNALS.getLast() + PERIOD, "Publikacja to " + JOURNALS.getLast() + PERIOD
        );
    }

    @Test
    void keepsTheSentenceAfterACompleteJournalReferenceIndependent() {
        ParsedDocument parsed = this.pair().cited(
            text(
                this.claimLanguage, "There are 3 members under " + JOURNALS.get(NEW_EU)
                    + " The act concerns the board.",
                "Występuje 3 wspólników według " + JOURNALS.get(NEW_EU) + " Akt dotyczy zarządu."
            ), text(this.quoteLanguage, "The act concerns the board.", "Akt dotyczy zarządu.")
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    private void assertDigits(String englishClaim, String polishClaim, String englishQuote, String polishQuote) {
        ParsedDocument parsed = this.pair().cited(
            text(this.claimLanguage, englishClaim, polishClaim), text(this.quoteLanguage, englishQuote, polishQuote)
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size(), englishClaim + " / " + englishQuote);
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    private CitationPair pair() {
        return new CitationPair(this.root, "Evidence", this.claimLanguage, this.quoteLanguage);
    }

    private void assertEuDigits() {
        for (String count : List.of("169", "1689")) {
            this.assertDigits(
                "There are " + count + " members.", "Występuje " + count + " wspólników.",
                "The references are " + JOURNALS.get(OLD_EU) + " and " + JOURNALS.get(NEW_EU) + PERIOD,
                "Publikacje to " + JOURNALS.get(OLD_EU) + " i " + JOURNALS.get(NEW_EU) + PERIOD
            );
        }
    }

    private void assertAddressWithoutQuantity(String journal) {
        ParsedDocument parsed = this.pair().cited(
            text(this.claimLanguage, "The reference is " + journal + PERIOD, "Publikacja to " + journal + PERIOD),
            text(this.quoteLanguage, "The act concerns the board.", "Akt dotyczy zarządu.")
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed), journal);
        assertEquals(List.of(), new Overreach().findings(parsed), journal);
    }

    private void assertJournalDigits(String journal) {
        String quote = text(
            this.quoteLanguage, "The reference is " + journal + PERIOD, "Publikacja to " + journal + PERIOD
        );
        ParsedDocument parsed = this.pair().cited(
            text(this.claimLanguage, "There are 2024 members.", "Występuje 2024 wspólników."), quote
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size(), journal);
        assertTrue(parsed.document().source().text().contains("\"+" + quote + "+\""));
    }
}
