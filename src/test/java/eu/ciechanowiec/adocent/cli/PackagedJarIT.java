package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.host.UsageManual;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The host commands run out of the archive the reader is given.
 *
 * <p>Every other test here runs adocent off the test classpath, which holds the classes and the
 * libraries where the build left them. The archive carries most of them shaded into one file and the
 * libraries under the Lesser General Public License whole, so a library it left out, or a resource of
 * which it kept one copy where two libraries carried one each, passes every test and then fails for the
 * reader. Nothing but running the archive tells the two apart. The archive is run as the build left it,
 * with those libraries unpacked beside it as the installer unpacks them, and as a copy with nothing
 * beside it, which unpacks them for itself.
 *
 * <p>The archive also carries a runtime image reference, which no test classpath does, and a copy
 * built outside a release carries one naming no image at all. A host command needs no image and must
 * run regardless of what the reference says, so what is read here is the copy the build just wrote,
 * in the state the build left it.
 */
class PackagedJarIT {

    private static final String JAR_PROPERTY = "adocent.jar";

    private static final String GIT_MARKER = ".git";

    private static final String INITIALIZED = ".adocent";

    private static final String NATIVE_LIBRARIES = "/ai/onnxruntime/native";

    private static final String META = "META-INF/";

    /*
     * The libraries offered only under the Lesser General Public License, which the archive carries
     * whole and names on its class path.
     */
    private static final List<String> CARRIED = List.of(
        "adocent-lib/languagetool-core.jar", "adocent-lib/language-en.jar", "adocent-lib/language-pl.jar",
        "adocent-lib/english-pos-dict.jar", "adocent-lib/openregex.jar"
    );

    /*
     * The build states where it wrote the archive rather than this test guessing at it. A guess is a
     * second copy of the output layout, and a guess that misses would read as a run that failed.
     */
    private static final Path ARCHIVE = Path.of(
        Optional.ofNullable(System.getProperty(JAR_PROPERTY)).orElseThrow(
            () -> new FailedRunException(
                "Run this through the build, which states the packaged JAR in the %s property".formatted(
                    JAR_PROPERTY
                )
            )
        )
    ).toAbsolutePath();

    /*
     * A copy built outside a release names no image and writes its version alone, while the copy a
     * release builds names one and writes it on a second line. The first line is what both write.
     */
    @Test
    void reportsTheVersionTheBuildWroteIntoIt(@TempDir Path workspace) {
        Outcome outcome = ran(workspace, "--version");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(new JarVersion().reported(), outcome.output().lines().findFirst().orElse(""));
    }

    /*
     * Git runs on the host for this command alone, under an isolated configuration, so the archive
     * shows it reaches the program and commits without the identity of the person running the build.
     */
    @SneakyThrows
    @Test
    void setsANewProjectUpInTheDirectoryItIsRunIn(@TempDir Path root) {
        Outcome outcome = ran(root, "init");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(Files.isDirectory(root.resolve(INITIALIZED)), outcome.output());
        assertTrue(Files.isDirectory(root.resolve(GIT_MARKER)), outcome.output());
        assertTrue(outcome.output().contains("Created a new adocent project in "), outcome.output());
    }

    @Test
    void reportsAFailureThroughTheProcessStreams(@TempDir Path workspace) {
        Outcome outcome = ran(workspace, "publish");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
    }

