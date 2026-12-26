package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.experimental.UtilityClass;

/**
 * The host names a run can look up, which are none but the name of the loopback interface.
 *
 * <p>A run reaches no network, and looking a name up already reaches it, because the resolver of the
 * operating system answers a name it does not know by asking a name server. Nothing adocent does
 * looks a name up, but the libraries it carries do: the Ruby runtime of the AsciiDoc parser names a
 * directory of its own after the identifier of the virtual machine, which Java builds by looking up
 * the name of the machine, and that name then leaves the machine as a question.
 *
 * <p>Java answers every lookup from a hosts file in place of the resolver of the operating system
 * when the property {@value #PROPERTY} names one, and it reads the property once, when it first
 * prepares to look a name up. The process therefore names a hosts file that lists no host before
 * anything else happens. Every name is then unknown at once, without a question to anyone, except
 * {@code localhost}, which Java answers with the loopback addresses without looking anything up, and
 * the identifier of the virtual machine names {@code localhost} in place of the machine.
 *
 * <p>The file is written among the temporary files of the process and removed when the process ends.
 * Where it cannot be written, the property names a file that is not there, which Java reads as a hosts
 * file it cannot open and answers every lookup against as unknown in the same way.
 */
@UtilityClass
public final class ResolvableNames {

    /**
     * The system property that names the hosts file Java looks names up in.
     */
    public static final String PROPERTY = "jdk.net.hosts.file";

    private static final String PREFIX = "adocent-hosts-";

    private static final String SUFFIX = ".txt";

    private static final String UNWRITTEN = PREFIX + "unwritten" + SUFFIX;

    /**
     * Confines the lookups of the process to {@code localhost}, writing the hosts file among the
     * temporary files of the process.
     *
     * <p>Only the first call in a process takes effect, and only when it comes before anything looks
     * a name up, so the entry point of the process makes it before anything else.
     */
    public static void confined() {
        confined(Path.of(System.getProperty("java.io.tmpdir")));
    }

    /**
     * Confines the lookups of the process to {@code localhost}, writing the hosts file into a
     * directory.
     *
     * @param directory the directory the hosts file is written into
     */
    static void confined(Path directory) {
        System.setProperty(PROPERTY, hosts(directory).toString());
    }

    private static Path hosts(Path directory) {
        try {
            Path hosts = Files.createTempFile(directory, PREFIX, SUFFIX);
            hosts.toFile().deleteOnExit();
            return hosts;
        } catch (IOException _) {
            return directory.resolve(UNWRITTEN);
        }
    }
}
