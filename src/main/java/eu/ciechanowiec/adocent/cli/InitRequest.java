package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.Initialization;
import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.Synchronization;
import eu.ciechanowiec.adocent.report.ChangedFile;
import eu.ciechanowiec.adocent.report.ProjectSetup;
import eu.ciechanowiec.adocent.report.SynchronizationReport;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Set the project repository up where it is missing and synchronize its project files with the states
 * adocent defines.
 */
public record InitRequest() implements CommandRequest {

    private static final String LABEL = "Synchronizing the project files";

    private static final Map<Synchronization.Change, String> WRITTEN = Map.of(
        Synchronization.Change.CREATED, SynchronizationReport.CREATED,
        Synchronization.Change.UPDATED, SynchronizationReport.UPDATED
    );

    /*
     * The files are named relative to the directory the run was started in, the way the author reads
     * them from there, and the files the run left as they were are counted rather than named.
     */
    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        Synchronization synchronization = new Initialization(
            environment.workingDirectory(), environment.account()
        ).performed();
        ShownPath shown = new ShownPath(environment.workingDirectory().toAbsolutePath().normalize());
        List<ChangedFile> changed = synchronization.files().stream()
            .filter(file -> WRITTEN.containsKey(file.change()))
            .map(
                file -> new ChangedFile(
                    shown.of(file.path()), Optional.ofNullable(WRITTEN.get(file.change())).orElseThrow()
                )
            )
            .toList();
        long unchanged = synchronization.files().size() - (long) changed.size();
        ProjectSetup setup = new ProjectSetup(
            synchronization.repositoryCreated(),
            synchronization.commit().map(commit -> "%s %s".formatted(commit.abbreviated(), commit.subject())),
            synchronization.tree()
        );
        environment.write(
            new SynchronizationReport(changed, unchanged, setup, new JarVersion().reported(), environment.elapsed())
                .text(environment.decoration())
        );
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
