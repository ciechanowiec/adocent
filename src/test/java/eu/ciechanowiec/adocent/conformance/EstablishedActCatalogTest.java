package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ObjectNode;

/**
 * The closed catalog of established act names agrees with the titles it names and refuses an incomplete entry.
 */
class EstablishedActCatalogTest {

    private static final String CATALOG = "polish-legal-notation";

    @Test
    void namesOnlyTheConstitutionAndTheDataProtectionRegulation() {
        assertEquals(
            List.of("Konstytucja", "RODO"),
            PolishLegalNotation.establishedActs().stream().map(EstablishedAct::name).toList()
        );
    }

    @Test
    void identifiesEveryIntroducedNameWithinItsOwnTitle() {
        List<EstablishedAct> introduced = PolishLegalNotation.establishedActs().stream()
            .filter(EstablishedAct::introduced).toList();
        assertEquals(List.of("RODO"), introduced.stream().map(EstablishedAct::name).toList());
        assertTrue(introduced.stream().allMatch(act -> act.identifiedBy(act.title()) && act.spelledBy(act.name())));
    }

    @Test
    void spellsAnUnintroducedNameByTheInitialsOfItsTitle() {
        EstablishedAct constitution = PolishLegalNotation.establishedActs().getFirst();
        assertTrue(constitution.spelledBy("K.R.P."));
        assertTrue(constitution.title().startsWith(constitution.name() + " "));
        assertEquals(
            constitution.letters(), constitution.title().replaceAll(" z .*", "").replaceAll("(\\p{L})\\p{L}* ?", "$1")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "title", "introduction", "letters", "rejectedQualifiers"})
    void refusesAMissingField(String field) {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        ((ObjectNode) catalog.get("establishedActs").get(1)).remove(field);
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }

    @Test
    void refusesAnIntroducedNameWithoutAnIdentifier() {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        ((ObjectNode) catalog.get("establishedActs").get(1)).remove("identifier");
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }

    @Test
    void refusesAnIdentifierForANameThatNeedsNoIntroduction() {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        ((ObjectNode) catalog.get("establishedActs").get(0)).put("identifier", "1997/78");
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }

    @Test
    void refusesAnUnknownIntroduction() {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        ((ObjectNode) catalog.get("establishedActs").get(0)).put("introduction", "before-title");
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }
}
