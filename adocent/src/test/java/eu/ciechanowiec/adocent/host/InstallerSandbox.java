package eu.ciechanowiec.adocent.host;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/*
 * An account of its own for one installer run, and the real shell that run happens in.
 *
 * The installer is source code of this repository that checks and writes, so it is exercised as the
 * reader exercises it: the shell of this machine reads install.sh itself, over a home directory that
 * exists for one test and a PATH that holds nothing this test did not put there. Standing in for the
 * host toolchain is a directory of forwarders to the real utilities the installer calls, beside
 * whichever recorded programs a test adds, so that what the installer finds is a genuine PATH lookup
 * rather than an arrangement it was told about. Regular files keep JUnit cleanup from reporting every
 * link to a system utility as a link whose target lies outside the temporary directory.
 */
record InstallerSandbox(Path root, String shell, Map<String, String> terminal) {

    private static final String SHELL = "/bin/sh";

    /*
     * The shell a run is told this account uses. The installer reads it to pick the startup file it
     * writes its completion block to, and a run left without it would be answered by whatever shell
     * the machine running these tests happens to log its own account in with.
     */
    private static final String ACCOUNT_SHELL = "SHELL";

    private static final Path INSTALLER = Checkout.resolved("install.sh");

    private static final List<String> UTILITIES = List.of(
        "cat", "chmod", "cp", "cut", "date", "grep", "head", "mkdir", "mktemp", "mv", "rm", "sed", "sleep", "tail",
        "unzip", "wc"
    );

    /*
     * The tools a digest is read with, of which a host carries one or both: Linux distributions carry
     * the first and macOS carries the second. Whichever this machine has is given to the run, so the
     * digest a run checks its download against is computed by the tool a reader's own install would
     * compute it with rather than by something written for the test.
     */
    private static final List<String> DIGESTERS = List.of("sha256sum", "shasum");

    /*
     * The directories this system keeps its standard utilities in, which POSIX has getconf report.
     * The utilities are taken from there rather than from the PATH the tests run with, because a
     * program earlier on that PATH can stand in for a utility and hand each call on to the next one
     * on PATH. Behind a forwarder, in a run whose PATH holds the forwarders alone, that next one is
     * the forwarder again, and the call goes round between the two until the test times out.
     */
    private static final List<String> STANDARD_PATH = standardPath();

    InstallerSandbox {
        terminal = Map.copyOf(terminal);
    }

    /**
     * Lays out an account with an empty toolchain and nothing installed in it.
     *
     * @param root the directory this run may write in, and nothing outside it
     * @return the account the installer will be pointed at
     */
    static InstallerSandbox in(Path root) {
        return in(root, SHELL, Map.of());
    }

    /**
     * Lays out an account whose reader logs in with the given shell, at a terminal described as given.
     *
     * <p>The installer reads the shell to pick the startup file it writes its completion block to,
     * so an account that names one is how the reading of a particular shell is put in front of it.
     * A run of a test reaches no terminal, so its streams are plain unless the environment states
     * otherwise, and the variables are how a run is told what the reader's terminal accepts.
     *
     * @param root     the directory this run may write in, and nothing outside it
     * @param shell    the shell this account logs in with
     * @param terminal the variables that describe the reader's terminal, such as NO_COLOR
     * @return the account the installer will be pointed at
     */
    @SneakyThrows
    static InstallerSandbox in(Path root, String shell, Map<String, String> terminal) {
        InstallerSandbox sandbox = new InstallerSandbox(root, shell, terminal);
        Files.createDirectories(sandbox.home());
        Files.createDirectories(sandbox.tools());
        Files.createDirectories(sandbox.temporary());
        Files.createDirectories(sandbox.elsewhere());
        UTILITIES.forEach(sandbox::forward);
        /*
         * The run is given every digest tool this machine carries, and no account is laid out at all
         * when it carries neither, because a run that found none would be refused by the installer for
         * a reason no test of the installer is about.
         */
        List<String> digesters = DIGESTERS.stream().filter(name -> found(name).isPresent()).toList();
        if (digesters.isEmpty()) {
            throw new FailedRunException("This machine has no sha256sum and no shasum for the installer");
        }
        digesters.forEach(sandbox::forward);
        return sandbox;
    }

    @Override
    public Map<String, String> terminal() {
        return Map.copyOf(this.terminal);
    }

    Path home() {
        return this.root().resolve("home");
    }

    /**
     * The one directory on the PATH of a run, holding the host toolchain that run is given.
     *
     * @return the directory recorded programs are written into
     */
    Path tools() {
        return this.root().resolve("tools");
    }

    /**
     * Gives the directory the installer is told to keep its temporary files in.
     *
     * @return the temporary directory of the run
     */
    Path temporary() {
        return this.root().resolve("temporary");
    }

    /**
     * A directory that is no checkout of the adocent source repository.
     *
     * @return the directory a run installing from a GitHub Release stands in
     */
    Path elsewhere() {
        return this.root().resolve("elsewhere");
    }

