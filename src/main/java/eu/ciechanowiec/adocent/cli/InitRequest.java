package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.Initialization;

/**
 * Synchronize the project files of the repository with the states adocent defines.
 */
public record InitRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(new Initialization(environment.workingDirectory()).performed());
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.INIT;
    }
}
