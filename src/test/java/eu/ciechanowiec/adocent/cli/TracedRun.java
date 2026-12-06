package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.OwnedTemporaryDirectory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import jdk.jfr.consumer.RecordingFile;
import lombok.SneakyThrows;

/**
 * The packaged archive started the way the launcher starts it, with every file it reads written down.
 *
 * <p>The archive is started with java -jar and the options the launcher passes, and with nothing else on
 * the class path, so what runs is the one file a reader installs. It is given a home directory of its
 * own, holding a Git configuration and the font cache of the PDF library, which a run that read the
 * files of its account would read, and a temporary directory of its own, as the launcher gives one.
 * Flight Recorder writes down every file Java reads, and what it wrote down is read back once the run
 * has ended. A file the Ruby runtime opens through its native calls is not among them, so what the
 * Ruby side of a run reads is read from what the run produced instead.
 *
 * @param workspace the directory the run keeps its home, its temporary directory and its record in
 */
record TracedRun(Path workspace) {

    private static final String JAR_PROPERTY = "adocent.jar";

    /**
     * The packaged archive the build states.
     */
    static final Path ARCHIVE = Path.of(
        Optional.ofNullable(System.getProperty(JAR_PROPERTY)).orElseThrow(
            () -> new FailedRunException(
                "Run this through the build, which states the packaged JAR in the %s property".formatted(
                    JAR_PROPERTY
                )
            )
        )
    ).toAbsolutePath();

    private static final String LINKER_CONFIGURATION = "/etc/ld.so.conf";

    private static final String HOSTS_FILE = "adocent-hosts-";

    /*
     * The Java libraries the Ruby libraries of a PDF conversion ask for, where a local Maven repository
     * keeps them.
     */
    private static final List<String> BROKEN_LIBRARIES = List.of(
        "org/snakeyaml/snakeyaml-engine/2.9/snakeyaml-engine-2.9.jar",
        "org/bouncycastle/bcprov-jdk18on/1.79/bcprov-jdk18on-1.79.jar",
        "org/bouncycastle/bcpkix-jdk18on/1.79/bcpkix-jdk18on-1.79.jar",
        "org/bouncycastle/bctls-jdk18on/1.79/bctls-jdk18on-1.79.jar",
        "org/bouncycastle/bcutil-jdk18on/1.79/bcutil-jdk18on-1.79.jar"
    );

    private static final String SETTINGS = """
        <?xml version="1.0" encoding="UTF-8"?>
        <configuration version="2.0">
          <event name="jdk.FileRead">
            <setting name="enabled">true</setting>
            <setting name="threshold">0 ms</setting>
          </event>
        </configuration>
        """;

    /**
     * Sets up a writing project in the given directory, under the Git identity the tests use.
     *
     * @param project the directory to initialize
     * @return how the initialization ended
     */
    static Outcome initialized(Path project) {
        return ran(project, IsolatedAccount.environment(), List.of(), "init");
    }

    /**
     * Runs the archive in the project with the given arguments and records what it read.
     *
     * @param project   the directory the run is started in
     * @param arguments the command and its arguments
     * @return how the run ended and what it read
     */
    @SneakyThrows
    Traced traced(Path project, String... arguments) {
        Path home = account(Files.createDirectories(this.workspace().resolve("home")));
        Path temporary = Files.createDirectories(this.workspace().resolve("temporary"));
        Path recording = this.workspace().resolve("run.jfr");
        Path settings = Files.writeString(this.workspace().resolve("reads.jfc"), SETTINGS);
        Outcome outcome = ran(
            project,
            Map.of("HOME", home.toString(), "XDG_CONFIG_HOME", home.resolve(".config").toString()),
            List.of(
                "-XX:FlightRecorderOptions=repository=" + Files.createDirectories(this.workspace().resolve("jfr")),
                "-XX:StartFlightRecording=filename=%s,settings=%s".formatted(recording, settings),
                "-Duser.home=" + home, "-Djava.io.tmpdir=" + temporary,
                "-D%s=%s".formatted(OwnedTemporaryDirectory.PROPERTY, temporary)
            ),
            arguments
        );
        return new Traced(outcome, read(recording), project, home, temporary);
    }

