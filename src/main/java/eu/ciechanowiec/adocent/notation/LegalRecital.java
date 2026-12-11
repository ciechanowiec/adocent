package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The recital of an EU act, a unit outside the statutory hierarchy.
 *
 * <p>A reference names a recital by a full word in the case of its sentence, as in
 * {@code motywów 75 i 76 RODO}, and ends with its act like any other reference. The recital stands
 * before every statutory unit, at order 0.
 */
@UtilityClass
public final class LegalRecital {

    private static final JsonNode RECITAL = new CarriedJson("polish-legal-notation").parsed().get("recital");

    /**
     * Gives the recital as a unit a reference can name.
     *
     * @return the recital with its grammatical forms
     */
    public static LegalUnit unit() {
        return new LegalUnit(
            RECITAL.get("keyword").asString(), 0, RECITAL.get("designation").asString(), List.of(),
            RECITAL.get("forms").valueStream().map(JsonNode::asString).toList()
        );
    }

    /**
     * Gives every unit a reference can name: the recital and the statutory hierarchy.
     *
     * @return the recital followed by the statutory units in the order a reference writes them
     */
    public static List<LegalUnit> references() {
        return Stream.concat(Stream.of(unit()), PolishLegalNotation.units().stream()).toList();
    }
}
