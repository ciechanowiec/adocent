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
 * <p>The order the parts are established in is the whole point of gathering them: the custom rules
 * are compiled and loaded first, the effective registry is then the built-in catalog together with
 * them, and only then is the configuration file validated, so an entry naming a custom rule is
 * recognized rather than refused as unknown. Both {@code lint} and {@code rules} need exactly this,
 * which is why neither of them assembles it itself.
 *
 * @param repository    the project repository the run works in
 * @param custom        the custom rules the repository declares
 * @param registry      the rules available to the run
 * @param configuration the parsed and validated configuration file
 */
public record ProjectRuleSet(
    ProjectRepository repository, LoadedRules custom, EffectiveRegistry registry, JsonNode configuration
) {

    /**
     * Establishes the rule set of the repository owning a directory.
     *
     * @param workingDirectory the directory the run starts from
     * @return the rule set of the repository owning that directory
     * @throws FailedRunException when no repository owns the directory, when a custom rule fails to
     *                            compile or to load, or when the configuration file is refused
     */
    public static ProjectRuleSet of(Path workingDirectory) {
        ProjectRepository repository = ProjectRepository.requiredAt(workingDirectory);
        LoadedRules custom = new CustomRules(repository).loaded();
        EffectiveRegistry registry = custom.registry(new RuleCatalog());
        return new ProjectRuleSet(
            repository,
            custom,
            registry,
            new ProjectConfiguration(workingDirectory).validatedAgainst(registry)
        );
    }
}
