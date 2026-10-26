package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.host.CarriedJson;
import java.util.List;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The bundled vocabulary of Polish legal notation, shared with the manual.
 */
@UtilityClass
public final class PolishLegalNotation {

    private static final JsonNode CATALOG = new CarriedJson("polish-legal-notation").parsed();

    /**
     * Gives the labels that introduce a legal unit identifier.
     *
     * @return the unit labels, including their punctuation
     */
    public static List<String> unitKeywords() {
        return CATALOG.get("units").valueStream().map(unit -> unit.get("keyword").asString()).toList();
    }

    /**
     * Gives the words that continue a list governed by a unit label.
     *
     * @return the conjunctions accepted in English and Polish prose
     */
    public static List<String> listJoins() {
        return CATALOG.get("unitPhrases").get("listJoins").valueStream().map(JsonNode::asString).toList();
    }
}
