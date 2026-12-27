package eu.ciechanowiec.adocent.maven;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The Java process each command of the application runs in.
 *
 * <p>The application sets properties that hold for a whole process, among them the one that stops every
 * name lookup, which would stop the downloads of the build as well. It therefore never runs inside Maven.
 *
 * @param classPath the class path the application is started with
 * @param directory the directory the command runs in
 * @param init      the command a diagnostic names for putting a project in order, as its user types it
 */
record ApplicationProcess(String classPath, Path directory, String init) {

    private static final String ENTRY_POINT = "eu.ciechanowiec.adocent.cli.Adocent";

    /*
     * The options the launcher of the installed command starts Java with, and the native access the
     * manifest of the standalone archive grants. The last option is the plugin's own. Java writes some
     * reasons for not starting to standard output, where nothing but the answer of the
     * application is expected.
     */
    private static final List<String> OPTIONS = List.of(
        "-Xmx2g", "--sun-misc-unsafe-memory-access=allow", "--enable-native-access=ALL-UNNAMED",
        "-XX:+DisplayVMOutputToStderr"
    );

    /**
     * Runs one command of the application.
     *
     * @param arguments the command and its arguments
     * @return how the process ended
     */
    ProcessEnding ended(String... arguments) {
        try {
            return this.isolated(List.of(arguments));
        } catch (IOException exception) {
            throw new UncheckedIOException("adocent could not be started", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The run of adocent was interrupted", exception);
        }
    }

    /*
     * The process gets a directory of its own for its temporary files, which goes away with it.
     */
    private ProcessEnding isolated(List<String> arguments) throws IOException, InterruptedException {
        Path workspace = Files.createTempDirectory("adocent-maven-");
        try {
            return this.ran(arguments, workspace);
        } finally {
            removed(workspace);
        }
    }

    /*
     * The streams go to files rather than to pipes, because a process read through pipes one after the
     * other stops as soon as the stream not being read fills.
     */
    private ProcessEnding ran(List<String> arguments, Path workspace) throws IOException, InterruptedException {
        Path temporary = Files.createDirectory(workspace.resolve("temporary"));
        Path output = workspace.resolve("output");
        Path diagnostics = workspace.resolve("diagnostics");
        List<String> command = Stream.of(
            List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()), OPTIONS,
            List.of(
                "-Djava.io.tmpdir=" + temporary, "-Dadocent.temporary=" + temporary, "-Dadocent.init=" + this.init(),
                "-cp", this.classPath(), ENTRY_POINT
            ), arguments
        ).flatMap(List::stream).toList();
        int code = new ProcessBuilder(command).directory(this.directory().toFile()).redirectOutput(output.toFile())
            .redirectError(diagnostics.toFile()).start().waitFor();
        return new ProcessEnding(code, Files.readString(output), Files.readString(diagnostics));
    }

    private static void removed(Path directory) throws IOException {
        try (Stream<Path> tree = Files.walk(directory)) {
            for (Path path : tree.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
