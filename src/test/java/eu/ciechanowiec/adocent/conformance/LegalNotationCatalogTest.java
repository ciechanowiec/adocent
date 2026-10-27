package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.CatalogSample;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * The legal notation catalog rejects undeclared fields and incomplete or duplicate vocabulary.
 */
class LegalNotationCatalogTest {

    @Test
    void carriesEveryRequiredNumericUnitLabel() {
        assertEquals(
            List.of("art.", "§", "ust.", "pkt", "ppkt", "lit.", "zd.", "tiret", "poz.", "Nr", "nr", "t.", "s."),
            new CatalogSample("polish-legal-notation").parsed().get("units").valueStream()
                .map(unit -> unit.get("keyword").asString()).toList()
        );
    }

    @Test
    void carriesPolishAndEnglishListConjunctions() {
        assertEquals(
            List.of("i", "oraz", "lub", "albo", "and", "or"),
            new CatalogSample("polish-legal-notation").parsed().get("unitPhrases").get("listJoins")
                .valueStream().map(JsonNode::asString).toList()
        );
    }

    @Test
    void requiresAnActAbbreviationInTheProseReferenceContract() {
        assertEquals(
            "act-abbreviation", new CatalogSample("polish-legal-notation").parsed()
                .get("unitPhrases").get("proseSuffix").asString()
        );
    }

    @Test
    void declaresTheStatutoryHierarchyIndependentlyOfAuxiliaryLabels() {
        assertEquals(
            List.of("art.", "§", "ust.", "pkt", "ppkt", "lit.", "tiret", "zd."),
            PolishLegalNotation.units().stream().map(LegalUnit::keyword).toList()
        );
        assertEquals(
            IntStream.rangeClosed(1, 8).boxed().toList(),
            PolishLegalNotation.units().stream().map(LegalUnit::order).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"units", "designations", "ordinals", "designationNotation", "unitPhrases", "introductions"})
    void refusesAMissingGrammarSection(String section) {
        tools.jackson.databind.node.ObjectNode catalog = (tools.jackson.databind.node.ObjectNode) new CatalogSample(
            "polish-legal-notation"
        ).parsed();
        catalog.remove(section);
        assertThrows(
            FailedRunException.class,
            () -> new CatalogSample("polish-legal-notation").parsed(catalog.toString())
        );
    }

    @Test
    void requiresTheCapitalizedDefinedTermGrammar() {
        tools.jackson.databind.node.ObjectNode catalog = (tools.jackson.databind.node.ObjectNode) new CatalogSample(
            "polish-legal-notation"
        ).parsed();
        ((tools.jackson.databind.node.ObjectNode) catalog.get("introductions")).remove("definedTermPattern");
        assertThrows(
            FailedRunException.class,
            () -> new CatalogSample("polish-legal-notation").parsed(catalog.toString())
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "null", "{}", "[]", "{\"units\":[],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":\"\"}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":\"art. x\"}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":1}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":\"art.\",\"extra\":true}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":\"art.\"},{\"keyword\":\"art.\"}],\"unitPhrases\":{\"listJoins\":[\"i\"]}}",
            "{\"units\":[{\"keyword\":\"art.\"}]}",
            "{\"units\":[{\"keyword\":\"art.\"}],\"unitPhrases\":{}}",
            "{\"units\":[{\"keyword\":\"art.\"}],\"unitPhrases\":{\"listJoins\":[]}}",
            "{\"units\":[{\"keyword\":\"art.\"}],\"unitPhrases\":{\"listJoins\":[\"i\",\"i\"]}}",
            "{\"units\":[{\"keyword\":\"art.\"}],\"unitPhrases\":{\"listJoins\":[\"i\"],\"extra\":true}}",
            "{\"units\":[{\"keyword\":\"art.\"}],\"unitPhrases\":{\"listJoins\":[\"i\"]},\"extra\":true}"
        }
    )
    void refusesMalformedLegalNotationData(String text) {
        assertThrows(FailedRunException.class, () -> new CatalogSample("polish-legal-notation").parsed(text));
    }
}
