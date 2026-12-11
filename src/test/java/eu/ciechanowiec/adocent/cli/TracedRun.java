package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.OwnedTemporaryDirectory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import jdk.jfr.consumer.RecordingFile;
import lombok.SneakyThrows;

/**
 * The packaged archive started the way the launcher starts it, with every file it reads written down.
 *
 * <p>The archive is started with java -jar and the options the launcher passes, and with nothing else on
 * the class path, so what runs is the one file a reader installs, with the libraries it carries whole
 * unpacked beside it as the installer unpacks them. A run can also be made from a copy of the archive
 * with nothing beside it, which unpacks those libraries into its temporary directory instead. It is
 * given a home directory of its own, holding a Git configuration and the font cache of the PDF library, which a run
 * that read the
 * files of its account would read, and a temporary directory of its own, as the launcher gives one.
 * Flight Recorder writes down every file Java reads, and what it wrote down is read back once the run
 * has ended. A file the Ruby runtime opens through its native calls is not among them, so what the
 * Ruby side of a run reads is read from what the run produced instead.
 *
 * @param workspace the directory the run keeps its home, its temporary directory and its record in
 * @param archive   the archive the run starts
 */
record TracedRun(Path workspace, Path archive) {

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

    /*
     * The runtime image reference a copy of the archive on the host carries and the copy inside the
     * image does not.
     */
    private static final String REFERENCE = "container/runtime-image.txt";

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
     * Prepares runs of the archive the build wrote, with its libraries unpacked beside it.
     *
     * @param workspace the directory the run keeps its home, its temporary directory and its record in
     */
    TracedRun(Path workspace) {
        this(workspace, ARCHIVE);
    }

    /**
     * Prepares runs of a copy of the archive with nothing beside it.
     *
     * @param workspace the directory the run keeps its home, its temporary directory, its record and the
     *                  copy in
     * @return the runs
     */
    @SneakyThrows
    static TracedRun bare(Path workspace) {
        Path directory = Files.createDirectories(workspace.resolve("bare"));
        return new TracedRun(workspace, Files.copy(ARCHIVE, directory.resolve(ARCHIVE.getFileName())));
    }

    /**
     * Prepares runs of a copy of the archive that carries no runtime image reference, with nothing
     * beside it.
     *
     * <p>The copy the runtime image carries is such a copy, so a run of this one performs every command
     * where it is, a DOCX conversion among them, which a copy carrying a reference hands to the image.
     *
     * @param workspace the directory the run keeps its home, its temporary directory, its record and the
     *                  copy in
     * @return the runs
     */
    @SneakyThrows
    static TracedRun inImage(Path workspace) {
        Path copy = Files.createDirectories(workspace.resolve("image")).resolve(ARCHIVE.getFileName());
        try (
            ZipFile archive = new ZipFile(ARCHIVE.toFile());
            ZipOutputStream written = new ZipOutputStream(Files.newOutputStream(copy))
        ) {
            archive.stream().filter(entry -> !REFERENCE.equals(entry.getName()))
                .forEach(entry -> copied(archive, entry, written));
        }
        return new TracedRun(workspace, copy);
    }

    /**
     * Sets up a writing project in the given directory, under the Git identity the tests use.
     *
     * @param project the directory to initialize
     * @return how the initialization ended
     */
    static Outcome initialized(Path project) {
        return new TracedRun(project).ran(
            project, new Launch(IsolatedAccount.environment(), List.of(), TracedRun::unattended), "init"
        );
    }

    /**
     * Runs the archive in the project with the given arguments and records what it read.
     *
     * @param project   the directory the run is started in
     * @param arguments the command and its arguments
     * @return how the run ended and what it read
     */
    Traced traced(Path project, String... arguments) {
        return this.traced(project, Map.of(), TracedRun::unattended, arguments);
    }

