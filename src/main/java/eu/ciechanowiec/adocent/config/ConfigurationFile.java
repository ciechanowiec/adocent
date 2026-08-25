package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The configuration file of one project repository.
 *
 * <p>A project repository is allowed not to have one. A missing file is read as a configuration that
 * configures nothing, which is what makes every built-in default apply on its own.
 *
 * @param repository the project repository holding the file
 */
public record ConfigurationFile(ProjectRepository repository) {

    private static final String PATH = ".adocent/adocent.yaml";

    /**
     * Reads and parses the file, performing the first configuration validation action.
     *
     * @return the parsed configuration, or an empty mapping when the file is absent
     * @throws FailedRunException when the file cannot be read as one YAML document under the Core
     *                            Schema
     */
    public JsonNode parsed() {
        Path file = this.repository().required(this.repository().root().resolve(PATH)).value();
        return Files.isRegularFile(file)
            ? YamlText.at(file).parsed()
            : JsonMapper.builder().build().createObjectNode();
    }
}
