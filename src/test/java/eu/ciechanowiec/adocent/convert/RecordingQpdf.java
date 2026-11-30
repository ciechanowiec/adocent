package eu.ciechanowiec.adocent.convert;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import lombok.SneakyThrows;

/*
 * A real executable that adocent calls in the place of the qpdf command.
 *
 * It writes down the arguments that really crossed the process boundary, so a test can see what adocent
 * asked for and whether the file it handed over was still there afterwards. Each variant answers the
 * way qpdf answers in one situation: by writing the target, by refusing with the exit code of an error
 * or of a warning, or by never answering at all.
 */
record RecordingQpdf(Path executable, Path recording) {

    private static final String RECORDING = "RECORDING";

    private static final String ANSWERING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        source=
        target=
        for argument in "$@"; do
          source=$target
          target=$argument
        done
        cp "$source" "$target"
        """;

    private static final String REFUSING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        echo "MESSAGE"
        exit CODE
        """;

    private static final String STALLING = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        exec sleep 60
        """;

    /**
     * Writes an executable that copies the PDF it is handed to the target, unchanged.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingQpdf answering(Path directory) {
        return written(directory, ANSWERING);
    }

    /**
     * Writes an executable that says the given thing and exits with the given code, writing nothing.
     *
     * @param directory the directory to write the executable into
     * @param message   what the executable says before it exits
     * @param code      the exit code, 2 for an error and 3 for a warning as qpdf reports them
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingQpdf refusing(Path directory, CharSequence message, int code) {
        return written(directory, REFUSING.replace("MESSAGE", message).replace("CODE", String.valueOf(code)));
    }

    /**
     * Writes an executable that never answers.
     *
     * @param directory the directory to write the executable into
     * @return the executable, together with the file it writes its arguments to
     */
    static RecordingQpdf stalling(Path directory) {
        return written(directory, STALLING);
    }

    @SneakyThrows
    private static RecordingQpdf written(Path directory, String program) {
        Path recording = directory.resolve("recorded-arguments.txt");
        Path executable = directory.resolve("qpdf");
        Files.writeString(executable, program.replace(RECORDING, recording.toString()));
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new RecordingQpdf(executable, recording);
    }

    /**
     * Names this executable the way adocent is told the name of the qpdf command, waited for only as
     * long as given.
     *
     * @param patience how long a call is waited for
     * @return the qpdf command adocent calls
     */
    QpdfCommand command(Duration patience) {
        return new QpdfCommand(this.executable().toString(), patience);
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
