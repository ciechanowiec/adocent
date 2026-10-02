package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;

/**
 * The configuration file of one project repository.
 *
 * <p>A project repository has to have one. The file declares which adocent it is written for, and a
 * repository without it declares nothing, so a missing file stops the run rather than standing for a
 * configuration that configures nothing.
 *
 * @param repository the project repository holding the file
 */
public record ConfigurationFile(ProjectRepository repository) {

    static final String PATH = ".adocent/adocent.yaml";

    /**
     * Reads and parses the file, performing the first configuration validation actions.
     *
     * @return the parsed configuration
     * @throws FailedRunException when the project repository holds no configuration file, or when the
     *                            file cannot be read as one YAML document under the Core Schema
     */
    public JsonNode parsed() {
        Path file = this.repository().required(this.repository().root().resolve(PATH)).value();
        if (!Files.isRegularFile(file)) {
            throw new FailedRunException(
                "The configuration file %s is missing. Run 'adocent init'".formatted(PATH)
            );
        }
        return YamlText.at(file).parsed();
    }
}
