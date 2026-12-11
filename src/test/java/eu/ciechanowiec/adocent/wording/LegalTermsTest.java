package eu.ciechanowiec.adocent.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/*
 * The legal wording identities are read through the source catalog, so the list is compared with the
 * packaged source-record contract read independently: every form first, then the controlled values shape
 * after shape.
 */
class LegalTermsTest {

    @Test
    void listsEveryFormAndThenEveryControlledValueInCatalogOrder() {
        JsonNode catalog = new CarriedJson("source-records").parsed();
        List<LegalValue> expected = Stream.concat(
            catalog.get("legalForms").valueStream().map(form -> form.get("value").asString()),
            catalog.get("shapes").valueStream().filter(shape -> shape.has("values"))
                .flatMap(shape -> shape.get("values").valueStream()).map(JsonNode::asString)
        ).map(LegalValue::new).toList();
        assertEquals(expected, LegalTerms.all());
    }
}
