package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.output.RegistryJson;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.Optional;

/**
 * Write the complete effective registry.
 *
 * <p>The registry is written without the controlled files being compared first. That comparison
 * guards the reading of a document against a guideline or a schema adocent did not write, and this
 * command reads no document: what it answers with is the registry the configuration of the project
 * asks for, and the schema that configuration is held to is the one the JAR carries. Comparing here
 * would stop a run the specification defines no failure for, on a drift that could not reach the
 * answer.
 */
public record RulesRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(
            new RegistryJson(ProjectRuleSet.of(environment.workingDirectory())).text()
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public Optional<ContainerCommand> containerCommand() {
        return Optional.of(new ContainerCommand(CommandGrammar.RULES));
    }

    @Override
    public String description() {
        return CommandGrammar.RULES;
    }
}
