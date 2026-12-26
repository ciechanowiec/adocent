package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The layout of what a completed install writes: the steps in their sections, the tree of what is now
 * installed, the next steps, and the closing line.
 */
class InstallerSummaryTest {

    /*
     * A plain stream announces each step a spinner would animate on a line of its own, so that a log
     * shows what a long wait was spent on.
     */
    @Test
    void announcesEveryLongStepOnALineOfItsOwnWhenPlain(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        List<String> lines = outcome.output().lines().map(String::strip).toList();
        assertTrue(lines.contains("Downloading adocent.jar"), outcome.output());
        assertTrue(lines.contains("Training the startup cache"), outcome.output());
        assertTrue(lines.indexOf("Downloading adocent.jar") < lines.indexOf("Training the startup cache"));
    }

    @Test
    void groupsTheStepsIntoSectionsInTheOrderTheyRun(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        List<String> lines = outcome.output().lines().map(String::strip).toList();
        List<String> sections = List.of(
            "adocent installer", "Checking prerequisites", "Fetching adocent", "Installing", "Finishing",
            "Next steps"
        );
        List<Integer> positions = sections.stream().map(lines::indexOf).toList();
        assertFalse(positions.contains(-1), outcome.output());
        assertEquals(positions.stream().sorted().toList(), positions, outcome.output());
    }

    @Test
    void namesTheJavaAndThePlatformItChecked(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.output().contains("Java 25  " + InstallerScene.BANNER), outcome.output());
        assertTrue(outcome.output().contains("Platform  Linux · x64"), outcome.output());
    }

    @Test
    void endsWithTheInstalledVersionAndHowLongTheInstallTook(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        List<String> lines = outcome.output().lines().map(String::strip).toList();
        assertEquals("Installed adocent " + RecordingProgram.VERSION, lines.get(lines.size() - 2));
        assertTrue(lines.getLast().matches("Install took \\d+s"), lines.getLast());
    }

    @Test
    void drawsTheInstalledFilesWithTheVersionAndTheLibrariesTheyHold(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTreeLine(outcome, "│   ├── adocent.jar", RecordingProgram.VERSION);
        assertTreeLine(outcome, "│   └── adocent-lib/", "1 library");
        assertTreeLine(outcome, "├── adocent.aot", "startup cache");
        assertTreeLine(outcome, "└── adocent_completion", "read from ~/.profile");
    }

    @Test
    void countsNoLibrariesForAJarThatCarriesNone(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        RecordingProgram.curlHanding(sandbox.tools(), LabelledJar.carryingNothing());
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Unpacked no libraries"), outcome.output());
        assertTreeLine(outcome, "└── adocent-lib/", "no libraries");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    void countsEveryLibraryAJarCarries(int count, @TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        RecordingProgram.curlHanding(sandbox.tools(), carryingLibraries(count));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Unpacked %d libraries".formatted(count)), outcome.output());
    }

    /*
     * The tree shows only what this run left in place, so a share directory that ended up holding
     * nothing of it is not drawn, and the bin directory closes the tree.
     */
    @Test
    @SneakyThrows
    void drawsNoSharedFilesWhenNeitherCacheNorCompletionWasWritten(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        Files.writeString(Files.createDirectories(sandbox.home().resolve(".local")).resolve("share"), "occupied");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains("└── bin/"), outcome.output());
        assertFalse(outcome.output().contains("share/adocent/"), outcome.output());
        assertFalse(outcome.output().contains("Open a new shell"), outcome.output());
    }

    @Test
    void drawsTheCacheAloneWhenNoCompletionScriptWasWritten(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.javaWritingNoCompletionScript(sandbox.tools(), InstallerScene.BANNER);
        RecordingProgram.curl(sandbox.tools(), InstallerScene.RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTreeLine(outcome, "└── adocent.aot", "startup cache");
        assertFalse(outcome.output().contains("adocent_completion"), outcome.output());
    }

    @Test
    void listsPuttingTheTargetDirectoryOnPathFirstAmongTheNextSteps(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(
            outcome.output().lines().anyMatch(line -> line.strip().startsWith("1. Put ~/.local/bin on PATH:")),
            outcome.output()
        );
    }

    @Test
    void listsTheFirstCommandsOfAWriterFirstWhenTheTargetDirectoryIsOnPath(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.installWithTargetOnPath(sandbox.elsewhere());
        List<String> steps = outcome.output().lines().map(String::strip)
            .filter(line -> line.matches("\\d\\. .*")).toList();
        assertEquals(3, steps.size(), outcome.output());
        assertTrue(steps.getFirst().startsWith("1. Open a new shell to load completion"), outcome.output());
        assertTrue(steps.getLast().endsWith("adocent lint README.adoc"), outcome.output());
    }

    private static void assertTreeLine(InstallerOutcome outcome, String entry, String note) {
        assertTrue(
            outcome.output().lines().anyMatch(line -> line.contains(entry) && line.endsWith("  " + note)),
            entry + " / " + note + " in " + outcome.output()
        );
    }

    @SneakyThrows
    private static byte[] carryingLibraries(int count) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(bytes)) {
            for (int library = 0; library < count; library++) {
                archive.putNextEntry(libraryEntry(library));
                archive.write("a library".getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static ZipEntry libraryEntry(int library) {
        return new ZipEntry("adocent-lib/library-%d.jar".formatted(library));
    }
}
