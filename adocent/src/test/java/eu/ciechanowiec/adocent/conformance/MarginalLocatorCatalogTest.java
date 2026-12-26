package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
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
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        catalog.set("rejectedLocators", JsonMapper.shared().readTree(entries));
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }

    @Test
    void requiresTheRejectedLocatorCatalog() {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        catalog.remove("rejectedLocators");
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }
}
