package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.resource.UsageManual;

/**
 * Writes the complete manual carried by this installation, without consulting a writing project.
 */
public record UsageRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(new UsageManual().text());
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.USAGE;
    }

    @Override
    public String label() {
        return "Writing the usage manual";
    }

    @Override
    public boolean worksOnProjectRepository() {
        return false;
    }
}
