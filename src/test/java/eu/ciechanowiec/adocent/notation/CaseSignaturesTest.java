package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Court families share a closed vocabulary without turning other tokens or quantities into identifiers.
 */
class CaseSignaturesTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "III CZP 74/18", "IV CSKP 45/21", "I PK 7/20", "II UK 5/20", "II DO 8/20", "I NSNc 12/21", "II PSKP 8/25",
            "III ZSK 4/25",
            "I ACa 456/20", "XVI GC 789/21", "III 2 C 12/25", "II K 12/25", "IV RC 12/25",
            "IV Nkd 12/25", "V U 12/25", "VIII Pa 12/25", "II Kzw 12/25", "VI GUp 12/25",
            "XVII AmE 12/25", "XXII GWNc 12/25", "XXIII Zs 12/25", "ASD 5/19", "I D 1/21",
            "III SA/Wa 1234/21", "I SA/Łd 12/25", "II FSK 789/19", "I GSK 12/25", "OPS 12/25",
            "SK 12/20", "Kpt 12/20", "KIO 123/25", "KIO/W 47/26", "KIO/KD 1/26", "KIO/KU 4/26", "C-106/16",
            "C-12/25 PPU",
            "T-12/25 RENV", "F-16/05", "C-629/21 P(R)", "C-542/18 RX-II",
            "T-646/16 P RENV-RX", "T-646/16 P-RENV-RX", "F-142/11 RENV", "T-12/25 Int II",
            "Ts 244/11", "Tw 12/25", "S 4/15", "W 10/93", "W 6/96", "P 14/10", "K 6/98", "U 4/06", "Pp 1/07",
            "BI.XII Ns-Rej. KRS 777/03/108", "WA.XIII NS-REJ.KRS/061137/25/001",
            "BI.XII.Ns-Rej. KRS 777/03/108/REGON", "WA.XI Ns-Rej. Za 12/25/001", "VII Ns-Rej. Pr 12/25"
        }
    )
    void recognizesNativeNumbersWithoutChangingThem(String signature) {
        List<CaseSignature> found = new CaseSignatures("(" + signature + ")").candidates();
        assertEquals(1, found.size(), signature);
        assertTrue(found.getFirst().dated());
        assertEquals(Optional.of(signature), found.getFirst().canonical());
        assertTrue(found.getFirst().repertory().pattern().matcher(signature).matches());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            III czp 74/18|III CZP 74/18
            I ACA 456/20|I ACa 456/20
            III sa/WA 1234/21|III SA/Wa 1234/21
            kpt 1/25|Kpt 1/25
            c-12/25 ppu|C-12/25 PPU
            t-646/16 p-renv-rx|T-646/16 P-RENV-RX
            wa.xiii ns-rej.krs/061137/25/001|WA.XIII NS-REJ.KRS/061137/25/001
            WA.XIII NS-REJ.KRS 12345/21/123|WA.XIII NS-REJ.KRS/12345/21/123
            """
    )
    void correctsOnlyOfficialCaseAndTheTracedSystemSeparator(String written, String canonical) {
        CaseSignature found = new CaseSignatures("(" + written + ")").candidates().getFirst();
        assertEquals(Optional.of(canonical), found.canonical());
        assertFalse(found.repertory().pattern().matcher(written).matches());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "ABC 12/25", "I UNKNOWN 12/25", "VII C 12/2025", "III SA/XX 12/25", "C-12/25/45",
            "file.C-12/25.txt", "FOO-C-12/25", "III CZP 74/18abc", "III CZP 74/18/19",
            "CZP", "NS-REJ.KRS", "API", "VII C 12", "customer_id", "210 partners", "(C-106)", "(T-123)"
        }
    )
    void leavesUnknownOrPartialTokensVisible(String text) {
        assertTrue(new CaseSignatures(text).candidates().isEmpty(), text);
    }

    @Test
    void readsMissingYearsOnlyInsideAnExplicitSignatureParenthesis() {
        CaseSignature missing = new CaseSignatures("(III CZP 74)").candidates().getFirst();
        assertFalse(missing.dated());
        assertEquals(Optional.of("III CZP 74"), missing.canonical());
        assertEquals(List.of(), new CaseSignatures("III CZP 74").matches());
    }

    @Test
    void keepsEveryNumberOutsideTheSignatureAvailable() {
        String text = "74 (III CZP 74/18) 18";
        CaseSignatures signatures = new CaseSignatures(text);
        assertTrue(signatures.outside(0, 2));
        assertFalse(signatures.outside(text.indexOf("CZP"), text.indexOf("CZP") + 3));
        assertTrue(signatures.outside(text.lastIndexOf("18"), text.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"III CZ 1/20", "III Cz 1/20", "III CO 1/20", "III Co 1/20", "III CA 1/20", "III Ca 1/20",
            "II PO 1/20", "II Po 1/20"}
    )
    void prefersAnExactOfficialSpellingOverAnEarlierCaseFoldedFamily(String written) {
        List<CaseSignature> found = new CaseSignatures(written).candidates();
        assertEquals(1, found.size());
        assertEquals(Optional.of(written), found.getFirst().canonical());
        assertTrue(found.getFirst().repertory().pattern().matcher(written).matches());
    }

    @ParameterizedTest
    @ValueSource(strings = {"iii cz 1/20", "III co 1/20", "III ca 1/20", "II po 1/20"})
    void retainsAmbiguityInsteadOfGuessingWhichCourtIssuedTheNumber(String written) {
        CaseSignature found = new CaseSignatures(written).candidates().getFirst();
        assertEquals(Optional.empty(), found.canonical());
        assertEquals(2, found.spellings().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"IIII CZP 1/20", "IIV C 1/20", "WA.IIII NS-REJ.KRS/12/25/001", "T-12/25 Int IIV"})
    void retainsMalformedRomanIdentifiersWithoutGrantingStyleExemptions(String written) {
        CaseSignatures signatures = new CaseSignatures(written);
        assertEquals(1, signatures.candidates().size(), written);
        CaseSignature candidate = signatures.candidates().getFirst();
        assertFalse(candidate.validNumerals(), written);
        assertEquals(Optional.empty(), candidate.canonical(), written);
        assertFalse(candidate.repertory().pattern().matcher(written).matches(), written);
        assertEquals(1, signatures.matches().size(), written);
        assertTrue(signatures.outside(0, written.length()), written);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"IV CZP 1/20", "XL C 1/20", "MMMM CZP 1/20", "WA.XC NS-REJ.KRS/12/25/001", "T-12/25 Int MMMM"}
    )
    void acceptsCanonicalRomanComponentsWithoutIntroducingAnAuthorValueCap(String written) {
        CaseSignature found = new CaseSignatures(written).candidates().getFirst();
        assertTrue(found.validNumerals(), written);
        assertTrue(found.repertory().pattern().matcher(written).matches(), written);
        assertEquals(Optional.of(written), found.canonical(), written);
        assertEquals(1, new CaseSignatures(written).matches().size(), written);
    }

    @Test
    void everyDeclaredFamilyCarriesAWorkingExampleAndTruthfulProvenance() {
        JsonNode definitions = new CarriedJson("source-records").parsed().get("repertories");
        for (CourtRepertory family : LegalSourceCatalog.repertories()) {
            assertFamily(family, definitions);
        }
    }

    private static void assertFamily(CourtRepertory family, JsonNode definitions) {
        JsonNode definition = definitions.valueStream().filter(
            value -> value.get("id").asString().equals(family.id())
        ).findFirst().orElseThrow();
        String example = definition.get("example").asString();
        assertTrue(family.pattern().matcher(example).matches(), family.id() + ": " + example);
        assertFalse(definition.get("basis").get("kind").asString().isBlank());
        for (String symbol : family.symbols()) {
            assertSymbol(family, example, symbol);
        }
    }

    private static void assertSymbol(CourtRepertory family, String example, String symbol) {
        Matcher match = family.pattern().matcher(example);
        assertTrue(match.matches());
        String variant = example.substring(0, match.start("symbol")) + symbol
            + example.substring(match.end("symbol"));
        assertTrue(family.pattern().matcher(variant).matches(), variant);
        assertEquals(1, new CaseSignatures(variant).matches().size(), variant);
        assertEquals(Optional.of(variant), new CaseSignatures(variant).candidates().getFirst().canonical());
    }
}
