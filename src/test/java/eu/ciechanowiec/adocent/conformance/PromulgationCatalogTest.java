package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.notation.LegalJournal;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.notation.PromulgationPhrase;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class PromulgationCatalogTest {

    private static final int VOIVODESHIPS = 16;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            DU|Dz. U. z 2024 r. poz. 18|Dz.U. 2024 poz. 18
            DU|Dz. U. z 2000 r. Nr 94, poz. 1037|Dz. U. z 2012 r. Nr 94, poz. 1037
            MP|M. P. z 2023 r. poz. 100|M.P. z 2023 r. poz. 100
            MP|M. P. z 2011 r. Nr 1, poz. 1|M. P. z 2012 r. Nr 1, poz. 1
            DzUrz|Dz. Urz. MS z 2026 r. poz. 1|Dz.Urz. MS z 2026 r. poz. 1
            DzUrzWoj|Dz. Urz. Woj. Maz. z 2026 r. poz. 1|Dz. Urz. Woj. Mazowieckiego z 2026 r. poz. 1
            OJEU|Dz. Urz. UE L 169 z 30 czerwca 2017 r., s. 46|Dz.Urz. UE L 169 z 30.06.2017, s. 46
            OJEU|Dz. Urz. UE L, 2024/1967 z 15 lipca 2024 r.|Dz. Urz. UE L 2024/1967 z 15 lipca 2024 r.
            OJEU|Dz. Urz. UE C, C/2025/4390 z 9 września 2025 r.|Dz. Urz. UE C, 2025/4390 z 9 września 2025 r.
            OJEU|Dz. Urz. UE L, 2024/1689 z 12 lipca 2024 r.|Dz. Urz. UE L, 2024/1689 z 30 lutego 2024 r.
            """
    )
    void sharesCanonicalValidationRecognitionAndAuthorExamples(String id, String accepted, String rejected) {
        LegalJournal journal = LegalSourceCatalog.journals().stream().filter(item -> item.id().equals(id))
            .findFirst().orElseThrow();
        assertTrue(journal.accepts(accepted));
        assertFalse(journal.accepts(rejected));
        assertTrue(journal.recognizes(accepted));
        assertTrue(journal.recognizes(rejected));
        assertFalse(journal.forms().isEmpty());
        JournalReferences references = new JournalReferences("(" + accepted + ")");
        assertEquals(1, references.references().size());
        assertTrue(references.references().getFirst().canonical());
        assertTrue(references.contains(1, accepted.length()));
        assertFalse(references.contains(0, accepted.length()));
        assertFalse(references.contains(1, accepted.length() + 2));
    }

    @Test
    void acceptsEachVoivodeshipAbbreviationAndRepairsEachFullName() {
        LegalJournal journal = LegalSourceCatalog.journals().stream().filter(item -> "DzUrzWoj".equals(item.id()))
            .findFirst().orElseThrow();
        JsonNode issuers = new CarriedJson("source-records").parsed().get("journals").valueStream()
            .filter(item -> "DzUrzWoj".equals(item.get("id").asString())).findFirst().orElseThrow().get("issuers");
        assertEquals(VOIVODESHIPS, issuers.size());
        assertEquals(VOIVODESHIPS, journal.forms().size());
        issuers.valueStream().forEach(
            issuer -> {
                String accepted = "Dz. Urz. %s z 2018 r. poz. 102".formatted(issuer.get("form").asString());
                String named = "Dz. Urz. %s z 2018 r. poz. 102".formatted(issuer.get("name").asString());
                assertTrue(journal.accepts(accepted), accepted);
                assertFalse(journal.accepts(named), named);
                assertEquals(Optional.of(accepted), journal.corrected(named), named);
                assertEquals(1, new JournalReferences(accepted).references().size(), accepted);
            }
        );
    }

    @Test
    void refusesToInventARepairForAnUnrecognizedAddress() {
        assertEquals(Optional.empty(), LegalSourceCatalog.journals().getFirst().corrected("z 2024 r."));
    }

    @Test
    void resolvesEveryRejectedPhraseReasonInBothLanguages() {
        List<PromulgationPhrase> phrases = PolishLegalNotation.promulgationPhrases();
        assertEquals(
            List.of("ze zm.", "z późn. zm.", "t.j.", "tekst jedn.", "Dz.U."),
            phrases.stream().map(PromulgationPhrase::form).toList()
        );
        for (PromulgationPhrase phrase : phrases) {
            assertLocalizedReason(phrase);
        }
    }

    private static void assertLocalizedReason(PromulgationPhrase phrase) {
        for (Language language : Language.values()) {
            assertFalse(WordingCatalog.carried().text(phrase.reason(), language).isBlank());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"form", "reason"})
    void requiresBothPhraseIdentityAndExplanation(String field) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        ((ObjectNode) catalog.get("promulgationPhrases").get(0)).remove(field);
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[]", "[{}]", "[{\"form\":\"x\",\"reason\":\"unknown\"}]",
            "[{\"form\":\"\",\"reason\":\"legal.prose.belongsInRecord\"}]",
            "[{\"form\":\"x\",\"reason\":\"legal.prose.belongsInRecord\",\"canonical\":\"\"}]",
            "[{\"form\":\"x\",\"reason\":\"legal.prose.belongsInRecord\",\"extra\":true}]"}
    )
    void rejectsMalformedOrExtensiblePhraseDefinitions(String entries) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        catalog.set("promulgationPhrases", JsonMapper.shared().readTree(entries));
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[{}]", "[{\"pattern\":\"x\",\"regex\":\"\"}]"})
    void rejectsIncompleteAdditionalJournalForms(String entries) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("source-records").parsed();
        ObjectNode journal = (ObjectNode) catalog.get("journals").valueStream()
            .filter(entry -> "OJEU".equals(entry.get("id").asString())).findFirst().orElseThrow();
        journal.set("additionalForms", JsonMapper.shared().readTree(entries));
        assertThrows(FailedRunException.class, () -> new CatalogSample("source-records").validate(catalog.toString()));
    }
}
