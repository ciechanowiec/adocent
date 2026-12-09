package eu.ciechanowiec.adocent.host;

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
 * really traveled back across it. Standing a recorded program in for java, curl, and mvn is what
 * lets a test drive the installer over a Java version this machine does not have, over a GitHub
 * Release that is not published, and over a Docker daemon this machine need not be running, without
 * reaching a network and without the installer knowing that anything about its surroundings was
 * arranged.
 */
record RecordingProgram(Path executable, Path recording) {

    /**
     * What the stood-in JAR says on standard error, so that a test can watch that stream travel.
     */
    static final String COMPLAINT = "the JAR wrote this to standard error";

    /**
     * The version the stood-in JAR reports, on the first line of its answer to a version question.
     */
    static final String VERSION = "0.0.1-SNAPSHOT";

    /**
     * The runtime image a stood-in docker builds, and the one the stood-in JAR reports carrying.
     */
    static final String IMAGE = "sha256:" + "0123456789abcdef".repeat(4);

    private static final String RECORDING = "RECORDING";

    private static final String CONTENT = "CONTENT";

    private static final String DIGEST = "DIGEST";

    private static final String SHA_256 = "SHA-256";

    private static final String IMAGE_PLACEHOLDER = "IMAGE";

    private static final String SCRIPT_PLACEHOLDER = "SCRIPT";

    /*
     * The one line of the completion script this stood-in JAR writes. What the installer does with a
     * script is put it where a shell reads it, so a script that a shell would recognize is enough
     * here, and what the real script holds is read where the real script is generated.
     */
    private static final String SCRIPT = "complete -F _complete_adocent -o default adocent";

