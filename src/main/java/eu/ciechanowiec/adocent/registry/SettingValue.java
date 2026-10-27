package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.host.FailedRunException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;

/**
 * A declared setting value whose flag and numeric meanings cannot be interchanged.
 */
public sealed interface SettingValue permits SettingValue.Numeric, SettingValue.Flag {

    /**
     * Writes the setting as its native JSON type without coercing a flag to a number.
     *
     * @param generator the command answer being written
     * @param name      the property naming the language or setting
     */
    void written(JsonGenerator generator, String name);

    /**
     * Reads one setting without coercing strings, numbers or flags.
     *
     * @param type  the catalog's declared JSON type
     * @param value the value to read
     * @return the typed value
     * @throws FailedRunException when the supplied value does not have the declared type
     */
    static SettingValue read(String type, JsonNode value) {
        return switch (type) {
            case "integer" -> numeric(value);
            case "boolean" -> flag(value);
            case null, default -> throw new FailedRunException("A rule setting requires a value of type " + type);
        };
    }

    private static SettingValue numeric(JsonNode value) {
        if (value.isIntegralNumber() && value.canConvertToInt() && value.asInt() > 0) {
            return new Numeric(value.asInt());
        }
        throw new FailedRunException("A rule setting requires a value of type integer");
    }

    private static SettingValue flag(JsonNode value) {
        if (value.isBoolean()) {
            return new Flag(value.asBoolean());
        }
        throw new FailedRunException("A rule setting requires a value of type boolean");
    }

    /**
     * A positive numeric limit.
     *
     * @param value the limit
     */
    record Numeric(int value) implements SettingValue {

        @Override
        public void written(JsonGenerator generator, String name) {
            generator.writeNumberProperty(name, this.value());
        }
    }

    /**
     * A policy choice expressed as true or false.
     *
     * @param value the selected policy
     */
    record Flag(boolean value) implements SettingValue {

        @Override
        public void written(JsonGenerator generator, String name) {
            generator.writeBooleanProperty(name, this.value());
        }
    }
}
