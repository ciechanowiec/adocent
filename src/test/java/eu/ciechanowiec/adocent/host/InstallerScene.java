package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/*
 * The account most tests of how the installer looks start from, and what they check its streams by.
 *
 * The account installs the latest release over a Java the installer accepts, which is the run that
 * reaches every section the installer writes. What differs between those tests is the terminal the run
 * is given and what is put in its way, so those are what each test states.
 */
@UtilityClass
final class InstallerScene {

    static final String BANNER = "openjdk 25.0.1 2025-09-16";

    static final String RELEASE_JAR = "the JAR of the latest release";

    /**
     * The shell an account logs in with unless a test names another.
     */
    static final String SHELL = "/bin/sh";

    /**
     * The terminal variables of a reader whose terminal is decorated, which a test can only demand.
     */
    static final Map<String, String> FORCED = Map.of("CLICOLOR_FORCE", "1");

    private static final String ESCAPE = "\u001b";

    /*
     * Every mark a decorated stream may carry: the four outcomes, the two replacement marks, and the
     * first frame of the spinner.
     */
    private static final List<String> MARKS = List.of("✔", "✖", "⚠", "↻", "↺", "⠋");

    static InstallerSandbox released(Path root) {
        return released(root, Map.of());
    }

    /**
     * Lays out an account that installs the latest release at a terminal described as given.
     *
     * @param root     the directory the run may write in
     * @param terminal the variables that describe the reader's terminal
     * @return the account, with java and curl standing ready
     */
    static InstallerSandbox released(Path root, Map<String, String> terminal) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, SHELL, terminal);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        return sandbox;
    }

    /**
     * Asserts that a stream carries neither an escape nor any mark a decorated stream would.
     *
     * @param stream what the stream held
     */
    static void assertPlain(String stream) {
        assertFalse(stream.contains(ESCAPE), stream);
        MARKS.forEach(mark -> assertFalse(stream.contains(mark), mark + " in " + stream));
    }

    /**
     * Writes an executable program with the given text into the given directory.
     *
     * @param directory where the program goes
     * @param name      the name it is found by
     * @param text      the whole program, opening with its interpreter line
     */
    @SneakyThrows
    static void program(Path directory, String name, String text) {
        Path written = Files.writeString(directory.resolve(name), text);
        Files.setPosixFilePermissions(written, PosixFilePermissions.fromString("rwxr-xr-x"));
    }
}