    /*
     * The options a launcher passes come before -jar and the JAR, so the question the JAR is asked is
     * the argument after those two. A run removes the temporary directory it is told it owns, as the
     * JAR does when it ends. A run asked to train a cache through JAVA_TOOL_OPTIONS writes one
     * where it was told, as the Java runtime does when the run ends, unless the program is written to
     * train none.
     */
    private static final String JAVA = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        if [ "$1" = '--version' ]; then
          printf '%s\\n' 'BANNER'
          exit 0
        fi
        if [ "$1" = '-XshowSettings:properties' ]; then
          printf '%s\\n' 'Property settings:' '    PROCESSOR' '    SYSTEM' >&2
          exit 0
        fi
        TRAINING
        for argument in "$@"; do
          case "$argument" in
            -Dadocent.temporary=*) rm -rf "${argument#-Dadocent.temporary=}" ;;
          esac
        done
        while [ "$#" -gt 0 ] && [ "$1" != '-jar' ]; do shift; done
        [ "$#" -lt 2 ] || shift 2
        if [ "${1:-}" = '--version' ]; then
          printf '%s\\n' 'VERSION'
          [ -z 'IMAGE' ] || printf '%s\\n' 'IMAGE'
          exit CODE
        fi
        if [ "${1:-}" = 'completion' ]; then
          [ -z 'SCRIPT' ] || printf '%s\\n' 'SCRIPT'
          exit CODE
        fi
        cat
        printf '%s\\n' 'COMPLAINT' >&2
        exit CODE
        """;

    private static final String TRAINING_PLACEHOLDER = "TRAINING";

    /*
     * The platform a recorded java reports unless a test names another, spelt as a Java runtime on
     * that platform spells it. Each is written in the program on a line of its own.
     */
    private static final String LINUX = "os.name = Linux";

    private static final String X64 = "os.arch = amd64";

    private static final String TRAINS = """
        case "${JAVA_TOOL_OPTIONS:-}" in
          *-XX:AOTCacheOutput=*) printf '%s' 'cache' > "${JAVA_TOOL_OPTIONS##*-XX:AOTCacheOutput=}" ;;
        esac""";

    private static final String DOCKER = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        if [ "$1" = 'image' ]; then
          printf '%s\\n' 'IMAGE'
        fi
        """;

    private static final String UNREACHABLE_DAEMON = """
        #!/bin/sh
        printf '%s\\n' "$@" >> RECORDING
        printf '%s\\n' 'docker: cannot connect to the Docker daemon' >&2
        exit 1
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
          if [ "$1" = '--output' ]; then cat 'CONTENT' > "$2"; fi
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
        cat 'CONTENT' > target/adocent.jar
        """;

    /**
     * Writes a java whose JAR names the runtime image a stood-in docker builds.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     * @param code      the exit code the program returns for anything but its own version question
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram java(Path directory, String banner, int code) {
        return java(directory, banner, code, IMAGE);
    }

    /**
     * Writes a java that opens its version banner as given and ends a JAR with the given exit code.
     *
     * <p>The JAR is asked two different questions here and answers each one the way adocent answers
     * it. A version question is answered with the version and, where the JAR carries an image it could
     * start, the reference to that image on a second line, which is what the installer counts the
     * lines of. Anything else is answered the way the installed JAR answers the launcher: standard
     * input is copied to standard output, a line is written to standard error, and the given code is
     * returned.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     * @param code      the exit code the program returns for anything but its own version question
     * @param image     the runtime image the JAR reports carrying, or nothing where it carries none
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram java(Path directory, String banner, int code, String image) {
        return written(directory, "java", answering(banner, code, image, SCRIPT).replace(TRAINING_PLACEHOLDER, TRAINS));
    }

    /**
     * Writes a java that answers every question and trains no cache.
     *
     * <p>A Java runtime that cannot write a cache, or a training run that fails, leaves the installer
     * with nothing to put where the launcher reads it. That is the reading this stands in for, and
     * what it is written for is that the install still stands afterwards.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     */
    static void javaTrainingNoCache(Path directory, String banner) {
        written(directory, "java", answering(banner, 0, IMAGE, SCRIPT).replace(TRAINING_PLACEHOLDER, ""));
    }

    /**
     * Writes a java whose JAR answers every question but the completion one.
     *
     * <p>A JAR too old to know the completion command, or one that failed to write a script, leaves
     * the installer with nothing to put where a shell reads it. That is the reading this stands in
     * for, and what it is written for is that the install still stands afterwards.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     */
    static void javaWritingNoCompletionScript(Path directory, String banner) {
        written(directory, "java", answering(banner, 0, IMAGE, "").replace(TRAINING_PLACEHOLDER, TRAINS));
    }

    /**
     * Writes a java that runs on the given platform and answers every question.
     *
     * @param directory the directory to write the program into
     * @param banner    the first line the program answers a version question with
     * @param system    the operating system the program reports
     * @param processor the processor architecture the program reports
     */
    static void javaOn(Path directory, String banner, String system, String processor) {
        written(
            directory, "java",
            answering(banner, 0, IMAGE, SCRIPT).replace(LINUX, "os.name = " + system)
                .replace(X64, "os.arch = " + processor)
                .replace(TRAINING_PLACEHOLDER, TRAINS)
        );
    }

    private static String answering(String banner, int code, String image, String script) {
        return JAVA.replace("SYSTEM", LINUX).replace("PROCESSOR", X64).replace("BANNER", banner)
            .replace("COMPLAINT", COMPLAINT)
            .replace("VERSION", VERSION)
            .replace(IMAGE_PLACEHOLDER, image)
            .replace(SCRIPT_PLACEHOLDER, script)
            .replace("CODE", String.valueOf(code));
    }

    /**
     * Writes a docker that answers for a reachable daemon and builds the runtime image of these tests.
     *
     * <p>What the installer asks docker is whether a daemon answers, then to build the image, then for
     * the identity of the image it built. The last of the three is the one that matters to what gets
     * installed, because the JAR is pinned to whatever it reports.
     *
     * @param directory the directory to write the program into
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram docker(Path directory) {
        return written(directory, "docker", DOCKER.replace(IMAGE_PLACEHOLDER, IMAGE));
    }

    /**
     * Writes a docker that is installed and reaches no daemon, which is what a stopped Docker looks
     * like to an account that has the command.
     *
     * @param directory the directory to write the program into
     */
    static void unreachableDaemon(Path directory) {
        written(directory, "docker", UNREACHABLE_DAEMON);
    }

    /**
     * Writes a curl that answers a download by writing a JAR labelled as given where it was told to.
     *
     * <p>A release publishes the digest of its JAR beside the JAR, so the program answers the digest
     * question with the digest of the very bytes it hands over, which is what a release that built
     * what it published records.
     *
     * @param directory the directory to write the program into
     * @param content   the label of the JAR the program writes to the path the download names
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
     * @param content   the label of the JAR the program writes to the path the download names
     * @param digest    what the program answers the digest question with
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram curl(Path directory, String content, String digest) {
        return curlHanding(directory, LabelledJar.carrying(content), digest);
    }

    /**
     * Writes a curl that hands over the given bytes while recording the digest of them.
     *
     * @param directory the directory to write the program into
     * @param content   the bytes the program writes to the path the download names
     */
    static void curlHanding(Path directory, byte[] content) {
        curlHanding(directory, content, digestOf(content));
    }

    private static RecordingProgram curlHanding(Path directory, byte[] content, String digest) {
        Path handed = handed(directory, "curl", content);
        return written(directory, "curl", CURL.replace(DIGEST, digest).replace(CONTENT, handed.toString()));
    }

    /**
     * Gives the digest of the JAR labelled as given, the way the release workflow records it.
     *
     * @param content the label of the JAR a download hands over
     * @return the SHA-256 of those bytes, written in lowercase hexadecimal
     */
    static String digestOf(String content) {
        return digestOf(LabelledJar.carrying(content));
    }

    @SneakyThrows
    private static String digestOf(byte[] content) {
        return HexFormat.of().formatHex(MessageDigest.getInstance(SHA_256).digest(content));
    }

    /**
     * Writes an mvn that answers a build by leaving a JAR labelled as given at the path a build leaves one.
     *
     * @param directory the directory to write the program into
     * @param content   the label of the JAR the program writes to {@code target/adocent.jar}
     * @return the program, together with the file it writes its arguments to
     */
    static RecordingProgram maven(Path directory, String content) {
        Path handed = handed(directory, "mvn", LabelledJar.carrying(content));
        return written(directory, "mvn", MAVEN.replace(CONTENT, handed.toString()));
    }

    /*
     * The JAR a program hands over is written beside it, and the program copies it where it was told,
     * because a shell script cannot spell the bytes of an archive.
     */
    @SneakyThrows
    private static Path handed(Path directory, String name, byte[] content) {
        return Files.write(directory.resolve(name + "-hands.jar"), content);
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
