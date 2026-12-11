package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The archive suffixes shared by extraction and the manual.
 */
@UtilityClass
final class ArchiveFormats {

    static List<String> suffixes() {
        return new CarriedJson("source-formats").parsed().get("formats").valueStream()
            .flatMap(format -> format.get("suffixes").valueStream()).map(JsonNode::asString).toList();
    }
}
