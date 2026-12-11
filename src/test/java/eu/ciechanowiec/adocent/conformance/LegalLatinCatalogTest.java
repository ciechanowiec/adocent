package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.LegalReplacement;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class LegalLatinCatalogTest {

    private static final int EXPRESSIONS = 68;

    @Test
    void keepsEveryExpressionDistinctAndTheApprovedLegalMeaningsPrecise() {
        List<LegalReplacement> entries = PolishLegalNotation.replacements();
        assertEquals(EXPRESSIONS, entries.size());
        assertEquals(EXPRESSIONS, entries.stream().map(LegalReplacement::source).distinct().count());
        assertEquals("na zasadzie solidarności niewłaściwej", entry("in solidum").replacement());
        assertEquals("przymusowy wykup", entry("squeeze-out").replacement());
        assertEquals("przymusowy odkup", entry("sell-out").replacement());
        assertEquals(entry("bona fide").replacement(), entry("in bona fide").replacement());
        assertEquals(entry("de iure").replacement(), entry("de jure").replacement());
        assertEquals(
            List.of("en", "en"), new CatalogSample("polish-legal-notation").parsed().get("replacements")
                .valueStream().filter(value -> value.get("source").asString().contains("-"))
                .map(value -> value.get("language").asString()).toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void resolvesEachStableMessageAndNoteInBothCatalogLanguages(Language language) {
        WordingCatalog catalog = WordingCatalog.carried();
        for (LegalProseWording term : LegalProseWording.values()) {
            assertEquals(term, LegalProseWording.identified(term.id()));
            assertFalse(catalog.text(term, language).isBlank());
        }
    }

    @Test
    void refusesAnUndeclaredWordingIdentity() {
        assertThrows(NoSuchElementException.class, () -> LegalProseWording.identified("legal.prose.unknown"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "language", "replacement"})
    void requiresEveryReplacementField(String field) {
        ObjectNode catalog = catalog();
        ((ObjectNode) catalog.get("replacements").get(0)).remove(field);
        assertInvalid(catalog);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[]", "[{}]", "[{\"source\":\"a contrario\",\"language\":\"fr\",\"replacement\":\"opis\"}]",
            "[{\"source\":\"\",\"language\":\"la\",\"replacement\":\"opis\"}]",
            "[{\"source\":\"a.*\",\"language\":\"la\",\"replacement\":\"opis\"}]",
            "[{\"source\":\"a contrario\",\"language\":\"la\",\"replacement\":\"\"}]",
            "[{\"source\":\"a contrario\",\"language\":\"la\",\"replacement\":\" opis\"}]",
            "[{\"source\":\"a contrario\",\"language\":\"la\",\"replacement\":\"opis\",\"extra\":true}]",
            "[{\"source\":\"a contrario\",\"language\":\"la\",\"replacement\":\"opis\",\"note\":\"unknown\"}]"}
    )
    void refusesEmptyMalformedOrExtensibleReplacementData(String replacements) {
        ObjectNode catalog = catalog();
        catalog.set("replacements", JsonMapper.shared().readTree(replacements));
        assertInvalid(catalog);
    }

    @Test
    void requiresTheReplacementSection() {
        ObjectNode catalog = catalog();
        catalog.remove("replacements");
        assertInvalid(catalog);
    }

    @Test
    void refusesDuplicateReplacementEntries() {
        ObjectNode catalog = catalog();
        JsonNode entry = catalog.get("replacements").get(0);
        catalog.set("replacements", JsonMapper.shared().readTree("[" + entry + "," + entry + "]"));
        assertInvalid(catalog);
    }

    private static LegalReplacement entry(String source) {
        return PolishLegalNotation.replacements().stream().filter(entry -> entry.source().equals(source))
            .findFirst().orElseThrow();
    }

    private static ObjectNode catalog() {
        return (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
    }

    private static void assertInvalid(JsonNode catalog) {
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }
}
