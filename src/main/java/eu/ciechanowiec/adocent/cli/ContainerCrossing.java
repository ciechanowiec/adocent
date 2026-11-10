package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;

/*
 * A container command on its way into the runtime image.
 *
 * The command is not performed on this side of the boundary at all. It is restated for the copy of
 * adocent the image carries, the repository it works on is mounted, and the code that comes back is
 * read as the exit code of the run, because the container is the one that ran the command.
 *
 * What comes back beside the code is the machine answer the container produced, and showing it is
 * this side's work rather than the container's. The container has no terminal, is told nothing about
 * the one the run was started from, and could not decide anything about it if it were.
 */
record ContainerCrossing(DockerInvocation invocation, ProjectEnvironment environment) {

    ExitCode handedOver(CommandRequest request, ContainerCommand command) {
        ContainerRun run = ContainerRun.of(
            repository(command, this.environment().workingDirectory()), command, this.environment().account().git()
        );
        ContainerAnswer answered = new ContainerLauncher(
            this.invocation(), this.environment().streams()
        ).started(run, request.label());
        return this.written(request, answered);
    }

    /*
     * A run that did not finish is shown nothing, because its answer is the diagnostic the container
     * already reported and a report drawn over the top of it would say a command completed. A request
     * with nothing to show is written nothing rather than an empty line.
     */
    private ExitCode written(CommandRequest request, ContainerAnswer answered) {
        ExitCode code = ExitCode.of(answered.code());
        String shown = code == ExitCode.FAILED
            ? ""
            : request.presented(
                answered.output(), this.environment().elapsed(), this.environment().decoration()
            );
        if (!shown.isEmpty()) {
            this.environment().write(shown);
        }
        return code;
    }

    /*
     * The repository that gets mounted is the one holding what the command names, which is the same
     * repository the named path was already discovered and verified against. A command naming nothing
     * works on the repository the run was started in.
     */
    private static ProjectRepository repository(ContainerCommand command, Path workingDirectory) {
        return ProjectRepository.requiredAt(
            command.inputs().stream().findFirst().map(SafePath::value).orElse(workingDirectory)
        );
    }
}
