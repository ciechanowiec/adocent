package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.host.ControlledFiles;
import eu.ciechanowiec.adocent.host.IgnoredPaths;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.lint.LintResult;
import eu.ciechanowiec.adocent.lint.LintRun;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.output.LintJson;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.FindingsReport;
import eu.ciechanowiec.adocent.report.ReportedLint;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.util.List;
import java.util.Optional;

/**
 * Run the effective registry over one document.
 *
 * <p>A lint run always produces the same JSON, and what the person sees is either that JSON or the
 * report drawn from it. The container is therefore always asked for the JSON, whichever form the
 * person asked for, and the host draws the report from what came back. One answer, read twice.
 *
 * @param document the document to check
 * @param json     whether the person asked for the machine answer rather than the report
 * @param shown    how the report names the document to the person who asked for it
 */
public record LintRequest(SafePath document, boolean json, ShownPath shown) implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        new ControlledFiles(environment.workingDirectory()).verified();
        new IgnoredPaths(
            ProjectRepository.requiredAt(environment.workingDirectory()), environment.account().git()
        ).verified();
        LintResult result = new LintRun(
            ProjectRuleSet.of(environment.workingDirectory()), this.document()
        ).result();
        environment.write(
            this.presented(
                new LintJson(result).text(), environment.elapsed(), environment.decoration()
            )
        );
        return result.findings().stream().anyMatch(RaisedFinding::weighs)
            ? ExitCode.ERROR_FINDINGS
            : ExitCode.COMPLETED;
    }

    /*
     * An answer that is not there is not drawn. A container that returned an exit code adocent
     * returns and produced nothing has answered nothing, and a report of no findings would state as
     * established what nothing established.
     */
    @Override
    public String presented(String produced, Elapsed elapsed, Decoration decoration) {
        if (this.json() || produced.isBlank()) {
            return produced;
        }
        return new FindingsReport(ReportedLint.of(produced), this.name(), elapsed).text(decoration);
    }

    @Override
    public Optional<ContainerCommand> containerCommand() {
        return Optional.of(
            new ContainerCommand(
                CommandGrammar.LINT, List.of(this.document()), List.of(CommandGrammar.JSON_OPTION)
            )
        );
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.LINT, this.document().value());
    }

    @Override
    public String label() {
        return "Linting %s".formatted(this.name());
    }

    private String name() {
        return this.shown().of(this.document().value());
    }
}
