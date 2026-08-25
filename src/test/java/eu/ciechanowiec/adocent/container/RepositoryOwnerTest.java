package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * A host named Linux is what selects the mapping, and the numeric identity behind it is read through
 * the same file attributes on every operating system that has them. That is what lets the Linux
 * behavior be exercised wherever these tests run.
 */
class RepositoryOwnerTest {

    private static final HostSystem LINUX = new HostSystem("Linux");

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    private static final int USER = 1000;

    private static final int GROUP = 20;

    @Test
    @SneakyThrows
    void readsTheNumericIdentityOwningTheRepositoryRootOnLinux(@TempDir Path root) {
        RepositoryOwner expected = new RepositoryOwner(
            ((Number) Files.getAttribute(root, "unix:uid")).intValue(),
            ((Number) Files.getAttribute(root, "unix:gid")).intValue()
        );
        assertEquals(Optional.of(expected), RepositoryOwner.of(LINUX, new SafePath(root)));
    }

    @Test
    void mapsNoIdentityOnAHostWhereDockerTranslatesOwnershipItself(@TempDir Path root) {
        assertEquals(Optional.empty(), RepositoryOwner.of(MAC_OS, new SafePath(root)));
    }

    @Test
    void reportsAnUnreadableIdentityRatherThanGuessingOne(@TempDir Path root) {
        SafePath absent = new SafePath(root.resolve("gone"));
        assertThrows(FailedRunException.class, () -> RepositoryOwner.of(LINUX, absent));
    }

    @Test
    void namesTheUnreadableRootInTheDiagnostic(@TempDir Path root) {
        SafePath absent = new SafePath(root.resolve("gone"));
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> RepositoryOwner.of(LINUX, absent)
        );
        assertEquals(
            "The numeric owner of the project repository root %s cannot be read"
                .formatted(absent.value()),
            failure.getMessage()
        );
    }

    @Test
    void writesTheIdentityTheWayTheContainerRunOptionSpellsIt() {
        assertEquals("1000:20", new RepositoryOwner(USER, GROUP).option());
    }
}
