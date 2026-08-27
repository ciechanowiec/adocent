package eu.ciechanowiec.adocent.host;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import lombok.SneakyThrows;

/*
 * A real program on PATH that an installer run calls in the place of a tool the host would supply.
 *
 * Each one is a program of its own that the operating system starts, so the arguments it writes down
 * are the arguments that really crossed the process boundary and the exit code it returns is one that
 * really travelled back across it. Standing a recorded program in for java, curl, and mvn is what
 * lets a test drive the installer over a Java version this machine does not have and over a GitHub
 * Release that is not published, without reaching a network and without the installer knowing that
 * anything about its surroundings was arranged.
 */
record RecordingProgram(Path executable, Path recording) {

    /**
     * What the stood-in JAR says on standard error, so that a test can watch that stream travel.
     */
    static final String COMPLAINT = "the JAR wrote this to standard error";

    private static final String RECORDING = "RECORDING";

    private static final String CONTENT = "CONTENT";

    private static final String JAVA = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        if [ "$1" = '--version' ]; then
          printf '%s\\n' 'BANNER'
          exit 0
        fi
        cat
        printf '%s\\n' 'COMPLAINT' >&2
        exit CODE
        """;

    private static final String CURL = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        while [ "$#" -gt 1 ]; do
          if [ "$1" = '--output' ]; then printf '%s' 'CONTENT' > "$2"; fi
          shift
        done
        """;

    private static final String MAVEN = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        mkdir -p target
        printf '%s' 'CONTENT' > target/adocent.jar
        """;

    /**
     * Writes a java that opens its version banner as given and ends a JAR with the given exit code.
     *
     * <p>Anything but a version question is answered the way the installed JAR would answer the
     * launcher: standard input is copied to standard output, a line is written to standard error, and
     * the given code is returned.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     * @param code      the exit code the program returns for anything but a version question
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram java(Path directory, String banner, int code) {
        return written(
            directory,
            "java",
            JAVA.replace("BANNER", banner).replace("COMPLAINT", COMPLAINT).replace("CODE", String.valueOf(code))
        );
    }

    /**
     * Writes a curl that answers a download by writing the given content where it was told to.
     *
     * @param directory the directory to write the program into
     * @param content   what the program writes to the path the download names
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram curl(Path directory, String content) {
        return written(directory, "curl", CURL.replace(CONTENT, content));
    }

    /**
     * Writes an mvn that answers a build by leaving the given content at the path a build leaves a JAR.
     *
     * @param directory the directory to write the program into
     * @param content   what the program writes to {@code target/adocent.jar}
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram maven(Path directory, String content) {
        return written(directory, "mvn", MAVEN.replace(CONTENT, content));
    }

    @SneakyThrows
    private static RecordingProgram written(Path directory, String name, String program) {
        Path recording = directory.resolve(name + "-arguments.txt");
        Path executable = directory.resolve(name);
        Files.writeString(executable, program.replace(RECORDING, recording.toString()));
        Files.setPosixFilePermissions(executable, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new RecordingProgram(executable, recording);
    }

    /**
     * Gives every argument this program was called with, in the order the calls arrived.
     *
     * @return one entry per argument, the program itself excluded
     */
    @SneakyThrows
    List<String> recorded() {
        return Files.exists(this.recording()) ? Files.readAllLines(this.recording()) : List.of();
    }
}
