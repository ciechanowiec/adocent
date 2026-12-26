package eu.ciechanowiec.adocent.host.resource;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A bundled usage catalog shared by the runtime and the manual.
 *
 * <p>Validation precedes navigation, so consumers can read declared fields without silently
 * substituting defaults for malformed distribution data. These resources are never project settings.
 *
 * @param name the catalog basename, without its extension
 */
public record CarriedJson(String name) {

    private static final String DIRECTORY = "/reference/";

    private static final Schema SCHEMA = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(new CarriedResource(DIRECTORY + "catalogs.schema.json").text());

    /**
     * Reads and validates the packaged catalog.
     *
     * @return its complete JSON value
     */
    public JsonNode parsed() {
        return this.parsed(new CarriedResource(DIRECTORY + this.name() + ".json").text());
    }

    /**
     * Validates supplied bytes with the same contract as a packaged catalog.
     *
     * @param text the catalog bytes decoded as UTF-8
     * @return the validated JSON value
     */
    public JsonNode parsed(String text) {
        JsonFactory factory = JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
        JsonMapper mapper = JsonMapper.builder(factory).enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();
        try {
            JsonNode value = mapper.readTree(text);
            List<Error> errors = SCHEMA.validate(mapper.createObjectNode().set(this.name(), value));
            if (!errors.isEmpty()) {
                throw new FailedRunException("The bundled catalog " + this.name() + " does not match its schema");
            }
            return value;
        } catch (JacksonException exception) {
            throw new FailedRunException("The bundled catalog " + this.name() + " is not readable JSON", exception);
        }
    }
}
