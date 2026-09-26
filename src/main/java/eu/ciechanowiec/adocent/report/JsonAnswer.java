package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The machine answer of a command, read back so that a person can be shown it.
 *
 * <p>A command answers in JSON whether it ran where it stands or inside the runtime image, and the
 * report is a rendering of that answer rather than a second thing the command produces. Reading the
 * answer back is what lets the host draw the report of a run it did not perform, and what keeps the
 * two forms of one run from drifting apart.
 *
 * <p>An answer that cannot be read stops the run. Nothing here guesses at a shape it was not given,
 * because a report drawn from half an answer would state as complete what nothing established.
 *
 * @param root the array a command answered with
 */
record JsonAnswer(JsonNode root) {

    private static final String UNREADABLE = "The run answered with output adocent cannot read as JSON";

    /**
     * Reads one answer.
     *
     * @param json the text the command answered with
     * @return the answer, ready to be walked
     * @throws FailedRunException when the text is no JSON array
     */
    static JsonAnswer of(String json) {
        JsonNode read = new ObjectMapper().readTree(json);
        if (!read.isArray()) {
            throw new FailedRunException(UNREADABLE);
        }
        return new JsonAnswer(read);
    }

    /**
     * Walks what the answer holds.
     *
     * @return every entry of the answer, in the order the command wrote them
     */
    Stream<JsonNode> entries() {
        return this.root().valueStream();
    }

    /**
     * Reads a field holding text.
     *
     * @param entry the entry to read
     * @param field the name of the field
     * @return what the field holds
     * @throws FailedRunException when the entry carries no such field
     */
    static String text(JsonNode entry, String field) {
        return required(entry, field).stringValue();
    }

    /**
     * Reads a field holding a whole number.
     *
     * @param entry the entry to read
     * @param field the name of the field
     * @return what the field holds
     * @throws FailedRunException when the entry carries no such field
     */
    static int number(JsonNode entry, String field) {
        return required(entry, field).intValue();
    }

    /**
     * Reads a field naming a rule severity.
     *
     * @param entry the entry to read
     * @param field the name of the field
     * @return the severity the field names
     * @throws FailedRunException when the entry carries no such field or names no severity
     */
    static Severity weight(JsonNode entry, String field) {
        String label = text(entry, field);
        return Arrays.stream(Severity.values())
            .filter(severity -> severity.label().equals(label))
            .findFirst()
            .orElseThrow(
                () -> new FailedRunException(
                    "The answer of the run names the severity %s, which adocent never writes"
                        .formatted(label)
                )
            );
    }

    /**
     * Reads a field holding an object of answers.
     *
     * @param entry the entry to read
     * @param field the name of the field
     * @return the name of every field of that object whose value is true
     * @throws FailedRunException when the entry carries no such field
     */
    static Stream<String> affirmed(JsonNode entry, String field) {
        return required(entry, field).propertyStream()
            .filter(property -> property.getValue().booleanValue())
            .map(Map.Entry::getKey);
    }

    private static JsonNode required(JsonNode entry, String field) {
        JsonNode value = entry.path(field);
        if (value.isMissingNode()) {
            throw new FailedRunException("The answer of the run names no %s".formatted(field));
        }
        return value;
    }
}