    @Test
    void writesTheCompleteBundledManualWithoutGitOrDocker(@TempDir Path workspace) {
        Outcome outcome = ranArchive(
            ARCHIVE, workspace, Map.of("PATH", workspace.resolve("no-programs").toString()), "usage"
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(new UsageManual().text() + System.lineSeparator(), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/usage/README.adoc", "/reference/rule-wording.json"})
    @SneakyThrows
    void refusesAnIncompleteArchiveWithoutWritingAPartialManual(String resource, @TempDir Path workspace) {
        Path damaged = Files.copy(ARCHIVE, workspace.resolve("incomplete.jar"));
        try (FileSystem archive = FileSystems.newFileSystem(damaged, Map.of())) {
            Files.delete(archive.getPath(resource));
        }
        Outcome outcome = ranArchive(damaged, workspace, IsolatedAccount.environment(), "usage");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains(resource), outcome.diagnostics());
    }

    /*
     * The grammar engine reads its languages through the modules the archive carries whole, so a lint
     * in each language reports a finding of the engine whether the modules are unpacked beside the
     * archive or the archive unpacks them for itself.
     */
    @ParameterizedTest
    @CsvSource(
        {
            "notes.adoc, This are a example., LanguageTool.EN_A_VS_AN",
            "notatki.pl.adoc, Mam ładnego kotaa w domu., LanguageTool.MORFOLOGIK_RULE_PL_PL"
        }
    )
    void checksGrammarInEachLanguageWithTheLibrariesUnpackedBesideIt(
        String document, String sentence, String rule, @TempDir Path workspace
    ) {
        Outcome outcome = linted(ARCHIVE, workspace, document, sentence);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("\"rule\": \"%s\"".formatted(rule)), outcome.output());
    }

    @ParameterizedTest
    @CsvSource(
        {
            "notes.adoc, This are a example., LanguageTool.EN_A_VS_AN",
            "notatki.pl.adoc, Mam ładnego kotaa w domu., LanguageTool.MORFOLOGIK_RULE_PL_PL"
        }
    )
    @SneakyThrows
    void checksGrammarInEachLanguageFromACopyWithNothingBesideIt(
        String document, String sentence, String rule, @TempDir Path workspace
    ) {
        Path bare = Files.copy(ARCHIVE, Files.createDirectories(workspace.resolve("bare")).resolve("adocent.jar"));
        Outcome outcome = linted(bare, workspace, document, sentence);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("\"rule\": \"%s\"".formatted(rule)), outcome.output());
    }

