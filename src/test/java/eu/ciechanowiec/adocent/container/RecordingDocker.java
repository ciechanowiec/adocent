package eu.ciechanowiec.adocent.container;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import lombok.SneakyThrows;

/*
 * A real executable that adocent calls in the place of the docker command.
 *
 * It is a program of its own that the operating system starts, rather than anything wired into
 * adocent, so the arguments it writes down are the arguments that really crossed the process boundary
 * and the exit code it returns is one that really traveled back across it. Its path is handed to
 * adocent the same way the name of the docker command is, which is what lets a test read back what
 * adocent asked for without a Docker daemon anywhere.
 */
public record RecordingDocker(Path executable, Path recording) {

    private static final String RECORDING = "RECORDING";

    private static final String SERVING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        if [ "$1" = version ]; then
          echo 99.9.9
          exit 0
        fi
        exit CODE
        """;

    /*
     * An executable that answers a container command the way the copy of adocent inside the runtime
     * image answers it: with a machine answer on standard output, a diagnostic on standard error, and
     * an exit code. Both texts are read from files beside the executable rather than written into it,
     * so an answer holding quotation marks and line breaks crosses the boundary as it stands.
     */
    private static final String ANSWERING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        if [ "$1" = version ]; then
          echo 99.9.9
          exit 0
        fi
        cat PRODUCED
        cat REPORTED >&2
        exit CODE
        """;

    private static final String REFUSING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        echo "MESSAGE" >&2
        exit 1
        """;

    /**
     * Writes an executable that answers the preflight and ends a container with the given exit code.
     *
     * @param directory the directory to write the executable into
     * @param code      the exit code the executable returns for anything but the preflight
     * @return the executable, together with the file it writes its arguments to
     */
    public static RecordingDocker serving(Path directory, int code) {
        return written(directory, SERVING.replace("CODE", String.valueOf(code)));
    }

    /**
     * Writes an executable that answers a container command the way the runtime image answers it.
     *
     * @param directory the directory to write the executable into
     * @param code      the exit code the executable returns for anything but the preflight
     * @param produced  what the executable writes to standard output
     * @param reported  what the executable writes to standard error
     * @return the executable, together with the file it writes its arguments to
     */
    @SneakyThrows
    public static RecordingDocker answering(
        Path directory, int code, CharSequence produced, CharSequence reported
    ) {
        Path output = directory.resolve("produced.txt");
        Path diagnostics = directory.resolve("reported.txt");
        Files.writeString(output, produced);
        Files.writeString(diagnostics, reported);
        return written(
            directory,
            ANSWERING.replace("CODE", String.valueOf(code))
                .replace("PRODUCED", output.toString())
                .replace("REPORTED", diagnostics.toString())
        );
    }

    /**
     * Writes an executable that refuses every call, saying the given thing on standard error.
     *
     * @param directory the directory to write the executable into
     * @param message   what the executable says before it refuses
     * @return the executable, together with the file it writes its arguments to
     */
    public static RecordingDocker refusing(Path directory, CharSequence message) {
        return written(directory, REFUSING.replace("MESSAGE", message));
    }

    @SneakyThrows
    private static RecordingDocker written(Path directory, String program) {
        Path recording = directory.resolve("recorded-arguments.txt");
        Path executable = directory.resolve("docker");
        Files.writeString(executable, program.replace(RECORDING, recording.toString()));
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new RecordingDocker(executable, recording);
    }

    /**
     * Names this executable the way adocent is told the name of the docker command.
     *
     * @return the Docker command adocent calls
     */
    public DockerCommand command() {
        return new DockerCommand(this.executable().toString());
    }

    /**
     * Gives every argument this executable was called with, in the order the calls arrived.
     *
     * @return one entry per argument, the executable itself excluded
     */
    @SneakyThrows
    public List<String> recorded() {
        return Files.exists(this.recording()) ? Files.readAllLines(this.recording()) : List.of();
    }
}