    /**
     * Runs the archive in the project with the given arguments and variables, does the given work while
     * it runs, and records what it read.
     *
     * <p>The run is waited for once the work is done, so a run that lasts until it is stopped is
     * stopped by the work.
     *
     * @param project   the directory the run is started in
     * @param variables the variables the run is started with in addition to its home directory
     * @param during    the work done while the run is running
     * @param arguments the command and its arguments
     * @return how the run ended and what it read
     */
    @SneakyThrows
    Traced traced(Path project, Map<String, String> variables, Consumer<LiveRun> during, String... arguments) {
        Path home = account(Files.createDirectories(this.workspace().resolve("home")));
        Path temporary = Files.createDirectories(this.workspace().resolve("temporary"));
        Path recording = this.workspace().resolve("run.jfr");
        Path settings = Files.writeString(this.workspace().resolve("reads.jfc"), SETTINGS);
        Map<String, String> environment = new HashMap<>(variables);
        environment.put("HOME", home.toString());
        environment.put("XDG_CONFIG_HOME", home.resolve(".config").toString());
        List<String> options = List.of(
            "-XX:FlightRecorderOptions=repository=" + Files.createDirectories(this.workspace().resolve("jfr")),
            "-XX:StartFlightRecording=filename=%s,settings=%s".formatted(recording, settings),
            "-Duser.home=" + home, "-Djava.io.tmpdir=" + temporary,
            "-D%s=%s".formatted(OwnedTemporaryDirectory.PROPERTY, temporary)
        );
        Outcome outcome = this.ran(project, new Launch(environment, options, during), arguments);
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
    private Outcome ran(Path directory, Launch launch, String... arguments) {
        List<String> command = Stream.of(
            Stream.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()),
            launch.options().stream(),
            Stream.of("-Xmx2g"),
            tiers(List.of(arguments)),
            Stream.of("--sun-misc-unsafe-memory-access=allow", "-jar", this.archive().toString()),
            Stream.of(arguments)
        ).flatMap(part -> part).toList();
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile());
        builder.environment().putAll(launch.environment());
        Path output = Files.createTempFile(directory.getParent(), "output", ".txt");
        Path diagnostics = Files.createTempFile(directory.getParent(), "diagnostics", ".txt");
        builder.redirectOutput(output.toFile());
        builder.redirectError(diagnostics.toFile());
        Process started = builder.start();
        launch.during().accept(new LiveRun(started, output));
        int code = started.waitFor();
        return new Outcome(ExitCode.of(code), Files.readString(output), Files.readString(diagnostics));
    }

    /*
     * The compiler option the launcher starts a command with: none for a preview and for a conversion
     * to PDF, which keep both tiers, and a stop at the first tier for every other run.
     */
    private static Stream<String> tiers(List<String> arguments) {
        String command = arguments.isEmpty() ? "" : arguments.getFirst();
        boolean pdf = IntStream.range(1, arguments.size()).anyMatch(index -> pdfAt(arguments, index));
        boolean preview = "watch".equals(command);
        boolean conversionToPdf = "convert".equals(command) && pdf;
        boolean both = preview || conversionToPdf;
        return both ? Stream.empty() : Stream.of("-XX:TieredStopAtLevel=1");
    }

    private static boolean pdfAt(List<String> arguments, int index) {
        boolean attached = Set.of("--to=pdf", "-t=pdf", "-tpdf").contains(arguments.get(index));
        boolean named = Set.of("--to", "-t").contains(arguments.get(index - 1)) && "pdf".equals(arguments.get(index));
        return attached || named;
    }

    /*
     * Writes one entry of the archive into the copy as it stands, stored or compressed as it was. The
     * size it takes compressed is left for the copy to work out, since compressing again need not give
     * the same bytes.
     */
    @SneakyThrows
    private static void copied(ZipFile archive, ZipEntry entry, ZipOutputStream written) {
        ZipEntry kept = new ZipEntry(entry);
        kept.setCompressedSize(-1);
        written.putNextEntry(kept);
        try (InputStream input = archive.getInputStream(entry)) {
            input.transferTo(written);
        }
        written.closeEntry();
    }

    /*
     * Leaves a run alone while it runs, so it is only waited for.
     */
    private static void unattended(LiveRun running) {
        Objects.requireNonNull(running);
    }

    /*
     * How the archive is started: the variables and the options of the virtual machine it is started
     * with, and the work done while it runs.
     */
    private record Launch(Map<String, String> environment, List<String> options, Consumer<LiveRun> during) {
    }
}
