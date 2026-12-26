package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Both localized record languages enforce the issuing court's actual family.
 */
class CourtRecordSignatureTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsKnownCourtValidationDespiteIssuerCaseAndWhitespace(Language language, @TempDir Path root) {
        for (
            String pair : List.of(
                "Sąd Najwyższy|III CZP 74/18", "Supreme Court of Poland|III CZP 74/18",
                "Sąd Okręgowy w Warszawie|I C 12/25", "District Court in Warsaw|I C 12/25",
                "Naczelny Sąd Administracyjny|II FSK 12/25",
                "Wojewódzki Sąd Administracyjny w Warszawie|II SA/Wa 12/25",
                "Trybunał Konstytucyjny|Kpt 12/25", "Krajowa Izba Odwoławcza|KIO 123/25",
                "General Court|T-12/25 RENV"
            )
        ) {
            assertIssuerForms(root, language, pair.split("\\|", -1));
        }
    }

    private static void assertIssuerForms(Path root, Language language, String... parts) {
        for (
            String issuer : List.of(
                parts[0].toUpperCase(Locale.ROOT), parts[0].toLowerCase(Locale.ROOT),
                parts[0].replace(" ", "  "), parts[0].replace(" ", CodePointText.decoded("[U+00A0]")),
                parts[0].replace(" ", CodePointText.decoded("[U+202F]"))
            )
        ) {
            assertIssuerVariant(root, language, issuer, parts);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void validatesEverySupportedCourtAndRejectsAnotherCourtsNumber(Language language, @TempDir Path root) {
        for (
            String pair : List.of(
                "Sąd Najwyższy|III CZP 74/18", "Sąd Najwyższy|MMMM CZP 1/20",
                "Sąd Najwyższy, Izba Cywilna|III CZP 74/18",
                "Sąd Rejonowy w Warszawie|II K 12/25",
                "Sąd Okręgowy w Warszawie|XXII GWNc 12/25", "Naczelny Sąd Administracyjny|II FSK 12/25",
                "Naczelny Sąd Administracyjny w Warszawie|II FSK 12/25",
                "Wojewódzki Sąd Administracyjny w Warszawie|II SA/Wa 12/25", "Trybunał Konstytucyjny|Kpt 12/25",
                "Krajowa Izba Odwoławcza|KIO 123/25", "Sąd Dyscyplinarny NSA|I D 1/21",
                "Sąd Dyscyplinarny przy Sądzie Apelacyjnym w Łodzi|ASD 5/19",
                "Sąd Rejonowy w Warszawie|WA.XIII NS-REJ.KRS/061137/25/001"
            )
        ) {
            assertCourtNumber(root, language, pair);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsEuPrefixesBoundToTheirCourtsAndRejectsUnknownSuffixes(Language language, @TempDir Path root) {
        for (
            String pair : List.of(
                "Court of Justice|C-12/25 PPU", "General Court|T-12/25 RENV",
                "General Court|T-646/16 P-RENV-RX", "General Court|T-646/16 P RENV-RX",
                "Civil Service Tribunal|F-16/05"
            )
        ) {
            assertEuropeanNumber(root, language, pair);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsACaseFoldedSymbolFromADifferentIssuingCourt(Language language, @TempDir Path root) {
        for (String pair : List.of("Sąd Najwyższy|III Cz 1/20", "Sąd Rejonowy w Warszawie|III CZ 1/20")) {
            assertCaseFoldedSymbol(root, language, pair);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsMalformedRomanDivisionAndSequenceNumbers(Language language, @TempDir Path root) {
        for (
            String pair : List.of(
                "Sąd Najwyższy|IIII CZP 1/20", "Sąd Rejonowy w Warszawie|IIV C 1/20",
                "Sąd Rejonowy w Warszawie|WA.IIII NS-REJ.KRS/12/25/001", "General Court|T-12/25 Int IIV"
            )
        ) {
            assertMalformedDivision(root, language, pair);
        }
    }

    private static String fields(String type, String form, String issuer, String signature) {
        return "Type:: " + type + "\nKind:: @source.form." + form + ".wyrok\nIssuing body:: " + issuer
            + "\nDate:: 2026\nCase number:: " + signature + "\n";
    }

    private static void assertIssuerVariant(Path root, Language language, String issuer, String... parts) {
        boolean european = "General Court".equals(parts[0]);
        String fields = fields(
            european ? "European Union court ruling" : "Polish ruling or determination",
            european ? "euRuling" : "polishRuling", issuer, parts[1]
        );
        SourceReading valid = new LegalTestRecord(root, language).reading(fields);
        assertEquals(List.of(), new FieldSchema(valid.repository()).findings(valid.parsed()), issuer);
        SourceReading invalid = new LegalTestRecord(root, language).reading(
            fields.replace(parts[1], "unknown-number")
        );
        assertEquals(1, new FieldSchema(invalid.repository()).findings(invalid.parsed()).size(), issuer);
    }

    private static void assertCourtNumber(Path root, Language language, String pair) {
        String[] parts = pair.split("\\|", -1);
        String fields = fields("Polish ruling or determination", "polishRuling", parts[0], parts[1]);
        SourceReading reading = new LegalTestRecord(root, language).reading(fields);
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.parsed()), pair);
        SourceReading wrong = new LegalTestRecord(root, language).reading(fields.replace(parts[1], "C-106/16"));
        assertEquals(1, new FieldSchema(wrong.repository()).findings(wrong.parsed()).size(), pair);
    }

    private static void assertEuropeanNumber(Path root, Language language, String pair) {
        String[] parts = pair.split("\\|", -1);
        String fields = fields("European Union court ruling", "euRuling", parts[0], parts[1]);
        SourceReading reading = new LegalTestRecord(root, language).reading(fields);
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.parsed()), pair);
        SourceReading wrong = new LegalTestRecord(root, language).reading(
            fields.replace(parts[1], parts[1] + " UNKNOWN")
        );
        assertEquals(1, new FieldSchema(wrong.repository()).findings(wrong.parsed()).size(), pair);
    }

    private static void assertCaseFoldedSymbol(Path root, Language language, String pair) {
        String[] parts = pair.split("\\|", -1);
        SourceReading reading = new LegalTestRecord(root, language).reading(
            fields("Polish ruling or determination", "polishRuling", parts[0], parts[1])
        );
        assertEquals(1, new FieldSchema(reading.repository()).findings(reading.parsed()).size(), pair);
    }

    private static void assertMalformedDivision(Path root, Language language, String pair) {
        String[] parts = pair.split("\\|", -1);
        boolean european = "General Court".equals(parts[0]);
        SourceReading reading = new LegalTestRecord(root, language).reading(
            fields(
                european ? "European Union court ruling" : "Polish ruling or determination",
                european ? "euRuling" : "polishRuling", parts[0], parts[1]
            )
        );
        assertEquals(1, new FieldSchema(reading.repository()).findings(reading.parsed()).size(), pair);
    }
}
