package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The adocent version a configuration file declares.
 *
 * <p>A configuration file is written against one adocent, and a later adocent reading the same keys
 * can take them to mean something else. Declaring the version turns that skew into a diagnostic
 * naming both versions, instead of a failure further down that names neither.
 *
 * <p>The versions have to match exactly rather than fall in a range, because a range would have to
 * say which versions configure each other and adocent states no such compatibility.
 *
 * @param configuration the parsed configuration file
 * @param running       the version of the running adocent
 */
public record ConfiguredVersion(JsonNode configuration, String running) {

    private static final String KEY = "version";

    /**
     * Reads the version the running copy of the JAR was built as.
     *
     * @param configuration the parsed configuration file
     */
    public ConfiguredVersion(JsonNode configuration) {
        this(configuration, new JarVersion().reported());
    }

    /**
     * Checks the declared version against the version of the running adocent.
     *
     * @throws FailedRunException when the configuration file declares no version, or declares one
     *                            other than the version of the running adocent
     */
    void validated() {
        String declared = this.declared();
        if (!declared.equals(this.running())) {
            throw new FailedRunException(
                "The configuration file declares adocent %s but this adocent is %s. %s".formatted(
                    declared, this.running(), this.remedy()
                )
            );
        }
    }

    /*
     * The schema requires the key, so a configuration that reached this check carries it. The absence
     * is answered rather than dereferenced anyway, because the record is constructible on its own and
     * reading a value out of a key that is not there would answer with a null.
     */
    private String declared() {
        return Optional.ofNullable(this.configuration().get(KEY))
            .map(JsonNode::asString)
            .orElseThrow(
                () -> new FailedRunException(
                    "The configuration file declares no adocent version. %s".formatted(this.remedy())
                )
            );
    }

    private String remedy() {
        return "Set %s in %s to %s".formatted(KEY, ConfigurationFile.PATH, this.running());
    }
}
