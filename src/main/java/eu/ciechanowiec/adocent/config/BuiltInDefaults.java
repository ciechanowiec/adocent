package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The configuration values that apply when nothing configures them.
 *
 * <p>These are the same values the initialization command writes into a new project repository, read
 * from the same resource. A project that keeps the file adocent wrote therefore resolves exactly what
 * a project with no file at all resolves.
 */
public final class BuiltInDefaults {

    private static final String CARRIES_NONE = "The adocent JAR carries no built-in configuration";

    private static final String RESOURCE = "/initialization/.adocent/adocent.yaml";

    private final JsonNode configuration;

    /**
     * Reads the built-in configuration the JAR carries.
     */
    public BuiltInDefaults() {
        this.configuration = new YamlText(read()).parsed();
    }

    private static String read() {
        URL carried = Optional
            .ofNullable(BuiltInDefaults.class.getResource(RESOURCE))
            .orElseThrow(() -> new FailedRunException(CARRIES_NONE));
        try (InputStream source = carried.openStream()) {
            return new String(source.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the built-in configuration failed", exception);
        }
    }

    /**
     * Gives the built-in value of one required document fragment.
     *
     * @param key the fragment name under {@code document}
     * @return the built-in fragment, or an empty result when the built-in configuration omits it
     */
    public Optional<String> fragment(String key) {
        return Optional.ofNullable(this.configuration.get("document").get(key))
            .map(JsonNode::asString)
            .map(DocumentFragments::normalized);
    }
}
