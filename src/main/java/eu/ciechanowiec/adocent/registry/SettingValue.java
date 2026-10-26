package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.host.FailedRunException;
import tools.jackson.databind.JsonNode;

/** A declared setting value whose Boolean and numeric meanings cannot be interchanged. */
public sealed interface SettingValue {

    /**
     * Reads one setting without coercing strings, numbers or Boolean values.
     *
     * @param type  the catalog's declared JSON type
     * @param value the value to read
     * @return the typed value
     */
    static SettingValue read(String type, JsonNode value) {
        if ("integer".equals(type) && value.isIntegralNumber() && value.canConvertToInt() && value.asInt() > 0) {
            return new Numeric(value.asInt());
        }
        if ("boolean".equals(type) && value.isBoolean()) {
            return new Flag(value.asBoolean());
        }
        throw new FailedRunException("A rule setting requires a value of type " + type);
    }

    /**
     * A positive numeric limit.
     *
     * @param value the limit
     */
    record Numeric(int value) implements SettingValue {
    }

    /**
     * A Boolean policy choice.
     *
     * @param value the selected policy
     */
    record Flag(boolean value) implements SettingValue {
    }
}
