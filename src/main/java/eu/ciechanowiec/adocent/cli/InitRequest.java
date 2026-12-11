package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.initialization.Initialization;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.SetupReport;
import eu.ciechanowiec.adocent.report.SynchronizationReport;

/**
 * Set the project repository up where it is missing and synchronize its project files with the states
 * adocent defines.
 */
public record InitRequest() implements CommandRequest {

    private static final String LABEL = "Synchronizing the project files";

    /*
     * A run that made the initial commit set a project up, and its report shows what the project now
     * holds and what to do next. Any other run synchronized a project already in use, and its report
     * names what changed.
     */
    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        Synchronization synchronization = new Initialization(
            environment.workingDirectory(), environment.account()
        ).performed();
        ShownPath shown = new ShownPath(environment.workingDirectory().toAbsolutePath().normalize());
        String version = new JarVersion().reported();
        Decoration decoration = environment.decoration();
        String report = SetupReport.of(synchronization, shown, version, environment.elapsed())
            .map(setup -> setup.text(decoration))
            .orElseGet(
                () -> SynchronizationReport.of(synchronization, shown, version, environment.elapsed())
                    .text(decoration)
            );
        environment.write(report);
        return ExitCode.COMPLETED;
    }

    @Override
    public String description() {
        return CommandGrammar.INIT;
    }

    @Override
    public String label() {
        return LABEL;
    }
}
