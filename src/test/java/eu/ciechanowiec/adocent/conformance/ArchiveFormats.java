package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.host.CarriedJson;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * The archive suffixes shared by extraction and the manual.
 */
record ArchiveFormats() {

    List<String> suffixes() {
        return new CarriedJson("source-formats").parsed().get("formats").valueStream()
            .flatMap(format -> format.get("suffixes").valueStream()).map(JsonNode::asString).toList();
    }
}
