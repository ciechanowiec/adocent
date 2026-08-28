package eu.ciechanowiec.adocent.host;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.HexFormat;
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

    private static final String DIGEST = "DIGEST";

    private static final String SHA_256 = "SHA-256";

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
        for asked in "$@"; do
          case "$asked" in
            *.sha256) printf '%s  adocent.jar\\n' 'DIGEST'; exit 0 ;;
          esac
        done
        while [ "$#" -gt 1 ]; do
          if [ "$1" = '--output' ]; then printf '%s' 'CONTENT' > "$2"; fi
          shift
        done
        """;

    private static final String REFUSED_MOVE = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        printf '%s\\n' 'mv: the move was refused' >&2
        exit 1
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
     * <p>A release publishes the digest of its JAR beside the JAR, so the program answers the digest
     * question with the digest of the very bytes it hands over, which is what a release that built
     * what it published records.
     *
     * @param directory the directory to write the program into
     * @param content   what the program writes to the path the download names
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram curl(Path directory, String content) {
        return curl(directory, content, digestOf(content));
    }

    /**
     * Writes a curl that hands over the given content while recording the given digest of it.
     *
     * <p>Naming the two apart is how a release that records a digest of something else, or records
     * none at all, is put in front of the installer: an empty digest stands for a release that
     * published no digest file worth reading.
     *
     * @param directory the directory to write the program into
     * @param content   what the program writes to the path the download names
     * @param digest    what the program answers the digest question with
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram curl(Path directory, String content, String digest) {
        return written(directory, "curl", CURL.replace(DIGEST, digest).replace(CONTENT, content));
    }

    /**
     * Gives the digest of the given content, the way the release workflow records it.
     *
     * @param content the bytes a download hands over
     * @return the SHA-256 of those bytes, written in lowercase hexadecimal
     */
    @SneakyThrows
    static String digestOf(String content) {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance(SHA_256).digest(content.getBytes(StandardCharsets.UTF_8))
        );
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

    /**
     * Writes an mv that records the move it was asked for and refuses to make it.
     *
     * <p>The directory already holds a link to the mv of this machine, because the installer is given
     * a real toolchain rather than a described one. The link is taken away first, so that what stands
     * in for mv is written beside the other tools instead of through the link and over the mv this
     * machine runs on.
     *
     * @param directory the directory to write the program into
     */
    @SneakyThrows
    static void refusedMove(Path directory) {
        Files.deleteIfExists(directory.resolve("mv"));
        written(directory, "mv", REFUSED_MOVE);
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
