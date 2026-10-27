package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class MarginalLocatorCatalogTest {

    @Test
    void suppliesTheFourRejectedSpellingsWithoutCaseFolding() {
        assertEquals(List.of("Nb", "Nb.", "nb.", "nb"), PolishLegalNotation.rejectedLocators());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[\"\"]", "[\" Nb\"]", "[\"Nb \"]", "[\"Nb\",\"Nb\"]", "[{}]"})
    void rejectsMissingPaddedDuplicatedOrUnstructuredLocatorLabels(String entries) {
        ObjectNode catalog = (ObjectNode) new CarriedJson("polish-legal-notation").parsed();
        catalog.set("rejectedLocators", JsonMapper.shared().readTree(entries));
        assertThrows(
            FailedRunException.class, () -> new CarriedJson("polish-legal-notation").parsed(catalog.toString())
        );
    }

    @Test
    void requiresTheRejectedLocatorCatalog() {
        ObjectNode catalog = (ObjectNode) new CarriedJson("polish-legal-notation").parsed();
        catalog.remove("rejectedLocators");
        assertThrows(
            FailedRunException.class, () -> new CarriedJson("polish-legal-notation").parsed(catalog.toString())
        );
    }
}