    Path binDirectory() {
        return this.home().resolve(".local").resolve("bin");
    }

    Path jar() {
        return this.binDirectory().resolve("adocent.jar");
    }

    Path launcher() {
        return this.binDirectory().resolve("adocent");
    }

    /**
     * Lays out a checkout of the adocent source repository that has built nothing yet.
     *
     * @return the directory a run installing from source stands in
     */
    @SneakyThrows
    Path sourceRepository() {
        Path repository = Files.createDirectories(this.root().resolve("source"));
        Files.writeString(
            repository.resolve("pom.xml"), "<project><artifactId>adocent-reactor</artifactId></project>\n"
        );
        Files.writeString(repository.resolve("install.sh"), "#!/bin/sh\n");
        return repository;
    }

    /**
     * Gives a checkout of the adocent source repository that has already built the given JAR.
     *
     * @param jar the label of the JAR this checkout has already built
     * @return the directory the reader stands in
     */
    @SneakyThrows
    Path sourceRepositoryHolding(String jar) {
        Path repository = this.sourceRepository();
        Path built = Files.createDirectories(repository.resolve("adocent-standalone/target")).resolve("adocent.jar");
        Files.write(built, LabelledJar.carrying(jar));
        return repository;
    }

    /**
     * Runs the installer from the given directory, with the target directory missing from PATH.
     *
     * @param workingDirectory the directory the reader stands in
     * @return what that run left on its streams and in its exit code
     */
    InstallerOutcome install(Path workingDirectory) {
        return this.installed(workingDirectory, this.tools().toString());
    }

    /**
     * Runs the installer from the given directory, with the target directory already on PATH.
     *
     * @param workingDirectory the directory the reader stands in
     * @return what that run left on its streams and in its exit code
     */
    InstallerOutcome installWithTargetOnPath(Path workingDirectory) {
        return this.installed(workingDirectory, this.tools() + File.pathSeparator + this.binDirectory());
    }

    /**
     * Runs the installed launcher, the way the reader runs it once it is on PATH.
     *
     * @param arguments what is asked of adocent
     * @param input     what the run is given on standard input
     * @return what that run left on its streams and in its exit code
     */
    @SneakyThrows
    InstallerOutcome launch(List<String> arguments, String input) {
        Path given = Files.writeString(Files.createTempFile(this.root(), "input", ".txt"), input);
        ProcessBuilder builder = new ProcessBuilder(
            Stream.concat(Stream.of(this.launcher().toString()), arguments.stream()).toList()
        );
        builder.directory(this.root().toFile());
        return this.ran(builder, this.tools().toString(), given);
    }

    @SneakyThrows
    private InstallerOutcome installed(Path workingDirectory, String path) {
        ProcessBuilder builder = new ProcessBuilder(SHELL, INSTALLER.toString());
        builder.directory(workingDirectory.toFile());
        return this.ran(builder, path, Files.createTempFile(this.root(), "input", ".txt"));
    }

    @SneakyThrows
    private InstallerOutcome ran(ProcessBuilder builder, String path, Path input) {
        Path output = Files.createTempFile(this.root(), "output", ".txt");
        Path diagnostics = Files.createTempFile(this.root(), "diagnostics", ".txt");
        builder.redirectInput(input.toFile());
        builder.redirectOutput(output.toFile());
        builder.redirectError(diagnostics.toFile());
        Map<String, String> environment = builder.environment();
        environment.clear();
        environment.put("HOME", this.home().toString());
        environment.put("PATH", path);
        environment.put("TMPDIR", this.temporary().toString());
        environment.put(ACCOUNT_SHELL, this.shell());
        environment.putAll(this.terminal());
        int code = builder.start().waitFor();
        return new InstallerOutcome(code, Files.readString(output), Files.readString(diagnostics));
    }

    @SneakyThrows
    private void forward(String utility) {
        Path source = found(utility).orElseThrow(
            () -> new FailedRunException("This machine has no %s for the installer".formatted(utility))
        );
        Path forwarder = Files.writeString(
            this.tools().resolve(utility),
            "#!/bin/sh%nexec '%s' \"$@\"%n".formatted(source.toString().replace("'", "'\"'\"'"))
        );
        if (!forwarder.toFile().setExecutable(true)) {
            throw new FailedRunException("The %s test forwarder is not executable".formatted(utility));
        }
    }

    private static Optional<Path> found(String utility) {
        return STANDARD_PATH.stream().map(entry -> Path.of(entry).resolve(utility)).filter(Files::isExecutable)
            .findFirst();
    }

    @SneakyThrows
    private static List<String> standardPath() {
        Process getconf = new ProcessBuilder("getconf", "PATH").redirectErrorStream(true).start();
        String reported = new String(getconf.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        if (getconf.waitFor() != 0 || reported.isEmpty()) {
            throw new FailedRunException("This machine reports no standard PATH for the installer: " + reported);
        }
        return Stream.of(reported.split(File.pathSeparator)).filter(entry -> !entry.isBlank()).toList();
    }
}
