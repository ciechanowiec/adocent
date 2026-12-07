package eu.ciechanowiec.adocent.preview;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The host asking for one update of the document, as the watched files stood when it read them.
 *
 * <p>The states travel with the request so the copy of adocent inside the image can tell whether it
 * sees those files the way the host saw them before it renders anything. A view of the repository
 * that lags behind the host would otherwise render a state the host has already left.
 *
 * <p>The request also names the committed objects whose bytes the host already holds, so an answer
 * showing an image as the last commit holds it sends those bytes only once.
 *
 * @param update    the number of the update, which every answer about it carries
 * @param files     the states of the watched files the update renders
 * @param committed the committed objects whose bytes the host already holds
 */
public record UpdateRequest(long update, FileDigests files, Set<String> committed) {

    private static final String UPDATE = "update";

    private static final String FILES = "files";

    private static final String COMMITTED = "committed";

    /**
     * Copies the objects so that the request states what it was given.
     */
    public UpdateRequest {
        committed = Set.copyOf(committed);
    }

    /**
     * Asks for an update from a host that holds no committed bytes.
     *
     * @param update the number of the update, which every answer about it carries
     * @param files  the states of the watched files the update renders
     */
    public UpdateRequest(long update, FileDigests files) {
        this(update, files, Set.of());
    }

    @Override
    public Set<String> committed() {
        return Set.copyOf(this.committed);
    }

    /**
     * Reads a request from the line the host wrote.
     *
     * @param line the line holding the request
     * @return the request
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the line holds no request
     */
    public static UpdateRequest of(String line) {
        JsonNode read = ExchangeJson.parsed(line);
        Map<String, String> states = read.path(FILES).propertyStream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey, entry -> entry.getValue().asString(), (first, _) -> first,
                    TreeMap::new
                )
            );
        Set<String> committed = read.path(COMMITTED).valueStream()
            .filter(JsonNode::isString)
            .map(JsonNode::asString)
            .collect(Collectors.toUnmodifiableSet());
        return new UpdateRequest(read.path(UPDATE).asLong(), FileDigests.of(states), committed);
    }

    /**
     * Writes the request as one line.
     *
     * @return the line holding the request
     */
    public String line() {
        ObjectNode written = ExchangeJson.object();
        written.put(UPDATE, this.update());
        ObjectNode states = written.putObject(FILES);
        this.files().states().forEach(states::put);
        this.committed().stream().sorted().forEach(written.putArray(COMMITTED)::add);
        return ExchangeJson.line(written);
    }
}