    /*
     * The files an account keeps that a run must not read: a Git configuration that ignores every
     * document, a font cache of the PDF library that names no font, and a local Maven repository the
     * Ruby runtime would look for Java libraries in. The Maven settings that would say where that
     * repository is are a directory, which the runtime reports on standard error when it tries to read
     * them, and the libraries a PDF conversion asks for are broken copies, which stop a run that loads
     * them. Flight Recorder sees neither, because the Ruby runtime reads them through native calls, so
     * what a run makes of them is what shows that it left them alone.
     */
    @SneakyThrows
    private static Path account(Path home) {
        Path ignored = Files.writeString(home.resolve("ignored"), "*.adoc\n");
        Files.writeString(home.resolve(".gitconfig"), "[core]%n\texcludesFile = %s%n".formatted(ignored));
        Files.writeString(home.resolve(".pdfbox.cache"), "");
        Path maven = home.resolve(".m2");
        Files.createDirectories(maven.resolve("settings.xml"));
        BROKEN_LIBRARIES.forEach(library -> broken(maven.resolve("repository").resolve(library)));
        return home;
    }

    @SneakyThrows
    private static void broken(Path library) {
        Files.createDirectories(library.getParent());
        Files.writeString(library, "not a Java archive");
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

    /*
     * Starts the archive in the given directory the way the launcher starts it.
     */
    @SneakyThrows
    private static Outcome ran(
        Path directory, Map<String, String> environment, List<String> options, String... arguments
    ) {
        List<String> command = Stream.of(
            Stream.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()),
            options.stream(),
            Stream.of(
                "-Xmx2g", "-XX:TieredStopAtLevel=1", "--sun-misc-unsafe-memory-access=allow", "-jar",
                ARCHIVE.toString()
            ),
            Stream.of(arguments)
        ).flatMap(part -> part).toList();
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile());
        builder.environment().putAll(environment);
        Path output = Files.createTempFile(directory.getParent(), "output", ".txt");
        Path diagnostics = Files.createTempFile(directory.getParent(), "diagnostics", ".txt");
        builder.redirectOutput(output.toFile());
        builder.redirectError(diagnostics.toFile());
        int code = builder.start().waitFor();
        return new Outcome(ExitCode.of(code), Files.readString(output), Files.readString(diagnostics));
    }

    /*
     * On Linux the native calls of the Ruby runtime find the libraries of the system where the dynamic
     * linker is configured to look for them, which is what the linker configuration lists. It is a file
     * of the operating system rather than of anyone's, as the devices are, and names no font, setting
     * or rule a run could answer differently by.
     */
    private static boolean linking(Path path) {
        return path.toString().startsWith(LINKER_CONFIGURATION);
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

    /*
     * The temporary directory of the test process, under which every workspace lies. The run itself
     * is given one of its own inside its workspace.
     */
    private static Path processTemporary() {
        return Path.of(System.getProperty("java.io.tmpdir"));
    }

    /**
     * How a traced run ended and what it read.
     *
     * @param outcome   the exit code and the two streams of the run
     * @param read      every file the process read, each once
     * @param project   the directory the run was started in
     * @param home      the home directory the run was given
     * @param temporary the temporary directory the run was given
     */
    record Traced(Outcome outcome, List<Path> read, Path project, Path home, Path temporary) {

        /**
         * Lists what the run read in the home directory it was given.
         *
         * @return the files, none for a run that read nothing of its account
         */
        List<Path> readInHome() {
            return this.read().stream().filter(path -> under(path, this.home())).toList();
        }

        /**
         * Lists what the run read outside the project, the archive, Java and its temporary directory.
         *
         * @return the files, none for a run that read nothing of the machine
         */
        List<Path> readOutside() {
            return this.read().stream().filter(path -> !this.allowed(path)).toList();
        }

        /**
         * Tells whether the run read the hosts file it names for itself, which is how it answers a name
         * lookup without asking the network.
         *
         * @return whether the hosts file the run wrote into its temporary directory was read
         */
        boolean readItsHostsFile() {
            return this.read().stream().anyMatch(
                path -> under(path, this.temporary()) && path.getFileName().toString().startsWith(HOSTS_FILE)
            );
        }

        /**
         * Lists what is left of the temporary directory, deepest last.
         *
         * @return the remaining paths, none once the directory is gone
         */
        @SneakyThrows
        List<Path> left() {
            if (!Files.exists(this.temporary())) {
                return List.of();
            }
            try (Stream<Path> tree = Files.walk(this.temporary())) {
                return tree.toList();
            }
        }

        private boolean allowed(Path path) {
            return device(path) || linking(path)
                || Stream.of(this.project(), ARCHIVE, Path.of(System.getProperty("java.home")), processTemporary())
                    .anyMatch(root -> under(path, root));
        }
    }
}
