package eu.ciechanowiec.adocent.maven;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.eclipse.aether.artifact.Artifact;

/**
 * A project of its own that lints and exports its documents with the plugin this build packaged.
 *
 * <p>Maven runs the project offline. A local repository inside the workspace holds the archives this build
 * packaged, without the project files they are published with, and every library comes from the local
 * repository this build filled.
 *
 * @param workspace the directory that holds the project and its local repository
 */
record SampleBuild(Path workspace) {

    private static final String VERSION = System.getProperty("adocent.version");

    /**
     * The goal that initializes a project, by its full coordinates.
     */
    static final String INIT_GOAL = "eu.ciechanowiec:adocent-maven-plugin:%s:init".formatted(VERSION);

    /**
     * The command a diagnostic of the plugin names.
     */
    static final String INIT_COMMAND = "mvn " + INIT_GOAL;

    private static final Path CHECKOUT = Path.of("..").toAbsolutePath().normalize();

    private static final String GROUP = "eu/ciechanowiec";

    /**
     * Sets a writing project up whose plugin lints the given documents.
     *
     * @param workspace the directory to hold the project
     * @param documents the documents the plugin is configured with
     * @return the project
     */
    static SampleBuild linting(Path workspace, String... documents) {
        return declaring(workspace, listed("document", documents), "lint");
    }

    /**
     * Sets a writing project up whose plugin lints the given documents only where Maven is started.
     *
     * @param workspace the directory to hold the project
     * @param documents the documents the plugin is configured with
     * @return the project
     */
    static SampleBuild lintingOnceAtTheRoot(Path workspace, String... documents) {
        return declaring(
            workspace, listed("document", documents) + "<runOnlyAtExecutionRoot>true</runOnlyAtExecutionRoot>", "lint"
        );
    }

    /**
     * Sets a writing project up whose plugin reports the errors of the given documents without failing.
     *
     * @param workspace the directory to hold the project
     * @param documents the documents the plugin is configured with
     * @return the project
     */
    static SampleBuild reporting(Path workspace, String... documents) {
        return declaring(workspace, listed("document", documents) + "<failOnError>false</failOnError>", "lint");
    }

    /**
     * Sets a writing project up whose plugin lints and exports the given documents.
     *
     * @param workspace the directory to hold the project
     * @param format    the format the plugin is configured with
     * @param documents the documents the plugin is configured with
     * @return the project
     */
    static SampleBuild exporting(Path workspace, String format, String... documents) {
        return declaring(workspace, listed("document", documents) + listed("format", format), "lint", "convert");
    }

    private static String listed(String name, String... values) {
        return Stream.of(values).map(value -> "<%1$s>%2$s</%1$s>".formatted(name, value))
            .collect(Collectors.joining("", "<%ss>".formatted(name), "</%ss>".formatted(name)));
    }

    @SneakyThrows
    private static SampleBuild declaring(Path workspace, String configuration, String... goals) {
        SampleBuild build = supplied(workspace);
        Files.writeString(
            build.project().resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>sample</groupId>
                  <artifactId>sample</artifactId>
                  <version>1</version>
                  <packaging>pom</packaging>
                  <build><plugins><plugin>
                    <groupId>eu.ciechanowiec</groupId>
                    <artifactId>adocent-maven-plugin</artifactId>
                    <version>%s</version>
                    <configuration>%s</configuration>
                    <executions><execution>%s</execution></executions>
                  </plugin></plugins></build>
                </project>
                """.formatted(VERSION, configuration, listed("goal", goals))
        );
        Outcome outcome = build.ran(Map.of(), INIT_GOAL);
        if (outcome.code() != 0) {
            throw new IllegalStateException(outcome.output());
        }
        return build;
    }

    /**
     * Gives an empty project directory beside a local repository that holds the plugin.
     *
     * @param workspace the directory to hold both
     * @return the build, whose directory holds no project file yet
     */
    @SneakyThrows
    static SampleBuild supplied(Path workspace) {
        SampleBuild build = new SampleBuild(workspace);
        Files.createDirectories(build.project());
        for (String artifact : List.of("adocent", "adocent-maven-plugin")) {
            Path target = CHECKOUT.resolve(artifact).resolve("target");
            Files.copy(target.resolve(fileOf(artifact, ".jar")), build.installed(artifact, ".jar"));
        }
        Files.copy(Path.of("pom.xml"), build.installed("adocent-maven-plugin", ".pom"));
        build.suppliedWithModels();
        return build;
    }

    /*
     * Models this checkout built and Maven Central doesn't have yet reach the project from here. An archive
     * left by another build has another digest than the application names and is passed over.
     */
    @SneakyThrows
    private void suppliedWithModels() {
        LockedLibrary models = this.locked("adocent-models");
        Path inProject = this.placed(models);
        Path built = CHECKOUT.resolve("adocent-models").resolve("target").resolve(inProject.getFileName());
        if (Files.isRegularFile(built) && models.digest().equals(digestOf(built))) {
            Files.copy(built, inProject);
        }
    }

    @SneakyThrows
    private static String digestOf(Path file) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private LockedLibrary locked(String artifact) {
        return LibraryLock.of(this.installed("adocent", ".jar")).libraries().stream()
            .filter(library -> artifact.equals(library.artifact().getArtifactId())).findFirst().orElseThrow();
    }

    @SneakyThrows
    private Path placed(LockedLibrary library) {
        Artifact artifact = library.artifact();
        Path directory = this.workspace().resolve("repository").resolve(artifact.getGroupId().replace('.', '/'))
            .resolve(artifact.getArtifactId()).resolve(artifact.getVersion());
        return Files.createDirectories(directory).resolve(
            "%s-%s.jar".formatted(artifact.getArtifactId(), artifact.getVersion())
        );
    }

    /**
     * Adds a module that inherits everything the project declares.
     *
     * @return the directory of the module
     */
    @SneakyThrows
    Path withModule() {
        Path module = Files.createDirectory(this.project().resolve("module"));
        Files.writeString(
            module.resolve("pom.xml"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <parent><groupId>sample</groupId><artifactId>sample</artifactId><version>1</version></parent>
                  <artifactId>module</artifactId>
                  <packaging>pom</packaging>
                </project>
                """
        );
        Path pom = this.project().resolve("pom.xml");
        Files.writeString(
            pom, Files.readString(pom).replace("<build>", "<modules><module>module</module></modules><build>")
        );
        return module;
    }

