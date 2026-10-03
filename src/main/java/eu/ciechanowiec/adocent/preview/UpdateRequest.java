package eu.ciechanowiec.adocent.preview;

import java.util.Map;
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
 * @param update the number of the update, which every answer about it carries
 * @param files  the states of the watched files the update renders
 */
public record UpdateRequest(long update, FileStates files) {

    private static final String UPDATE = "update";

    private static final String FILES = "files";

    /**
     * Reads a request from the line the host wrote.
     *
     * @param line the line holding the request
     * @return the request
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the line holds no request
     */
    public static UpdateRequest of(String line) {
        JsonNode read = new ExchangeJson().parsed(line);
        Map<String, String> states = read.path(FILES).propertyStream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey, entry -> entry.getValue().asString(), (first, _) -> first,
                    TreeMap::new
                )
            );
        return new UpdateRequest(read.path(UPDATE).asLong(), FileStates.of(states));
    }

    /**
     * Writes the request as one line.
     *
     * @return the line holding the request
     */
    public String line() {
        ExchangeJson json = new ExchangeJson();
        ObjectNode written = json.object();
        written.put(UPDATE, this.update());
        ObjectNode states = written.putObject(FILES);
        this.files().states().forEach(states::put);
        return json.line(written);
    }
}
