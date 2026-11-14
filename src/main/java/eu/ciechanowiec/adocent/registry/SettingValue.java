package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.host.FailedRunException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;

/**
 * A declared setting value, which is a positive numeric limit.
 *
 * @param value the limit
 */
public record SettingValue(int value) {

    /**
     * Reads one setting without coercing a string, a fraction or a flag to a number.
     *
     * @param value the value to read
     * @return the typed value
     * @throws FailedRunException when the supplied value is not a positive integer
     */
    public static SettingValue read(JsonNode value) {
        if (value.isIntegralNumber() && value.canConvertToInt() && value.asInt() > 0) {
            return new SettingValue(value.asInt());
        }
        throw new FailedRunException("A rule setting requires a value of type integer");
    }

    /**
     * Writes the setting as a JSON number.
     *
     * @param generator the command answer being written
     * @param name      the property naming the language or setting
     */
    public void written(JsonGenerator generator, String name) {
        generator.writeNumberProperty(name, this.value());
    }
}
