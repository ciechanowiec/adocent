package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import jdk.jfr.consumer.RecordingFile;
import lombok.SneakyThrows;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A lint the archive performs in its own process reads nothing outside the repository it lints and
 * looks no name up anywhere but in the hosts file the process names.
 *
 * <p>The archive is started the way the runtime image starts it: a copy without the runtime image
 * reference, beside the libraries the image carries, so the lint is performed in the process rather
 * than handed to a container. That is the lint a host performs once it supplies what the image does.
 *
 * <p>The process is given a home directory of its own, holding a Git configuration and the font cache
 * of the PDF library, which a lint that read the files of its account would read. Flight Recorder
 * writes down every file the process reads, and the test reads that record afterwards. The project
 * cites a PDF with a text layer set in a font the PDF leaves out, which makes the PDF library choose a
 * font, and a scanned PDF, which makes the run render pages and recognize text with the models. Git is
 * a program of its own, which the record does not see, so what it reads is proven where it is asked.
 */
class OfflineLintIT {

    private static final String JAR_PROPERTY = "adocent.jar";

    private static final Path ARCHIVE = Path.of(
        Optional.ofNullable(System.getProperty(JAR_PROPERTY)).orElseThrow(
            () -> new FailedRunException(
                "Run this through the build, which states the packaged JAR in the %s property".formatted(
                    JAR_PROPERTY
                )
            )
        )
    ).toAbsolutePath();

    private static final String IMAGE_REFERENCE = "/container/runtime-image.txt";

    private static final String OPENING = "The retention period is 90 calendar days.";

    private static final Path SCANNED = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    private static final String SOURCES = ".adocent/resources/sources";

    private static final String DOCUMENT = "offline.adoc";

    private static final float FONT_SIZE = 12;

    private static final float MARGIN = 72;

    private static final float TOP = 700;

    private static final String SETTINGS = """
        <?xml version="1.0" encoding="UTF-8"?>
        <configuration version="2.0">
          <event name="jdk.FileRead">
            <setting name="enabled">true</setting>
            <setting name="threshold">0 ms</setting>
          </event>
        </configuration>
        """;

    @Test
    @SneakyThrows
    void lintsWithoutReadingOutsideTheRepositoryOrLookingAnythingUp(@TempDir Path workspace) {
        Path project = Files.createDirectories(workspace.resolve("project"));
        Path home = account(Files.createDirectories(workspace.resolve("home")));
        Path archive = inProcess(workspace.resolve("adocent.jar"));
        Archive started = new Archive(archive, project);
        Outcome initialized = started.ran(IsolatedAccount.environment(), List.of(), "init");
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        written(project);
        Path recording = workspace.resolve("lint.jfr");
        Path settings = Files.writeString(workspace.resolve("reads.jfc"), SETTINGS);
        Outcome linted = started.ran(
            Map.of("HOME", home.toString(), "XDG_CONFIG_HOME", home.resolve(".config").toString()),
            List.of(
                "-XX:StartFlightRecording=filename=%s,settings=%s".formatted(recording, settings),
                "-Duser.home=" + home
            ),
            "lint", DOCUMENT, "--json"
        );
        assertNotEquals(ExitCode.FAILED, linted.code(), linted.diagnostics());
        assertTrue(linted.output().contains("\"findings\""), linted.output());
        assertFalse(linted.output().contains("Source.Quote"), linted.output());
        List<Path> read = read(recording);
        assertEquals(List.of(), read.stream().filter(path -> under(path, home)).toList());
        assertEquals(List.of(), read.stream().filter(path -> !allowed(path, project, archive)).toList());
        assertTrue(read.stream().anyMatch(path -> path.getFileName().toString().startsWith("adocent-hosts-")));
    }

    /*
     * The files an account keeps that a lint must not read: a Git configuration that ignores every
     * document, and a font cache of the PDF library that names no font.
     */
    @SneakyThrows
    private static Path account(Path home) {
        Path ignored = Files.writeString(home.resolve("ignored"), "*.adoc\n");
        Files.writeString(home.resolve(".gitconfig"), "[core]%n\texcludesFile = %s%n".formatted(ignored));
        Files.writeString(home.resolve(".pdfbox.cache"), "");
        return home;
    }

    /*
     * The copy the runtime image carries is the archive without the runtime image reference, which is
     * what tells a run that it performs a lint itself.
     */
    @SneakyThrows
    private static Path inProcess(Path copy) {
        Files.copy(ARCHIVE, copy);
        try (FileSystem archive = FileSystems.newFileSystem(copy, Map.of())) {
            Files.delete(archive.getPath(IMAGE_REFERENCE));
        }
        return copy;
    }

