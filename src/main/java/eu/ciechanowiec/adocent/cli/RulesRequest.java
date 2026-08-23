package eu.ciechanowiec.adocent.cli;

/**
 * Write the complete effective registry.
 */
public record RulesRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.unimplemented(this);
        return ExitCode.FAILED;
    }

    @Override
    public String description() {
        return CommandGrammar.RULES;
    }
}
