package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalField;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LegalSourceRecordTest {

    private static final String ACT = """
        Type:: Polish legal act
        Kind:: @source.form.polishAct.ustawa
        Issuing body:: Sejm Rzeczypospolitej Polskiej
        Status:: @source.actStanding.inForce
        Promulgated in:: Dz. U. z 2024 r. poz. 18
        Law as of:: 2026
        """;

    private static final String RESOLUTION = """
        Type:: Polish legal act
        Kind:: @source.form.polishAct.uchwala
        Issuing body:: Rada Miasta
        Status:: @source.actStanding.inForce
        Character:: @source.character.other
        """;

    private static final String RULING = """
        Type:: Polish ruling or determination
        Kind:: @source.form.polishRuling.wyrok
        Issuing body:: Sąd Apelacyjny w Warszawie
        Date:: 2026
        Case number:: I ACa 456/20
        """;

    @ParameterizedTest
    @EnumSource(Language.class)
    void requiresTheStatutesPromulgationAndLegalDate(Language language, @TempDir Path root) {
        assertEquals(List.of(), findings(root, language, ACT));
        List<Finding> missing = findings(
            root, language, ACT.replace("Promulgated in:: Dz. U. z 2024 r. poz. 18\n", "")
                .replace("Law as of:: 2026\n", "")
        );
        assertEquals(2, missing.size());
        assertTrue(
            missing.stream().anyMatch(
                finding -> finding.message().contains(
                    WordingCatalog.carried().text(LegalField.LAW_AS_OF, language)
                )
            )
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void distinguishesLocalInternalAndOtherResolutions(Language language, @TempDir Path root) {
        assertEquals(List.of(), findings(root, language, RESOLUTION));
        assertEquals(List.of(), findings(root, language, RESOLUTION.replace("character.other", "character.internal")));
        String local = RESOLUTION.replace("character.other", "character.local");
        assertEquals(2, findings(root, language, local).size());
        assertEquals(
            List.of(), findings(
                root, language, local
                    + "Promulgated in:: Dz. Urz. Woj. Maz. z 2026 r. poz. 1\nLaw as of:: 2026\n"
            )
        );
        assertEquals(
            1, findings(root, language, RESOLUTION.replace("Character:: @source.character.other\n", "")).size()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void scopesFormsAndTheirCharactersToTheSourceType(Language language, @TempDir Path root) {
        String wrongForm = ACT.replace("source.form.polishAct.ustawa", "source.form.polishRuling.wyrok");
        List<Finding> findings = findings(root, language, wrongForm);
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains(language == Language.ENGLISH ? "statute" : "ustawa"));
        assertEquals(1, findings(root, language, RESOLUTION.replace("character.other", "character.unratified")).size());
        String treaty = ACT.replace("polishAct.ustawa", "polishAct.umowaMiedzynarodowa")
            .replace(
                "Promulgated in::", "Character:: @source.character.ratifiedWithStatutoryConsent\nPromulgated in::"
            );
        assertEquals(List.of(), findings(root, language, treaty));
        assertEquals(
            1, findings(root, language, treaty.replace("character.ratifiedWithStatutoryConsent", "character.local"))
                .size()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsActStandingSeparateFromGenericDraftStanding(Language language, @TempDir Path root) {
        String generic = language == Language.ENGLISH ? "final" : "końcowy";
        assertEquals(1, findings(root, language, ACT.replace("@source.actStanding.inForce", generic)).size());
        assertEquals(1, findings(root, language, ACT.replace("Status:: @source.actStanding.inForce\n", "")).size());
        String foreign = "Type:: Legal source\nIssuing body:: Foreign legislature\nIdentifier:: Act 1\nStatus:: "
            + generic + "\n";
        assertEquals(List.of(), findings(root, language, foreign));
        assertEquals(1, findings(root, language, foreign.replace(generic, "@source.actStanding.inForce")).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsHistoricalActsAndNamedLaterAmendments(Language language, @TempDir Path root) {
        String historical = ACT.replace("polishAct.ustawa", "polishAct.rozporzadzenieZMocaUstawy")
            .replace("Sejm Rzeczypospolitej Polskiej", "Prezydent Rzeczypospolitej Polskiej")
            .replace("actStanding.inForce", "actStanding.repealed")
            .replace("Dz. U. z 2024 r. poz. 18", "Dz. U. z 1934 r. Nr 57, poz. 502");
        assertEquals(List.of(), findings(root, language, historical));
        assertEquals(
            List.of(), findings(
                root, language, historical.replace(
                    "polishAct.rozporzadzenieZMocaUstawy", "polishAct.dekret"
                ).replace("Law as of:: 2026\n", "")
            )
        );
        assertEquals(
            List.of(), findings(
                root, language, ACT
                    + "Later amendments:: Dz. U. z 2024 r. poz. 96; Dz. U. z 2026 r. poz. 176\n"
            )
        );
        assertEquals(1, findings(root, language, ACT + "Later amendments:: Dz. U. z 2024 r. poz. 96;\n").size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksCourtSignaturesWhilePreservingAdministrativeReferences(Language language, @TempDir Path root) {
        assertEquals(List.of(), findings(root, language, RULING));
        for (String invalid : List.of("I ACA 456/20", "ACa 456/20", "I ACa 456", "I ACa 0/20")) {
            assertEquals(1, findings(root, language, RULING.replace("I ACa 456/20", invalid)).size(), invalid);
        }
        String administrative = RULING.replace("polishRuling.wyrok", "polishRuling.interpretacjaIndywidualna")
            .replace("Sąd Apelacyjny w Warszawie", "Dyrektor Krajowej Informacji Skarbowej")
            .replace("I ACa 456/20", "0111-KDIB1-1.4010.123.2026.1.AW");
        assertEquals(List.of(), findings(root, language, administrative));
        assertEquals(
            List.of(), findings(
                root, language, administrative.replace(
                    "polishRuling.interpretacjaIndywidualna", "polishRuling.decyzja"
                ).replace("Dyrektor Krajowej Informacji Skarbowej", "Samorządowe Kolegium Odwoławcze")
            )
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsRulingReportSeriesAndDatabaseNumbers(Language language, @TempDir Path root) {
        for (String forbidden : List.of("OSNC 2019, nr 12, poz. 118", "LEX nr 123", "Legalis nr 123")) {
            List<Finding> found = findings(root, language, RULING + "Bench:: " + forbidden + "\n");
            assertEquals(1, found.size());
            assertTrue(
                found.getFirst().message()
                    .contains(language == Language.ENGLISH ? "database numbers" : "numerów z baz danych")
            );
        }
        assertEquals(
            List.of(), findings(
                root, language, RULING
                    + "Finality:: @source.finality.finalJudicial\nBench:: siedmiu sędziów, zasada prawna\n"
            )
        );
        assertEquals(1, findings(root, language, RULING + "Finality:: final\n").size());
    }

    static List<Finding> findings(Path root, Language language, String fields) {
        SourceReading reading = new LegalTestRecord(root, language).reading(fields);
        return Stream.of(
            new TypeSchema(reading.repository()), new FieldSchema(reading.repository()),
            new StatusRequired(reading.repository()), new SourceWording()
        ).flatMap(check -> check.findings(reading.parsed()).stream()).toList();
    }
}
