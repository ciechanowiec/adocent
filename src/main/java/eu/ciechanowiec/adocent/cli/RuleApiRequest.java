package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.rule.CustomRuleApi;

/**
 * Write the custom rule API as Java declarations and one complete example.
 */
public record RuleApiRequest() implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(new CustomRuleApi().text());
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.RULE, CommandGrammar.API);
    }
}
