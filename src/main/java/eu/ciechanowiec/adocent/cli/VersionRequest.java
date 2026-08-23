package eu.ciechanowiec.adocent.cli;

/**
 * Write the JAR version and the matching runtime image reference.
 */
public record VersionRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.unimplemented(this);
        return ExitCode.FAILED;
    }

    @Override
    public String description() {
        return CommandGrammar.VERSION;
    }
}
