package eu.ciechanowiec.adocent.preview;

import eu.ciechanowiec.adocent.host.FailedRunException;
import lombok.experimental.UtilityClass;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The JSON both sides of the exchange write and read, one object to a line.
 *
 * <p>A line the other side wrote and this side can't read means the two sides stopped speaking the
 * same exchange, which no later line can repair, so it stops the reading with a diagnostic naming it.
 */
@UtilityClass
final class ExchangeJson {

    private static final JsonMapper MAPPER = JsonMapper.shared();

    static ObjectNode object() {
        return MAPPER.createObjectNode();
    }

    /**
     * Opens the object one answer is written as.
     *
     * @param update the number of the update the answer is about
     * @param kind   what kind of answer it is
     * @return the object, holding the two fields every answer carries
     */
    static ObjectNode answer(long update, String kind) {
        ObjectNode written = object();
        written.put(WorkerAnswer.UPDATE, update);
        written.put(WorkerAnswer.ANSWER, kind);
        return written;
    }

    static ArrayNode array() {
        return MAPPER.createArrayNode();
    }

    static String line(JsonNode written) {
        return MAPPER.writeValueAsString(written);
    }

    /**
     * Reads one line as the JSON object it holds.
     *
     * @param line the line the other side wrote
     * @return the object the line holds
     * @throws FailedRunException when the line holds no JSON object
     */
    static JsonNode parsed(String line) {
        try {
            JsonNode read = MAPPER.readTree(line);
            if (!read.isObject()) {
                throw new FailedRunException(unreadable(line));
            }
            return read;
        } catch (JacksonException exception) {
            throw new FailedRunException(unreadable(line), exception);
        }
    }

    private static String unreadable(String line) {
        return "The preview exchange carried a line it can't read: %s".formatted(line);
    }
}
