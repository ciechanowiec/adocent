package eu.ciechanowiec.adocent.standalone;

import eu.ciechanowiec.adocent.cli.Outcome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;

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

    private static final String LINKER_CONFIGURATION = "/etc/ld.so.conf";

    private static final String HOSTS_FILE = "adocent-hosts-";

    private static final Pattern CONTROL_GROUPS = Pattern.compile(
        "/proc/cgroups|/proc/self/(?:cgroup|mountinfo)|/sys/fs/cgroup/.+"
    );

    /*
     * The directory the build unpacks the libraries the archive carries whole into, beside the archive,
     * where the installer unpacks them too.
     */
    private static final Path LIBRARIES = TracedRun.ARCHIVE.resolveSibling("adocent-lib");

    Traced {
        read = List.copyOf(read);
    }

    @Override
    public List<Path> read() {
        return List.copyOf(this.read);
    }

    /**
     * Lists what the run read in the home directory it was given.
     *
     * @return the files, none for a run that read nothing of its account
     */
    List<Path> readInHome() {
        return this.read().stream().filter(path -> under(path, this.home())).toList();
    }

    /**
     * Lists what the run read outside the project, the archive and the libraries beside it, Java and its
     * temporary directory.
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
        List<Path> roots = List.of(
            this.project(), TracedRun.ARCHIVE, LIBRARIES, Path.of(System.getProperty("java.home")),
            processTemporary()
        );
        return device(path) || linking(path) || limiting(path) || roots.stream().anyMatch(root -> under(path, root));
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
     * On Linux Java asks the control groups of the kernel how much memory and how many processors its
     * container grants the process. The kernel answers through these files, which hold nothing of anyone's.
     */
    private static boolean limiting(Path path) {
        return CONTROL_GROUPS.matcher(path.toString()).matches();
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
}
