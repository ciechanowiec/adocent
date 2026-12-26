package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * The completion the installer arranges. A run is given no SHELL, which is the reading that sends
 * the block to the startup file every POSIX shell reads, and it is given a stood-in JAR that answers
 * the completion question the way the installed JAR answers it.
 */
class InstallerCompletionTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    private static final String STARTUP = ".profile";

    private static final String MARKER_START = "# >>> adocent >>>";

    private static final String MARKER_END = "# <<< adocent <<<";

    private static final String SAID = "what this account already said\n";

    @Test
    @SneakyThrows
    void writesTheCompletionScriptTheInstalledJarProduces(@TempDir Path root) {
        InstallerSandbox sandbox = installedIn(root);
        Path script = completionIn(sandbox);
        assertTrue(Files.isRegularFile(script), script.toString());
        assertTrue(Files.readString(script).contains("complete -F"), Files.readString(script));
    }

    @Test
    @SneakyThrows
    void readsTheCompletionScriptFromTheStartupFileOfTheAccount(@TempDir Path root) {
        InstallerSandbox sandbox = installedIn(root);
        String startup = Files.readString(sandbox.home().resolve(STARTUP));
        assertTrue(startup.contains(MARKER_START), startup);
        assertTrue(startup.contains(MARKER_END), startup);
        assertTrue(startup.contains(completionIn(sandbox).getFileName().toString()), startup);
        assertTrue(startup.contains("bashcompinit"), startup);
    }

    /*
     * A reader installs adocent again whenever a new one is published, and a block appended each
     * time would have their shell read the same script over and over. The markers are what the
     * second run finds the first run's block by.
     */
    @Test
    @SneakyThrows
    void leavesOneBlockInTheStartupFileHoweverOftenAdocentIsInstalled(@TempDir Path root) {
        InstallerSandbox sandbox = installedIn(root);
        String once = Files.readString(sandbox.home().resolve(STARTUP));
        sandbox.install(sandbox.elsewhere());
        String twice = Files.readString(sandbox.home().resolve(STARTUP));
        assertEquals(once, twice);
        assertEquals(1, blocksIn(twice));
    }

    @Test
    @SneakyThrows
    void keepsWhatTheAccountAlreadySaidInItsStartupFile(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        Files.writeString(sandbox.home().resolve(STARTUP), SAID);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        sandbox.install(sandbox.elsewhere());
        sandbox.install(sandbox.elsewhere());
        String startup = Files.readString(sandbox.home().resolve(STARTUP));
        assertTrue(startup.startsWith(SAID), startup);
        assertEquals(1, blocksIn(startup));
    }

    /*
     * The JAR and the launcher are installed and verified before completion is reached, so a JAR
     * that writes no script leaves an install that stands rather than one that is undone.
     */
    @Test
    @SneakyThrows
    void installsAdocentEvenWhereTheJarWritesNoCompletionScript(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.javaWritingNoCompletionScript(sandbox.tools(), BANNER);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
        assertTrue(outcome.output().contains("completion was skipped"), outcome.output());
        assertFalse(Files.exists(completionIn(sandbox)), "an empty script was left behind");
        assertFalse(Files.exists(sandbox.home().resolve(STARTUP)), "a startup file was written");
    }

    @Test
    @SneakyThrows
    void keepsTheInstallWhenCompletionStorageCannotBeCreated(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        Path directory = Files.createDirectories(sandbox.home().resolve(".local"));
        Path occupied = Files.writeString(directory.resolve("share"), SAID);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(SAID, Files.readString(occupied));
        assertTrue(outcome.output().contains("completion was skipped"), outcome.output());
        assertFalse(Files.exists(sandbox.home().resolve(STARTUP)));
    }

    @Test
    @SneakyThrows
    void keepsTheInstallWhenTheStartupPathIsADirectory(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        Path occupied = Files.createDirectories(sandbox.home().resolve(STARTUP));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
        assertTrue(Files.isDirectory(occupied));
        assertTrue(outcome.output().contains("no startup file was changed"), outcome.output());
    }

    @Test
    @SneakyThrows
    void preservesTheStartupFileWhenRemovingTheOldBlockFails(@TempDir Path root) {
        InstallerSandbox sandbox = installedIn(root);
        Path startup = sandbox.home().resolve(STARTUP);
        String original = SAID + Files.readString(startup);
        Files.writeString(startup, original);
        Path sed = sandbox.tools().resolve("sed");
        String forwarding = Files.readString(sed);
        String refusal = """
            if [ "$1" = '/# >>> adocent >>>/,/# <<< adocent <<</d' ]; then
                exit 1
            fi
            """;
        Files.writeString(sed, forwarding.replace("#!/bin/sh\n", "#!/bin/sh\n" + refusal));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(original, Files.readString(startup));
        assertTrue(outcome.output().contains("no startup file was changed"), outcome.output());
    }

    /*
     * A reader whose shell reads one startup file is given the block in that file rather than in the
     * file another shell would have read, since a block written where nothing reads it is a
     * completion that never arrives.
     */
    @ParameterizedTest
    @CsvSource({"/bin/zsh,.zshrc", "/bin/bash,.bashrc", "/usr/bin/fish,.profile"})
    @SneakyThrows
    void writesTheBlockToTheStartupFileTheAccountsShellReads(
        String shell, String startup, @TempDir Path root
    ) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, shell, Map.of());
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(
            Files.readString(sandbox.home().resolve(startup)).contains(MARKER_START), startup
        );
    }

    @SneakyThrows
    private static InstallerSandbox installedIn(Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        return sandbox;
    }

    private static Path completionIn(InstallerSandbox sandbox) {
        return sandbox.home()
            .resolve(".local")
            .resolve("share")
            .resolve("adocent")
            .resolve("adocent_completion");
    }

    private static long blocksIn(String startup) {
        return startup.lines().filter(MARKER_START::equals).count();
    }
}
