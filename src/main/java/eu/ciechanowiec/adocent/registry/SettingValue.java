package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.host.FailedRunException;
import tools.jackson.databind.JsonNode;

/**
 * A declared setting value whose flag and numeric meanings cannot be interchanged.
 */
public sealed interface SettingValue permits SettingValue.Numeric, SettingValue.Flag {

    /**
     * Reads one setting without coercing strings, numbers or flags.
     *
     * @param type  the catalog's declared JSON type
     * @param value the value to read
     * @return the typed value
     * @throws FailedRunException when the supplied value does not have the declared type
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
     * A policy choice expressed as true or false.
     *
     * @param value the selected policy
     */
    record Flag(boolean value) implements SettingValue {
    }
}