    /*
     * Whoever receives the archive may replace a library under the Lesser General Public License with a
     * modified version, which they can do only with the library as it was published. The archive names
     * each one on its class path and carries it as the very file the build resolved.
     */
    @Test
    @SneakyThrows
    void carriesEachLibraryUnderTheLesserLicenseAsTheFileTheBuildResolved() {
        try (JarFile archive = new JarFile(ARCHIVE.toFile())) {
            String classPath = Optional.ofNullable(archive.getManifest())
                .map(manifest -> manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH)).orElse("");
            assertEquals(CARRIED, List.of(classPath.split(" ")));
            for (String library : CARRIED) {
                assertArrayEquals(Files.readAllBytes(resolved(library)), carried(archive, library), library);
            }
        }
    }

    @SneakyThrows
    private static byte[] carried(JarFile archive, String library) {
        try (InputStream carried = archive.getInputStream(archive.getJarEntry(library))) {
            return carried.readAllBytes();
        }
    }

    /*
     * A library carried whole is carried once: none of its classes or resources is merged into the
     * archive beside it, apart from a resource adocent writes itself under the same name.
     */
    @Test
    @SneakyThrows
    void mergesNoEntryOfALibraryItCarriesWhole() {
        try (JarFile archive = new JarFile(ARCHIVE.toFile())) {
            List<String> merged = CARRIED.stream().map(PackagedJarIT::resolved).flatMap(PackagedJarIT::entriesOf)
                .filter(entry -> Optional.ofNullable(archive.getJarEntry(entry)).isPresent())
                .filter(entry -> !Files.exists(Path.of("target", "classes").resolve(entry)))
                .toList();
            assertEquals(List.of(), merged);
        }
    }

    /*
     * The file the build resolved for a library the archive names, read from where the test class path
     * reads it, which is the same resolution.
     */
    /*
     * Lints one sentence in a project the given archive sets up.
     */
    @SneakyThrows
    private static Outcome linted(Path archive, Path workspace, String document, String sentence) {
        Path project = Files.createDirectories(workspace.resolve("project"));
        Outcome initialized = ranArchive(archive, project, IsolatedAccount.environment(), "init");
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        Files.writeString(project.resolve(document), "= Notes%n%n%s%n".formatted(sentence));
        return ranArchive(archive, project, IsolatedAccount.environment(), "lint", document, "--json");
    }

    @SneakyThrows
    private static Path resolved(String library) {
        String artifact = Path.of(library).getFileName().toString().replace(".jar", "");
        Pattern versioned = Pattern.compile(Pattern.quote(artifact) + "-\\d[^/]*\\.jar");
        return Collections.list(ClassLoader.getSystemClassLoader().getResources("META-INF/MANIFEST.MF")).stream()
            .map(URL::toString).filter(url -> url.startsWith("jar:file:"))
            .map(url -> Path.of(URI.create(url.substring("jar:".length(), url.indexOf("!/")))))
            .filter(path -> versioned.matcher(path.getFileName().toString()).matches())
            .findFirst()
            .orElseThrow(() -> new FailedRunException("The test class path holds no %s".formatted(artifact)));
    }

    @SneakyThrows
    private static Stream<String> entriesOf(Path library) {
        try (JarFile jar = new JarFile(library.toFile())) {
            return jar.stream().map(JarEntry::getName).filter(name -> !name.endsWith("/"))
                .filter(name -> !name.startsWith(META)).toList().stream();
        }
    }

    /*
     * The model runtime is published with a native library for every platform it is built for and
     * with the debugging symbols of its macOS libraries. A run loads the library of its own platform
     * alone, and the installer accepts three, so the archive carries those three and nothing a run
     * never loads. Whether the library of this platform loads is what OfflineLintIT shows.
     */
    @Test
    void carriesTheModelRuntimeOfEachSupportedPlatformAlone() {
        assertEquals(
            new TreeSet<>(
                Set.of(
                    "linux-aarch64/libonnxruntime.so",
                    "linux-aarch64/libonnxruntime4j_jni.so",
                    "linux-x64/libonnxruntime.so",
                    "linux-x64/libonnxruntime4j_jni.so",
                    "osx-aarch64/libonnxruntime.dylib",
                    "osx-aarch64/libonnxruntime4j_jni.dylib"
                )
            ),
            nativeLibraries()
        );
    }

    @SneakyThrows
    private static Set<String> nativeLibraries() {
        try (
            FileSystem archive = FileSystems.newFileSystem(ARCHIVE, Map.of());
            Stream<Path> entries = Files.walk(archive.getPath(NATIVE_LIBRARIES))
        ) {
            Path root = archive.getPath(NATIVE_LIBRARIES);
            return entries.filter(Files::isRegularFile).map(root::relativize).map(Path::toString).collect(
                Collectors.toCollection(TreeSet::new)
            );
        }
    }

    /*
     * The streams go to files rather than to pipes, because a run read through pipes one after the
     * other stops as soon as the stream not being read fills, and every command here writes to both.
     */
    private static Outcome ran(Path workingDirectory, String... arguments) {
        return ranArchive(ARCHIVE, workingDirectory, IsolatedAccount.environment(), arguments);
    }

    @SneakyThrows
    private static Outcome ranArchive(
        Path archive, Path workingDirectory, Map<String, String> environment, String... arguments
    ) {
        ProcessBuilder builder = new ProcessBuilder(invocation(archive, arguments));
        builder.directory(workingDirectory.toFile());
        builder.environment().putAll(environment);
        Path output = Files.createTempFile(workingDirectory.getParent(), "output", ".txt");
        Path diagnostics = Files.createTempFile(workingDirectory.getParent(), "diagnostics", ".txt");
        builder.redirectOutput(output.toFile());
        builder.redirectError(diagnostics.toFile());
        int code = builder.start().waitFor();
        return new Outcome(ExitCode.of(code), Files.readString(output), Files.readString(diagnostics));
    }

    private static List<String> invocation(Path archive, String... arguments) {
        Path runtime = Path.of(System.getProperty("java.home"), "bin", "java");
        return Stream.concat(
            Stream.of(runtime.toString(), "-jar", archive.toString()), Stream.of(arguments)
        ).toList();
    }
}
