package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.config.ProjectConfiguration;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;

/**
 * Everything one run has to establish about a project repository before it can name a rule.
 *
 * <p>The effective registry is the built-in catalog, and the configuration file is validated against
 * it, so an entry naming a rule the registry does not hold is refused before any document is read.
 * {@code lint}, {@code convert} and {@code rules} all need exactly this, which is why none of them
 * assembles it itself.
 *
 * @param repository    the project repository the run works in
 * @param registry      the rules available to the run
 * @param configuration the parsed and validated configuration file
 */
public record ProjectRuleSet(ProjectRepository repository, EffectiveRegistry registry, JsonNode configuration) {

    /**
     * Establishes the rule set of the repository owning a directory.
     *
     * @param workingDirectory the directory the run starts from
     * @return the rule set of the repository owning that directory
     * @throws FailedRunException when no repository owns the directory, or when the configuration file
     *                            is refused
     */
    public static ProjectRuleSet of(Path workingDirectory) {
        ProjectRepository repository = ProjectRepository.requiredAt(workingDirectory);
        EffectiveRegistry registry = new EffectiveRegistry(new RuleCatalog());
        return new ProjectRuleSet(
            repository, registry, new ProjectConfiguration(workingDirectory).validatedAgainst(registry)
        );
    }
}
