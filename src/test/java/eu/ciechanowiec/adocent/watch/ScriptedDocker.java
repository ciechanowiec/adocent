package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerCommand;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import lombok.SneakyThrows;

/*
 * A real executable that adocent calls in the place of the docker command for a preview.
 *
 * It answers the preflight the way a running daemon does, and a container run the way a container of
 * the runtime image would if it answered the first request with the lines kept beside it. It writes
 * down the arguments it was called with and every request it read, and it ends when its standard
 * input closes, as the copy of adocent inside the image does.
 */
record ScriptedDocker(Path executable, Path arguments, Path requests) {

    /**
     * The file a container that ignores its closed input writes its process identifier to.
     */
    static final String PID = "pid.txt";

    static final String IMAGE = "ghcr.io/ciechanowiec/adocent@sha256:" + "0123456789abcdef".repeat(4);

    private static final String RENDERED
        = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"<p>x</p>\",\"marks\":[],\"files\":[\"README.adoc\"]}\n";

    private static final String INTERRUPTED = "{\"update\":1,\"answer\":\"lint-failed\",\"reason\":\"interrupted\"}\n";

    private static final String SCRIPT = """
        #!/bin/sh
        if [ "$1" = version ]; then
          echo 99.9.9
          exit 0
        fi
        printf '%s\\n' "$@" > 'ARGUMENTS'
        echo 'a diagnostic of the container' >&2
        echo >&2
        IFS= read -r line || exit 0
        printf '%s\\n' "$line" >> 'REQUESTS'
        cat 'ANSWERS'
        BODY
        """;

    private static final String STUBBORN = """
        #!/bin/sh
        if [ "$1" = version ]; then
          echo 99.9.9
          exit 0
        fi
        echo $$ > 'PIDFILE'
        while true; do
          sleep 1
        done
        """;

    private static final String SERVING = """
        while IFS= read -r line; do
          printf '%s\\n' "$line" >> 'REQUESTS'
        done
        """;

    /**
     * Writes an executable that answers the first request with the given lines and then reads every
     * further request until its standard input closes.
     *
     * @param directory the directory to write the executable into
     * @param answers   the lines the executable answers the first request with
     * @return the executable, together with the files it writes down
     */
    static ScriptedDocker answering(Path directory, String answers) {
        return written(directory, answers, SERVING);
    }

    /**
     * Writes an executable that answers the first request with a rendering, reads every further
     * request, and answers once its standard input closes that the lint of that rendering was
     * interrupted, as a container whose lint the closing of the run interrupted does.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the files it writes down
     */
    @SneakyThrows
    static ScriptedDocker interruptedOnClose(Path directory) {
        Path farewells = directory.resolve("farewell.txt");
        Files.writeString(farewells, INTERRUPTED);
        return written(directory, RENDERED, SERVING + "cat '" + farewells + "'\n");
    }

    /**
     * Writes an executable that reads the first request without answering it and then ends.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the files it writes down
     */
    static ScriptedDocker ending(Path directory) {
        return written(directory, "", "exit 0");
    }

    /**
     * Writes an executable that runs a container ignoring the end of its standard input.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the files it would write down
     */
    @SneakyThrows
    static ScriptedDocker stubborn(Path directory) {
        Path executable = directory.resolve("docker");
        Files.writeString(executable, STUBBORN.replace("PIDFILE", directory.resolve(PID).toString()));
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwx------"));
        return new ScriptedDocker(executable, directory.resolve("arguments.txt"), directory.resolve("requests.txt"));
    }

    @SneakyThrows
    private static ScriptedDocker written(Path directory, String answers, String body) {
        Path executable = directory.resolve("docker");
        Path arguments = directory.resolve("arguments.txt");
        Path requests = directory.resolve("requests.txt");
        Path answered = directory.resolve("answers.txt");
        Files.writeString(answered, answers);
        Files.writeString(
            executable,
            SCRIPT.replace("ARGUMENTS", arguments.toString()).replace("REQUESTS", requests.toString())
                .replace("ANSWERS", answered.toString()).replace("BODY", body.replace("REQUESTS", requests.toString()))
        );
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwx------"));
        return new ScriptedDocker(executable, arguments, requests);
    }

    DockerInvocation invocation() {
        return new DockerInvocation(
            new DockerCommand(this.executable().toString()), new RuntimeImage(IMAGE), new HostSystem("Mac OS X")
        );
    }

    @SneakyThrows
    static ContainerRun run(Path root) {
        Files.createDirectories(root.resolve(".git"));
        Files.writeString(root.resolve("README.adoc"), "= Title\n");
        ProjectRepository repository = new ProjectRepository(root);
        return ContainerRun.of(
            repository, new ContainerCommand(
                "watch", List.of(repository.required(root.resolve("README.adoc"))), List.of()
            ), GitProgram.inherited()
        );
    }
}
