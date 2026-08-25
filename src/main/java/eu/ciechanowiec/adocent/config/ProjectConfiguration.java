package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;

/**
 * The configuration of one project repository, read and checked as a whole.
 *
 * <p>This is the one way into the configuration. Reading it always validates it first, so no part of
 * adocent ever holds a configuration that was only partly checked.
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
     * Reads the configuration file and checks it against a registry that already holds the custom
     * rules of the repository.
     *
     * <p>A configuration file may name a custom rule, and a custom rule is known only once it has
     * been compiled and loaded. A run that has done that hands the registry in here, so that such an
     * entry is recognized rather than refused as naming an unknown rule.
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
