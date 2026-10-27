package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;

/**
 * The configuration of one project repository, read and checked as a whole.
 *
 * <p>Commands that need document settings or rules read the complete configuration through this
 * validation boundary. Initialization separately reads only the repository guideline selection,
 * because synchronizing an upgrade must not require the old version declaration to match.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 */
public record ProjectConfiguration(Path workingDirectory) {

    /**
     * Reads the configuration file and performs every configuration validation action.
     *
     * @return the parsed and validated configuration
     * @throws FailedRunException when any validation action refuses the configuration
     */
    public JsonNode validated() {
        return this.validatedAgainst(new EffectiveRegistry(new RuleCatalog()));
    }

    /**
     * Reads the configuration file and checks it against a registry the run already holds, so the run
     * reads the rule catalog once.
     *
     * @param registry the rules available to the run
     * @return the parsed and validated configuration
     * @throws FailedRunException when any validation action refuses the configuration
     */
    public JsonNode validatedAgainst(EffectiveRegistry registry) {
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        JsonNode parsed = new ConfigurationFile(repository).parsed();
        new ConfigurationValidation(
            parsed, registry, new EmbeddedLanguageToolRules()
        ).validated(repository);
        return parsed;
    }
}
