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
 */
record ContainerCrossing(DockerInvocation invocation, ConsoleStreams streams) {

    ExitCode handedOver(ContainerCommand command, Path workingDirectory) {
        ContainerRun run = ContainerRun.of(repository(command, workingDirectory), command);
        return ExitCode.of(new ContainerLauncher(this.invocation(), this.streams()).started(run));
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
