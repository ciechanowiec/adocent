package eu.ciechanowiec.adocent.cli;

/**
 * Create a custom rule file carrying placeholder behavior.
 *
 * @param ruleName the PascalCase name the rule takes
 */
public record RuleCreateRequest(String ruleName) implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.unimplemented(this);
        return ExitCode.FAILED;
    }

    @Override
    public String description() {
        return "%s %s %s".formatted(CommandGrammar.RULE, CommandGrammar.CREATE, this.ruleName());
    }
}
