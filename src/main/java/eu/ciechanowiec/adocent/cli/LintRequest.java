package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.document.engine.RubyRuntime;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.lint.LintPreflight;
import eu.ciechanowiec.adocent.lint.LintResult;
import eu.ciechanowiec.adocent.lint.RaisedFinding;
import eu.ciechanowiec.adocent.output.LintJson;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.FindingsReport;
import eu.ciechanowiec.adocent.report.Progress;
import eu.ciechanowiec.adocent.report.ReportedLint;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Run the effective registry over one document.
 *
 * <p>A lint run always produces the same JSON, and what the person sees is either that JSON or the
 * report drawn from it. One answer, read twice.
 *
 * @param document the document to check
 * @param json     whether the person asked for the machine answer rather than the report
 * @param shown    how the report names the document to the person who asked for it
 */
public record LintRequest(SafePath document, boolean json, ShownPath shown) implements CommandRequest {

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        RubyRuntime.startingAhead();
        LintResult result = this.checked(environment);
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
     * The check is drawn over by the progress of the run, and only the check. The progress is taken
     * back before the report is written, so the report starts on a line of its own, and a check that
     * stops the run takes it back as well, so its diagnostic is never drawn over.
     */
    private LintResult checked(ProjectEnvironment environment) {
        try (Progress _ = environment.progress(this.label())) {
            Path root = ProjectRepository.requiredAt(this.document().value()).root();
            return new LintPreflight(root, environment.account().git())
                .checked(this.document());
        }
    }

    private String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return this.json()
            ? produced
            : new FindingsReport(ReportedLint.of(produced), this.name(), elapsed).text(decoration);
    }

    @Override
    public Optional<ProjectRepository> project(Path workingDirectory) {
        return ProjectRepository.discoveredFrom(this.document().value());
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
