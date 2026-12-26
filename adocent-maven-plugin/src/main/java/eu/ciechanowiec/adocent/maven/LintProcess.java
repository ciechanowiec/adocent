package eu.ciechanowiec.adocent.maven;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The Java process each document is linted in.
 *
 * <p>The application sets properties that hold for a whole process, among them the one that stops every
 * name lookup, which would stop the downloads of the build as well. It therefore never runs inside Maven.
 *
 * @param classPath the class path the application is started with
 * @param directory the directory the documents are named from
 */
record LintProcess(String classPath, Path directory) {

    private static final String ENTRY_POINT = "eu.ciechanowiec.adocent.cli.Adocent";

    /*
     * The options the launcher of the installed command starts Java with, and the native access the
     * manifest of the standalone archive grants. The last option is the plugin's own. Java writes some
     * reasons for not starting to standard output, where LintReport expects nothing but a report.
     */
    private static final List<String> OPTIONS = List.of(
        "-Xmx2g", "--sun-misc-unsafe-memory-access=allow", "--enable-native-access=ALL-UNNAMED",
        "-XX:+DisplayVMOutputToStderr"
    );

    /**
     * Lints one document.
     *
     * @param document the path of the document, relative to the directory
     * @return how the lint ended
     */
    LintReport linted(String document) {
        try {
            return this.isolated(document);
        } catch (IOException exception) {
            throw new UncheckedIOException("adocent could not be started", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The lint of %s was interrupted".formatted(document), exception);
        }
    }

    /*
     * The process gets a directory of its own for its temporary files, which goes away with it.
     */
    private LintReport isolated(String document) throws IOException, InterruptedException {
        Path workspace = Files.createTempDirectory("adocent-maven-");
        try {
            return this.ran(document, workspace);
        } finally {
            removed(workspace);
        }
    }

    /*
     * The streams go to files rather than to pipes, because a process read through pipes one after the
     * other stops as soon as the stream not being read fills.
     */
    private LintReport ran(String document, Path workspace) throws IOException, InterruptedException {
        Path temporary = Files.createDirectory(workspace.resolve("temporary"));
        Path output = workspace.resolve("output");
        Path diagnostics = workspace.resolve("diagnostics");
        List<String> command = Stream.of(
            List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()), OPTIONS,
            List.of(
                "-Djava.io.tmpdir=" + temporary, "-Dadocent.temporary=" + temporary, "-cp", this.classPath(),
                ENTRY_POINT, "lint", document
            )
        ).flatMap(List::stream).toList();
        int code = new ProcessBuilder(command).directory(this.directory().toFile()).redirectOutput(output.toFile())
            .redirectError(diagnostics.toFile()).start().waitFor();
        return new LintReport(document, code, Files.readString(output), Files.readString(diagnostics));
    }

    private static void removed(Path directory) throws IOException {
        try (Stream<Path> tree = Files.walk(directory)) {
            for (Path path : tree.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
