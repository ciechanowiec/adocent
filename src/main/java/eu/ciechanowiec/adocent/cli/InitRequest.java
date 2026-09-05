package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.Initialization;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;

/**
 * Synchronize the project files of the repository with the states adocent defines.
 */
public record InitRequest() implements CommandRequest {

    private static final String LABEL = "Synchronizing the project files";

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(
            this.presented(
                new Initialization(environment.workingDirectory()).performed(),
                environment.elapsed(),
                environment.decoration()
            )
        );
        return ExitCode.COMPLETED;
    }

    /*
     * The counts a synchronization ends with are already a sentence a person reads, so what showing
     * them adds is the mark that says the run did what it was asked.
     */
    @Override
    public String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return decoration.succeeded() + produced;
    }

    @Override
    public String description() {
        return CommandGrammar.INIT;
    }

    @Override
    public String label() {
        return LABEL;
    }
}
