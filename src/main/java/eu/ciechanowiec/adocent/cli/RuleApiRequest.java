package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.rule.CustomRuleApi;

/**
 * Write the custom rule API as Java declarations and one complete example.
 */
public record RuleApiRequest() implements CommandRequest {

    private static final String LABEL = "Writing the custom rule API";

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(
            this.presented(
                new CustomRuleApi().text(), environment.elapsed(), environment.decoration()
            )
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.RULE, CommandGrammar.API);
    }

    @Override
    public String label() {
        return LABEL;
    }

    /**
     * Writes an API the JAR carries, and so is asked nothing about the repository it was run in. The
     * command works where no project repository exists at all, and is left alone where one does.
     *
     * @return always {@code false}
     */
    @Override
    public boolean worksOnProjectRepository() {
        return false;
    }
}
