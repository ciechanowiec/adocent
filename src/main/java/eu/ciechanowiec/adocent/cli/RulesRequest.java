package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.output.RegistryJson;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.RegistryReport;
import eu.ciechanowiec.adocent.report.ReportedRule;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;

/**
 * Write the complete effective registry.
 *
 * <p>The registry is written without the controlled files being compared first. That comparison
 * guards the reading of a document against a guideline adocent did not write, and this
 * command reads no document: what it answers with is the registry the configuration of the project
 * asks for, and the schema that configuration is held to is the one the JAR carries. Comparing here
 * would stop a run the specification defines no failure for, on a drift that could not reach the
 * answer.
 *
 * @param json whether the person asked for the machine answer rather than the listing
 */
public record RulesRequest(boolean json) implements CommandRequest {

    private static final String LABEL = "Reading the effective registry";

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        String produced = new RegistryJson(
            ProjectRuleSet.of(environment.workingDirectory())
        ).text();
        environment.write(
            this.presented(produced, environment.elapsed(), environment.decoration())
        );
        return ExitCode.COMPLETED;
    }

    @Override
    public String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return this.json()
            ? produced
            : new RegistryReport(ReportedRule.listedIn(produced), elapsed).text(decoration);
    }

    @Override
    public String description() {
        return CommandGrammar.RULES;
    }

    @Override
    public String label() {
        return LABEL;
    }
}
