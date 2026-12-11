package eu.ciechanowiec.adocent.host.resource;

import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The definition the configuration schema gives one setting of the configuration file.
 *
 * <p>The schema is the one place a setting's built-in value is declared, so every reader of an
 * optional setting takes the value it falls back to from here rather than holding a copy of it.
 */
public final class SettingDefinition {

    private static final String PROPERTIES = "properties";

    private static final JsonNode SCHEMA = JsonMapper.shared().readTree(
        new CarriedResource("/reference/adocent.schema.json").text()
    );

    private final List<String> keys;

    /**
     * Names a setting of the configuration file.
     *
     * @param keys the keys that lead from the top of the configuration file to the setting, outermost first
     */
    public SettingDefinition(String... keys) {
        this.keys = List.of(keys);
    }

    /**
     * Gives the part of the configuration schema that defines this setting.
     *
     * @return the schema of the setting
     */
    public JsonNode schema() {
        JsonNode definition = SCHEMA;
        for (String key : this.keys) {
            definition = definition.required(PROPERTIES).required(key);
        }
        return definition;
    }

    /**
     * Gives the value the configuration schema declares for a configuration file that omits this setting.
     *
     * @return the declared default of the setting
     */
    public JsonNode defaultValue() {
        return this.schema().required("default");
    }
}
