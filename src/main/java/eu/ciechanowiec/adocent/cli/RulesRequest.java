package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ControlledFiles;
import eu.ciechanowiec.adocent.output.RegistryJson;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;

/**
 * Write the complete effective registry.
 */
public record RulesRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        new ControlledFiles(environment.workingDirectory()).verified();
        environment.write(
            new RegistryJson(ProjectRuleSet.of(environment.workingDirectory())).text()
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.RULES;
    }
}
