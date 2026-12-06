package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.DockerCommand;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.watch.BrowserOpening;
import eu.ciechanowiec.adocent.worker.WorkerProject;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WatchRequestTest {

    private static final String TEXT = "= Preview Title\n\nA paragraph.\n";

    private static final String ENDING = """
        #!/bin/sh
        if [ "$1" = version ]; then
          echo 99.9.9
          exit 0
        fi
        exit 0
        """;

    private static final BrowserOpening NO_BROWSER = new BrowserOpening(List.of(), "");

    private final ByteArrayOutputStream produced;

    private final ConsoleStreams streams;

    WatchRequestTest() {
        this.produced = new ByteArrayOutputStream();
        this.streams = new ConsoleStreams(
            new PrintStream(this.produced, true, StandardCharsets.UTF_8),
            new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            false
        );
    }

    @Test
    void answersTheRequestsOfItsStandardInputInsideTheRuntimeImage(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        String requests = new UpdateRequest(1, FileDigests.read(workspace, List.of(WorkerProject.DOCUMENT))).line()
            + "\n";
        WatchRequest request = new WatchRequest(
            project.document(), new ShownPath(workspace),
            new ByteArrayInputStream(requests.getBytes(StandardCharsets.UTF_8)), NO_BROWSER
        );
        ExitCode code = request.performedIn(
            new ProjectEnvironment(this.streams, workspace, CommandRun.IN_IMAGE, IsolatedAccount.configured())
        );
        assertEquals(ExitCode.COMPLETED, code);
        WorkerAnswer answer = WorkerAnswer.of(
            this.produced.toString(StandardCharsets.UTF_8).lines().findFirst().orElseThrow()
        );
        assertTrue(assertInstanceOf(Rendered.class, answer).html().contains("A paragraph."));
    }

    /*
     * A host performs a lint itself, and the preview still starts the image, because only the half
     * inside it answers the requests the host sends.
     */
    @Test
    void failsOnTheHostWhenTheContainerEndsWithoutBeingAsked(@TempDir Path workspace, @TempDir Path directory) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        ContainerBoundary host = new ContainerBoundary(
            new RuntimeImageReference("/container/host-reference.txt"), ending(directory), new HostSystem("Mac OS X")
        );
        WatchRequest request = new WatchRequest(
            project.document(), new ShownPath(workspace), InputStream.nullInputStream(), NO_BROWSER
        );
        ProjectEnvironment environment = new ProjectEnvironment(
            this.streams, workspace, host, IsolatedAccount.configured()
        );
        FailedRunException failed = assertThrows(FailedRunException.class, () -> request.performedIn(environment));
        assertTrue(String.valueOf(failed.getMessage()).contains("runtime image stopped"), failed.getMessage());
        assertTrue(this.produced.toString(StandardCharsets.UTF_8).contains("Watching README.adoc"));
    }

    @Test
    void describesItselfTheWayThePersonWroteIt(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchRequest request = WatchRequest.of(project.document(), new ShownPath(workspace));
        assertEquals("watch " + project.document().value(), request.description());
        assertEquals("Watching README.adoc", request.label());
    }

    @SneakyThrows
    private static DockerCommand ending(Path directory) {
        Path executable = directory.resolve("docker");
        Files.writeString(executable, ENDING);
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwx------"));
        return new DockerCommand(executable.toString());
    }
}
