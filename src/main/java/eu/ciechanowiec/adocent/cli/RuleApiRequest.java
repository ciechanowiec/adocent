package eu.ciechanowiec.adocent.cli;

/**
 * Write the custom rule API as Java declarations and one complete example.
 */
public record RuleApiRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.unimplemented(this);
        return ExitCode.FAILED;
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.RULE, CommandGrammar.API);
    }
}
