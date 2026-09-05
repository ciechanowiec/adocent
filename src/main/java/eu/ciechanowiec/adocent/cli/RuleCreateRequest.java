package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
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
            this.presented(
                "Created %s".formatted(
                    new RuleCreation(environment.workingDirectory(), this.ruleName()).performed()
                ),
                environment.elapsed(),
                environment.decoration()
            )
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return decoration.succeeded() + produced;
    }

    @Override
    public String description() {
        return "%s %s %s".formatted(CommandGrammar.RULE, CommandGrammar.CREATE, this.ruleName());
    }

    @Override
    public String label() {
        return "Creating the custom rule %s".formatted(this.ruleName());
    }
}
