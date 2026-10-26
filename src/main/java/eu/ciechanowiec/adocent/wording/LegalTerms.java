package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.LegalValue;
import eu.ciechanowiec.adocent.host.CarriedJson;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * Legal wording identities declared by the packaged source-record contract.
 */
@UtilityClass
final class LegalTerms {

    static List<LegalValue> all() {
        JsonNode catalog = new CarriedJson("source-records").parsed();
        Stream<String> forms = catalog.get("legalForms").valueStream().map(form -> form.get("value").asString());
        Stream<String> values = catalog.get("shapes").valueStream().filter(shape -> shape.has("values"))
            .flatMap(shape -> shape.get("values").valueStream()).map(JsonNode::asString);
        return Stream.concat(forms, values).map(LegalValue::new).toList();
    }
}
