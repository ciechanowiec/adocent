package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ExternalCall;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import lombok.SneakyThrows;

/*
 * A real executable that adocent calls in the place of the pandoc command.
 *
 * The DOCX conversion is the one stage of the pipeline that crosses a process boundary into a program
 * adocent does not carry, so a test that needed the real one would answer differently on a host that
 * has it and a host that does not. This program stands in its place: it writes down the arguments
 * that really crossed the boundary and answers with a rendering pandoc really produced, kept beside
 * the tests, so everything adocent owns on either side of the boundary is exercised for real.
 */
record RecordingPandoc(Path executable, Path recording) {

    private static final String RECORDING = "RECORDING";

    private static final String RENDERING = "RENDERING";

    private static final String ANSWERING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        target=
        for argument in "$@"; do
          case "$taken" in yes) target=$argument; taken=no ;; esac
          case "$argument" in --output) taken=yes ;; esac
        done
        cp RENDERING "$target"
        """;

    private static final String REFUSING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        echo "MESSAGE"
        exit 1
        """;

    private static final String STALLING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        exec sleep 60
        """;

    /**
     * Writes an executable that answers every call with a rendering pandoc really produced.
     *
     * @param directory the directory to write the executable into
     * @param rendering the DOCX the executable writes to the target of the call
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingPandoc answering(Path directory, Path rendering) {
        return written(directory, ANSWERING.replace(RENDERING, rendering.toAbsolutePath().toString()));
    }

    /**
     * Writes an executable that refuses every call, saying the given thing.
     *
     * @param directory the directory to write the executable into
     * @param message   what the executable says before it refuses
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingPandoc refusing(Path directory, CharSequence message) {
        return written(directory, REFUSING.replace("MESSAGE", message));
    }

    /**
     * Writes an executable that never answers, the way a converter stuck on a document stops making
     * progress rather than refusing.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingPandoc stalling(Path directory) {
        return written(directory, STALLING);
    }

    @SneakyThrows
    private static RecordingPandoc written(Path directory, String program) {
        Path recording = directory.resolve("recorded-arguments.txt");
        Path executable = directory.resolve("pandoc");
        Files.writeString(executable, program.replace(RECORDING, recording.toString()));
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new RecordingPandoc(executable, recording);
    }

    /**
     * Names this executable the way adocent is told the name of the pandoc command.
     *
     * @return the pandoc command adocent calls
     */
    PandocCommand command() {
        return this.command(ExternalCall.PATIENCE);
    }

    /**
     * Names this executable the way adocent is told the name of the pandoc command, waited for only
     * as long as given.
     *
     * @param patience how long a call is waited for
     * @return the pandoc command adocent calls
     */
    PandocCommand command(Duration patience) {
        return new PandocCommand(this.executable().toString(), patience);
    }

    /**
     * Gives every argument this executable was called with, in the order the calls arrived.
     *
     * @return one entry per argument, the executable itself excluded
     */
    @SneakyThrows
    List<String> recorded() {
        return Files.exists(this.recording()) ? Files.readAllLines(this.recording()) : List.of();
    }
}
