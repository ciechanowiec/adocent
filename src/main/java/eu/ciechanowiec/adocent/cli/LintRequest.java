package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ControlledFiles;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.lint.LintRun;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.output.FindingsJson;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.List;

/**
 * Run the effective registry over one document.
 *
 * @param document the document to check
 */
public record LintRequest(SafePath document) implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        new ControlledFiles(environment.workingDirectory()).verified();
        List<RaisedFinding> found = new LintRun(
            ProjectRuleSet.of(environment.workingDirectory()), this.document()
        ).findings();
        environment.write(new FindingsJson(found).text());
        return found.stream().anyMatch(RaisedFinding::weighs)
            ? ExitCode.ERROR_FINDINGS
            : ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.LINT, this.document().value());
    }
}
