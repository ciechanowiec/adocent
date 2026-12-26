package eu.ciechanowiec.adocent.standalone;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.ExitCode;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.cert.Certificate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootstrapTest {

    private static final String GRAMMAR = "adocent-lib/grammar.jar";

    private static final String FAIL = StartedProbe.FAIL;

    private static final String PROBE = StartedProbe.LOADER;

    private static final String TEMPORARY = "temporary";

    private static final String BARE = "bare";

    @Test
    void startsInTheApplicationLoaderWhenNoLoaderNamesWhereTheClassesCameFrom(@TempDir Path temporary) {
        Optional<ClassLoader> loader = Bootstrap.loaderFor(null, temporary, silent());
        assertSame(Bootstrap.class.getClassLoader(), loader.orElseThrow());
    }

    @SneakyThrows
    @Test
    void startsInTheApplicationLoaderWhenRunFromCompiledClasses(@TempDir Path workspace) {
        Path temporary = Files.createDirectory(workspace.resolve(TEMPORARY));
        Optional<ClassLoader> loader = Bootstrap.loaderFor(sourceAt(workspace), temporary, silent());
        assertAll(
            () -> assertSame(Bootstrap.class.getClassLoader(), loader.orElseThrow()),
            () -> assertEquals(List.of(), contentsOf(temporary))
        );
    }

    @SneakyThrows
    @Test
    void startsInTheApplicationLoaderWhenTheLibrariesAreUnpackedBesideTheArchive(@TempDir Path workspace) {
        Path archive = archiveIn(workspace);
        Files.createDirectories(workspace.resolve(GRAMMAR).getParent());
        Files.writeString(workspace.resolve(GRAMMAR), "grammar");
        Path temporary = Files.createDirectory(workspace.resolve(TEMPORARY));
        Optional<ClassLoader> loader = Bootstrap.loaderFor(sourceAt(archive), temporary, silent());
        assertAll(
            () -> assertSame(Bootstrap.class.getClassLoader(), loader.orElseThrow()),
            () -> assertEquals(List.of(), contentsOf(temporary))
        );
    }

    @SneakyThrows
    @Test
    void startsInALoaderOfItsOwnOverLibrariesUnpackedAmongTheTemporaryFiles(@TempDir Path workspace) {
        Path archive = archiveIn(Files.createDirectory(workspace.resolve(BARE)));
        Path temporary = Files.createDirectory(workspace.resolve(TEMPORARY));
        ClassLoader loader = Bootstrap.loaderFor(sourceAt(archive), temporary, silent()).orElseThrow();
        try (URLClassLoader separate = (URLClassLoader) loader) {
            List<Path> unpacked = contentsOf(temporary);
            assertAll(
                () -> assertNotSame(Bootstrap.class.getClassLoader(), separate),
                () -> assertEquals(1, unpacked.size()),
                () -> assertTrue(unpacked.getFirst().getFileName().toString().startsWith("adocent-lib-")),
                () -> assertTrue(Files.isRegularFile(unpacked.getFirst().resolve(GRAMMAR))),
                () -> assertEquals("grammar", textOf(separate))
            );
        }
    }

    @SneakyThrows
    @Test
    void reportsOneDiagnosticWhenTheLibrariesCannotBeUnpacked(@TempDir Path workspace) {
        Path archive = archiveIn(Files.createDirectory(workspace.resolve(BARE)));
        Path absent = workspace.resolve("absent");
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (PrintStream diagnostics = new PrintStream(written, true, StandardCharsets.UTF_8)) {
            Optional<ClassLoader> loader = Bootstrap.loaderFor(sourceAt(archive), absent, diagnostics);
            String diagnostic = written.toString(StandardCharsets.UTF_8);
            assertAll(
                () -> assertEquals(Optional.empty(), loader),
                () -> assertEquals(1, diagnostic.lines().count()),
                () -> assertTrue(diagnostic.startsWith("The run did not finish: ")),
                () -> assertTrue(diagnostic.contains(absent.toString()))
            );
        }
    }

    @Test
    void readsNoArchiveFromALocationThatIsNoFile() {
        CodeSource remote = new CodeSource(
            urlOf(URI.create("https://adocent.invalid/adocent.jar")), (Certificate[]) null
        );
        assertEquals(Optional.empty(), Bootstrap.archiveOf(remote));
    }

    @SneakyThrows
    @Test
    void runsTheNamedClassWithTheArgumentsInTheGivenLoader() {
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(PROBE, new URL[0], BootstrapTest.class.getClassLoader())) {
            int code = Bootstrap.started(loader, StartedProbe.class.getName(), "lint", "README.adoc");
            assertEquals(2, code);
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    @SneakyThrows
    @Test
    void passesOnWhatStoppedTheRun() {
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(PROBE, new URL[0], BootstrapTest.class.getClassLoader())) {
            IllegalStateException stopped = assertThrows(
                IllegalStateException.class, () -> Bootstrap.started(loader, StartedProbe.class.getName(), FAIL)
            );
            assertEquals(Optional.of(FAIL), Optional.ofNullable(stopped.getCause()).map(Throwable::getMessage));
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    @Test
    void startsThisProcessInTheApplicationLoaderWhenRunFromCompiledClasses() {
        assertSame(Bootstrap.class.getClassLoader(), Bootstrap.loader().orElseThrow());
    }

    @SneakyThrows
    @Test
    void endsTheRunAsFailedWhereNoLoaderCouldBeMade() {
        assertEquals(
            ExitCode.FAILED.code(), Bootstrap.exitCodeOf(Optional.empty(), StartedProbe.class.getName(), "lint")
        );
    }

    @SneakyThrows
    @Test
    void endsTheRunWithTheExitCodeOfTheRunItStarted() {
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(PROBE, new URL[0], BootstrapTest.class.getClassLoader())) {
            int code = Bootstrap.exitCodeOf(Optional.of(loader), StartedProbe.class.getName(), "lint", "a", "b");
            assertEquals(3, code);
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    @Test
    void refusesAnEntryPointTheLoaderDoesNotHold() {
        ClassLoader loader = BootstrapTest.class.getClassLoader();
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try {
            IllegalStateException refused = assertThrows(
                IllegalStateException.class, () -> Bootstrap.started(
                    loader, "eu.ciechanowiec.adocent.standalone.Absent"
                )
            );
            assertInstanceOf(ClassNotFoundException.class, refused.getCause());
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    @SneakyThrows
    private static Path archiveIn(Path directory) {
        Path library = CarriedArchive.withResources(
            directory.resolve("grammar-source.jar"), Map.of("grammar.txt", "grammar")
        );
        byte[] carried = Files.readAllBytes(library);
        Files.delete(library);
        return CarriedArchive.withClassPath(
            directory.resolve("adocent.jar"), Optional.of(GRAMMAR), Map.of(GRAMMAR, carried)
        );
    }

    private static CodeSource sourceAt(Path location) {
        return new CodeSource(urlOf(location.toUri()), (Certificate[]) null);
    }

    @SneakyThrows
    private static URL urlOf(URI uri) {
        return uri.toURL();
    }

    private static PrintStream silent() {
        return new PrintStream(PrintStream.nullOutputStream(), true, StandardCharsets.UTF_8);
    }

    @SneakyThrows
    private static List<Path> contentsOf(Path directory) {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.toList();
        }
    }

    @SneakyThrows
    private static String textOf(ClassLoader loader) {
        try (InputStream content = Objects.requireNonNull(loader.getResourceAsStream("grammar.txt"))) {
            return new String(content.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
