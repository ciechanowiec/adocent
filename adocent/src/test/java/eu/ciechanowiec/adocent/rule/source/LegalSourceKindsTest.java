package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LegalSourceKindsTest {

    private static final String EU_ACT = """
        Type:: European Union legal act
        Kind:: @source.form.euAct.dyrektywa
        Issuing body:: Parlament Europejski i Rada
        Number:: 2017/1132
        Promulgated in:: Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46
        Status:: @source.actStanding.inForce
        CELEX:: 32017L1132
        """;

    private static final String EU_RULING = """
        Type:: European Union court ruling
        Kind:: @source.form.euRuling.wyrok
        Issuing body:: Trybunał Sprawiedliwości
        Date:: 2017
        Case number:: C-106/16
        Case name:: Polbud
        ECLI:: ECLI:EU:C:2017:804
        """;

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsPositionsDistinctFromLegislativeOpinions(Language language, @TempDir Path root) {
        String position = """
            Type:: Polish authority position
            Kind:: @source.form.polishPosition.interpretacjaOgolna
            Issuing body:: Minister Finansów
            Date:: 2026
            Promulgated in:: Dz. Urz. Min. Fin. z 2026 r. poz. 1
            """;
        assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, position));
        String legislation = """
            Type:: Polish legislative material
            Kind:: @source.form.polishLegislativeMaterial.opinia
            Issuing body:: Biuro Legislacyjne
            Date:: 2026
            Term:: X
            Print number:: 123
            """;
        assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, legislation));
        assertEquals(
            List.of(), LegalSourceRecordTest.findings(
                root, language, legislation
                    .replace("polishLegislativeMaterial.opinia", "polishLegislativeMaterial.projekt")
            )
        );
        assertEquals(1, LegalSourceRecordTest.findings(root, language, position + "Print number:: 123\n").size());
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, legislation.replace("Date:: 2026\n", "")).size()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksEuActFieldsAndIdentifiers(Language language, @TempDir Path root) {
        assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, EU_ACT));
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_ACT.replace("32017L1132", "2017L1132")).size()
        );
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_ACT.replace("Number:: 2017/1132\n", "")).size()
        );
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_ACT.replace("30 czerwca", "31 czerwca")).size()
        );
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_ACT.replace("30 czerwca 2017 r.", "30.06.2017"))
                .size()
        );
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_ACT + "ELI:: https://eli.gov.pl/DU/2024/18\n")
                .size()
        );
        assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, EU_ACT + "ELI:: DU/2024/18\n"));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksEuRulingSignaturesAndAdvocateGeneralOpinions(Language language, @TempDir Path root) {
        assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, EU_RULING));
        for (String signature : List.of("C-123/25 P", "C-123/25 PPU")) {
            assertEquals(
                List.of(), LegalSourceRecordTest.findings(
                    root, language, EU_RULING
                        .replace("C-106/16", signature).replace("euRuling.wyrok", "euRuling.opiniaRzecznikaGeneralnego")
                )
            );
        }
        assertEquals(
            List.of(), LegalSourceRecordTest.findings(
                root, language,
                EU_RULING.replace("C-106/16", "T-456/24").replace("Trybunał Sprawiedliwości", "Sąd Unii Europejskiej")
            )
        );
        assertEquals(
            1, LegalSourceRecordTest.findings(
                root, language,
                EU_RULING.replace("C-106/16", "T-456/24")
            ).size()
        );
        assertInvalidSignatures(root, language);
        assertEquals(
            1, LegalSourceRecordTest.findings(root, language, EU_RULING.replace("ECLI:EU:C:2017:804", "EU:C:2017"))
                .size()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void migratesOnlyPolishDocumentGenericRecordsWithRecognizedIdentifiers(Language language, @TempDir Path root) {
        String generic = "Type:: Legal source\nIssuing body:: Authority\nIdentifier:: ";
        for (
            String identifier : List.of(
                "Dz. U. z 2024 r. poz. 18", "M. P. z 2000 r. Nr 1, poz. 2",
                "Dz.U. z 2024 r. poz. 18", "Dz.U. 2024 poz. 18", "M.P. z2024r.poz.100",
                "t.j. Dz.U. z 2024 r. poz. 18 ze zm.",
                "I ACa 456/20", "II SA/Wa 1234/21", "II FSK 789/19", "2017/1132", "2017/1132/UE"
            )
        ) {
            List<Finding> found = LegalSourceRecordTest.findings(root, language, generic + identifier + "\n");
            assertEquals(language == Language.POLISH ? 1 : 0, found.size(), identifier);
            assertTrue(
                found.stream().allMatch(
                    finding -> finding.message().contains("Dla tego identyfikatora prawnego użyj typu źródła")
                )
            );
        }
        assertUnchangedIdentifiers(root, language, generic);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void requiresControlledValuesInTheDocumentLanguage(Language language, @TempDir Path root) {
        String wrong = language == Language.POLISH ? "directive" : "dyrektywa";
        List<Finding> found = LegalSourceRecordTest.findings(
            root, language, EU_ACT.replace(
                "@source.form.euAct.dyrektywa", wrong
            )
        );
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains(language == Language.POLISH ? "dyrektywa" : "directive"));
    }

    private static void assertInvalidSignatures(Path root, Language language) {
        for (String signature : List.of("C106/16", "C-106/2016", "C-0/16", "I ACa 456/20", "C-106/16 PP")) {
            assertEquals(
                1, LegalSourceRecordTest.findings(root, language, EU_RULING.replace("C-106/16", signature)).size()
            );
        }
    }

    private static void assertUnchangedIdentifiers(Path root, Language language, String generic) {
        for (
            String identifier : List.of(
                "Code civil des Français", "Application 12345/20", "Act 2024 No. 18",
                "Dz. U. report", "Journal 2024, 18", "Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46"
            )
        ) {
            assertEquals(List.of(), LegalSourceRecordTest.findings(root, language, generic + identifier + "\n"));
        }
    }
}
