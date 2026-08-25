package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.rule.RuleCreation;

/**
 * Create a custom rule file carrying placeholder behavior.
 *
 * @param ruleName the PascalCase name the rule takes
 */
public record RuleCreateRequest(String ruleName) implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(
            "Created %s".formatted(
                new RuleCreation(environment.workingDirectory(), this.ruleName()).performed()
            )
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return "%s %s %s".formatted(CommandGrammar.RULE, CommandGrammar.CREATE, this.ruleName());
    }
}