    Path project() {
        return this.workspace().resolve("project");
    }

    /**
     * Gives the path of a file of this build in the local repository of the project.
     *
     * @param artifact the artifact the file belongs to
     * @param suffix   the end of the file name
     * @return the path, whose directory exists
     */
    @SneakyThrows
    Path installed(String artifact, String suffix) {
        Path directory = this.workspace().resolve("repository").resolve(GROUP).resolve(artifact).resolve(VERSION);
        return Files.createDirectories(directory).resolve(fileOf(artifact, suffix));
    }

    /**
     * Puts another file in the place of a library of the application.
     *
     * <p>The local repository of the project comes before the one this build filled, so the project reads
     * the file from there.
     *
     * @param artifact the artifact of the library
     */
    @SneakyThrows
    void replaced(String artifact) {
        Files.writeString(this.placed(this.locked(artifact)), "replaced");
    }

    /**
     * Runs the build of the project.
     *
     * @param variables the variables Maven is started with in addition to its own
     * @param arguments the arguments Maven is given in addition to the phase
     * @return the exit code of Maven and everything it wrote
     */
    Outcome verified(Map<String, String> variables, String... arguments) {
        return this.ran(variables, Stream.concat(Stream.of("verify"), Stream.of(arguments)).toArray(String[]::new));
    }

    /**
     * Runs Maven in the project.
     *
     * @param variables the variables Maven is started with in addition to its own
     * @param arguments the goals and options Maven is given
     * @return the exit code of Maven and everything it wrote
     */
    Outcome ran(Map<String, String> variables, String... arguments) {
        return this.ran(
            variables,
            Stream.concat(
                Stream.of(
                    Path.of(System.getProperty("adocent.maven.home"), "bin", "mvn").toString(), "--batch-mode",
                    "--offline", "--global-settings", CHECKOUT.resolve(".mvn").resolve("settings.xml").toString(),
                    "-Dmaven.repo.local=" + this.workspace().resolve("repository"),
                    "-Dmaven.repo.local.tail=" + System.getProperty("adocent.local.repository")
                ), Stream.of(arguments)
            ).toList()
        );
    }

    /*
     * The coverage agent of this process goes into Maven as well, because that is where the plugin runs.
     */
    @SneakyThrows
    private Outcome ran(Map<String, String> variables, List<String> command) {
        Path output = Files.createTempFile(this.workspace(), "output", ".txt");
        ProcessBuilder builder = new ProcessBuilder(command).directory(this.project().toFile())
            .redirectErrorStream(true).redirectOutput(output.toFile());
        builder.environment().putAll(
            Map.of(
                "JAVA_HOME", System.getProperty("java.home"), "MAVEN_ARGS", "", "MAVEN_OPTS",
                "-Xmx4g " + ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                    .filter(argument -> argument.startsWith("-javaagent:")).collect(Collectors.joining(" ")),
                "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1", "GIT_CONFIG_COUNT", "2",
                "GIT_CONFIG_KEY_0", "user.name", "GIT_CONFIG_VALUE_0", "adocent"
            )
        );
        builder.environment().putAll(
            Map.of("GIT_CONFIG_KEY_1", "user.email", "GIT_CONFIG_VALUE_1", "adocent@example.invalid")
        );
        builder.environment().putAll(variables);
        int code = builder.start().waitFor();
        return new Outcome(code, Files.readString(output));
    }

    private static String fileOf(String artifact, String suffix) {
        return artifact + "-" + VERSION + suffix;
    }

    /**
     * How a process ended.
     *
     * @param code   the exit code
     * @param output everything it wrote
     */
    record Outcome(int code, String output) {
    }
}