    @SneakyThrows
    private static void written(Path project) {
        Path sources = project.resolve(SOURCES);
        textLayer(sources.resolve("retention.pdf"));
        Files.copy(SCANNED, sources.resolve("scanned-statute-1919.pdf"));
        String starter = Files.readString(project.resolve("README.adoc"));
        String header = starter.substring(0, starter.indexOf("== Introduction"));
        String body = """
            == Sources Read

            The retention period is settled by the copy.footnote:copy-note[<<copy>>, page 1: "+%s+"]

            The statute concerns the journal.footnote:statute-note[<<statute>>, page 1: "+Ustawa+"]

            [[sources]]
            == Sources

            . [[copy,The copy]]_The copy_
            [horizontal.source-fields]
            Archived as:: `%s/retention.pdf`

            . [[statute,The statute]]_The statute_
            [horizontal.source-fields]
            Archived as:: `%s/scanned-statute-1919.pdf`
            """.formatted(OPENING, SOURCES, SOURCES);
        Files.writeString(project.resolve(DOCUMENT), header + body);
        IsolatedAccount.configured().git().required(project, "Staging failed", List.of("add", "--all"));
        IsolatedAccount.configured().git().required(
            project, "Committing failed", List.of("commit", "--quiet", "--message", "Add the offline document")
        );
    }

    /*
     * One page whose words are set in a standard font the PDF names and leaves out.
     */
    @SneakyThrows
    private static void textLayer(Path file) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            lettered(document, page);
            document.save(file.toFile());
        }
    }

    @SneakyThrows
    private static void lettered(PDDocument document, PDPage page) {
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
            content.beginText();
            content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), FONT_SIZE);
            content.newLineAtOffset(MARGIN, TOP);
            content.showText(OPENING);
            content.endText();
        }
    }

    @SneakyThrows
    private static List<Path> read(Path recording) {
        return RecordingFile.readAllEvents(recording).stream()
            .map(event -> Optional.ofNullable(event.getString("path")))
            .flatMap(Optional::stream)
            .map(Path::of)
            .distinct()
            .toList();
    }

    private static boolean allowed(Path path, Path project, Path archive) {
        return device(path) || Stream.concat(
            Stream.of(project, archive, Path.of(System.getProperty("java.home")), temporary()), libraries().stream()
        ).anyMatch(root -> under(path, root));
    }

    /*
     * Java reads the randomness it seeds with from a device of the operating system, which is no file
     * of anyone's. A device is what exists and is neither a file nor a directory.
     */
    private static boolean device(Path path) {
        return Files.exists(path) && !Files.isRegularFile(path) && !Files.isDirectory(path);
    }

    private static boolean under(Path path, Path root) {
        return path.startsWith(root) || path.startsWith(real(root));
    }

    private static Path real(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException _) {
            return path;
        }
    }

    private static Path temporary() {
        return Path.of(System.getProperty("java.io.tmpdir"));
    }

    /*
     * The libraries the runtime image carries are the ones the tests run with. Surefire states the
     * classpath of the tests in a property of its own, because the classpath of its process is a
     * single archive naming the rest.
     */
    private static List<Path> libraries() {
        String classpath = Optional.ofNullable(System.getProperty("surefire.test.class.path"))
            .orElseGet(() -> System.getProperty("java.class.path"));
        return Stream.of(classpath.split(File.pathSeparator))
            .filter(entry -> entry.endsWith(".jar"))
            .map(Path::of)
            .toList();
    }

    /**
     * The copy of the archive a process is started from, and the directory it is started in.
     *
     * @param archive   the copy of the archive
     * @param directory the working directory of the process
     */
    private record Archive(Path archive, Path directory) {

        @SneakyThrows
        Outcome ran(Map<String, String> environment, List<String> options, String... arguments) {
            List<String> command = Stream.of(
                Stream.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()),
                options.stream(),
                Stream.of(
                    "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow", "-cp",
                    Stream.concat(Stream.of(this.archive()), libraries().stream()).map(Path::toString)
                        .collect(Collectors.joining(File.pathSeparator)),
                    Adocent.class.getName()
                ),
                Stream.of(arguments)
            ).flatMap(part -> part).toList();
            ProcessBuilder builder = new ProcessBuilder(command).directory(this.directory().toFile());
            builder.environment().putAll(environment);
            Path output = Files.createTempFile(this.directory().getParent(), "output", ".txt");
            Path diagnostics = Files.createTempFile(this.directory().getParent(), "diagnostics", ".txt");
            builder.redirectOutput(output.toFile());
            builder.redirectError(diagnostics.toFile());
            int code = builder.start().waitFor();
            return new Outcome(ExitCode.of(code), Files.readString(output), Files.readString(diagnostics));
        }
    }
}
