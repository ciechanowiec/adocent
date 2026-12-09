package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    private static final String BUILT_JAR = "the JAR this checkout builds";

    private static final String EXPORT = "export PATH=\"$HOME/.local/bin:$PATH\"";

    private static final String RELEASE_URL = "https://github.com/ciechanowiec/adocent/releases/latest/download";

    private static final String SAID = "what this account already said\n";

    private static final List<String> PROFILES = List.of(".profile", ".bashrc", ".zshrc");

    /*
     * The startup file a run given no SHELL writes its completion block to, and the two it leaves
     * alone.
     */
    private static final String READ = ".profile";

    private static final List<String> UNREAD = List.of(".bashrc", ".zshrc");

    private static final String LOCAL_TAG = "ghcr.io/ciechanowiec/adocent:local";

    private static final List<String> BUILD
        = List.of("--batch-mode", "--no-transfer-progress", "clean", "package");

    private static final List<String> PIN = List.of(
        "--batch-mode", "--no-transfer-progress", "package", "-DskipTests",
        "-Dadocent.runtime.image=" + RecordingProgram.IMAGE
    );

    @Test
    @SneakyThrows
    void installsTheJarOfTheLatestReleaseFromOutsideTheSourceRepository(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
        assertTrue(Files.isExecutable(sandbox.launcher()));
    }

    @Test
    void unpacksTheLibrariesTheReleaseJarCarriesBesideIt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(RELEASE_JAR, LabelledJar.unpackedIn(sandbox));
    }

    @Test
    void unpacksTheLibrariesTheJarOfTheSourceRepositoryCarriesBesideIt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.docker(sandbox.tools());
        RecordingProgram.maven(sandbox.tools(), BUILT_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(BUILT_JAR, LabelledJar.unpackedIn(sandbox));
    }

    /*
     * A release made before the JAR carried its libraries is still a JAR this script installs. Its
     * class path names nothing beside it, so the directory the libraries go to is left empty rather
     * than missing, and the next install replaces it like any other.
     */
    @Test
    @SneakyThrows
    void leavesTheLibraryDirectoryEmptyForAJarThatCarriesNoLibraries(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curlHanding(sandbox.tools(), LabelledJar.carryingNothing());
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        try (Stream<Path> unpacked = Files.list(LabelledJar.librariesIn(sandbox))) {
            assertEquals(List.of(), unpacked.toList());
        }
    }

    @Test
    @SneakyThrows
    void replacesTheLibrariesOfThePriorInstallation(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        Files.createDirectories(LabelledJar.librariesIn(sandbox));
        Files.writeString(LabelledJar.librariesIn(sandbox).resolve("retired.jar"), "a library no longer carried");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        try (Stream<Path> unpacked = Files.list(LabelledJar.librariesIn(sandbox))) {
            assertEquals(
                List.of(LabelledJar.LIBRARY), unpacked.map(Path::getFileName).map(Path::toString).toList()
            );
        }
    }

    /*
     * Both downloads of a release install are asked for here, because both cross the network and the
     * second is what the first is held against. A digest fetched over anything the JAR was not fetched
     * over would let whoever answered the weaker request decide what the stronger one is measured by.
     */
    @Test
    void asksForTheReleaseJarOfThePublishedRepositoryOverHttpsAlone(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram curl = RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        sandbox.install(sandbox.elsewhere());
        assertEquals(
            List.of(
                "--proto", "=https", "--tlsv1.2", "-fsSL", "--output", sandbox.binDirectory().toString(),
                RELEASE_URL + "/adocent.jar",
                "--proto", "=https", "--tlsv1.2", "-fsSL", RELEASE_URL + "/adocent.jar.sha256"
            ),
            withoutTheStagedName(curl.recorded(), sandbox.binDirectory())
        );
    }

    @Test
    @SneakyThrows
    void installsTheJarWhoseDigestIsTheOneTheLatestReleaseRecords(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR, RecordingProgram.digestOf(RELEASE_JAR));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.output().contains("The downloaded JAR carries the digest the release records"));
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
    }

    /*
     * A checkout that has already built a JAR is not made to build it again. The two Maven runs that
     * remain are no rebuild of it: they resolve the libraries the image carries and pin the JAR to the
     * image that was built from them, which every source install does whether or not it built the JAR.
     */
    @Test
    @SneakyThrows
    void installsTheJarTheSourceRepositoryAlreadyBuilt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.docker(sandbox.tools());
        RecordingProgram maven = RecordingProgram.maven(sandbox.tools(), BUILT_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepositoryHolding(BUILT_JAR));
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(PIN, maven.recorded());
        assertEquals(BUILT_JAR, LabelledJar.installedIn(sandbox));
    }

    @Test
    @SneakyThrows
    void buildsTheJarWhenTheSourceRepositoryHasNotBuiltOneYet(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.docker(sandbox.tools());
        RecordingProgram maven = RecordingProgram.maven(sandbox.tools(), BUILT_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(BUILT_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(Stream.of(BUILD, PIN).flatMap(List::stream).toList(), maven.recorded());
    }

    /*
     * The image is what a source install exists to produce, so what docker was asked is read whole. A
     * daemon is asked to answer before anything is built, the image is built from the checkout the
     * reader stands in, and the identity the JAR is then pinned to is read back from the image that
     * build left rather than taken from the tag the build was reached by.
     */
    @Test
    @SneakyThrows
    void buildsTheRuntimeImageOfTheCheckoutAndPinsTheInstalledJarToIt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram docker = RecordingProgram.docker(sandbox.tools());
        RecordingProgram maven = RecordingProgram.maven(sandbox.tools(), BUILT_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepositoryHolding(BUILT_JAR));
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals(
            List.of(
                "info",
                "build", "--tag", LOCAL_TAG, ".",
                "image", "inspect", "--format", "{{.Id}}", LOCAL_TAG
            ),
            docker.recorded()
        );
        assertTrue(maven.recorded().contains("-Dadocent.runtime.image=" + RecordingProgram.IMAGE));
    }

    /*
     * The last thing an install does is run what it installed, and what that run answers with is the
     * version and the image the installed JAR would cross into. Reading both back reads the whole
     * chain: the launcher starts, the JAR answers, and the image it names is one it carries.
     */
    @Test
    void reportsTheRuntimeImageTheInstalledJarAnswersWith(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(
            outcome.output().contains("The installed adocent runs the runtime image " + RecordingProgram.IMAGE),
            outcome.output()
        );
    }

    @Test
    void writesALauncherThatForwardsEveryStreamAndTheExitCodeOfTheJar(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        sandbox.install(sandbox.elsewhere());
        RecordingProgram.java(sandbox.tools(), BANNER, 3);
        InstallerOutcome outcome = sandbox.launch(List.of("lint"), "what the reader typed");
        assertEquals(3, outcome.code());
        assertEquals("what the reader typed", outcome.output());
        assertEquals(RecordingProgram.COMPLAINT + "\n", outcome.diagnostics());
    }

    @Test
    void reportsHowToPutTheTargetDirectoryOnPathWhenItIsMissingFromIt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.output().contains(sandbox.binDirectory() + " is not on PATH"), outcome.output());
        assertTrue(outcome.output().contains(EXPORT), outcome.output());
    }

    @Test
    void saysNothingAboutPathWhenTheTargetDirectoryIsAlreadyOnIt(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.installWithTargetOnPath(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertFalse(outcome.output().contains(EXPORT), outcome.output());
    }

    /*
     * Completion is read from one startup file, so the other startup files this account keeps are
     * none of the installer's business. The run is given no SHELL at all, which is the reading that
     * sends the block to the file every POSIX shell reads.
     */
    @Test
    void editsNoShellProfileOutsideTheOneTheAccountsShellReads(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        PROFILES.stream().map(sandbox.home()::resolve).forEach(InstallerTest::alreadySaidIn);
        sandbox.install(sandbox.elsewhere());
        assertEquals(
            List.of(SAID, SAID),
            UNREAD.stream().map(sandbox.home()::resolve).map(InstallerTest::contentOf).toList()
        );
        assertTrue(contentOf(sandbox.home().resolve(READ)).startsWith(SAID));
    }

    @Test
    @SneakyThrows
    void writesNothingInTheAccountOutsideTheTargetDirectory(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        sandbox.install(sandbox.elsewhere());
        try (Stream<Path> written = Files.list(sandbox.home())) {
            assertEquals(
                List.of(".local", READ),
                written.map(Path::getFileName).map(Path::toString).sorted().toList()
            );
        }
    }

    @SneakyThrows
    private static void alreadySaidIn(Path profile) {
        Files.writeString(profile, SAID);
    }

    @SneakyThrows
    private static String contentOf(Path file) {
        return Files.readString(file);
    }

    private static List<String> withoutTheStagedName(List<String> recorded, Path binDirectory) {
        return recorded.stream()
            .map(argument -> argument.startsWith(binDirectory.toString()) ? binDirectory.toString() : argument)
            .toList();
    }
}
