package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The property is one the whole test process shares, so each test puts back what it found. Java has
 * fixed where this process looks names up long before a test runs, so setting the property here
 * changes nothing about the lookups of the tests themselves. What the process of a run does with it is
 * proven by the archive test that lints offline.
 */
class ResolvableNamesTest {

    @Test
    @SneakyThrows
    void namesAHostsFileThatListsNoHost(@TempDir Path directory) {
        Optional<String> found = Optional.ofNullable(System.getProperty(ResolvableNames.PROPERTY));
        try {
            ResolvableNames.confined(directory);
            Path hosts = Path.of(System.getProperty(ResolvableNames.PROPERTY));
            assertEquals(directory, hosts.getParent());
            assertEquals(0, Files.size(hosts));
        } finally {
            restored(found);
        }
    }

    @Test
    void namesAFileThatIsNotThereWhereNoneCanBeWritten(@TempDir Path directory) {
        Optional<String> found = Optional.ofNullable(System.getProperty(ResolvableNames.PROPERTY));
        Path missing = directory.resolve("missing");
        try {
            ResolvableNames.confined(missing);
            Path hosts = Path.of(System.getProperty(ResolvableNames.PROPERTY));
            assertTrue(hosts.startsWith(missing));
            assertFalse(Files.exists(hosts));
        } finally {
            restored(found);
        }
    }

    @Test
    @SneakyThrows
    void writesTheHostsFileAmongTheTemporaryFilesOfTheProcess() {
        Optional<String> found = Optional.ofNullable(System.getProperty(ResolvableNames.PROPERTY));
        try {
            ResolvableNames.confined();
            Path hosts = Path.of(System.getProperty(ResolvableNames.PROPERTY)).toRealPath();
            assertTrue(hosts.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toRealPath()), hosts.toString());
        } finally {
            restored(found);
        }
    }

    private static void restored(Optional<String> found) {
        found.ifPresentOrElse(
            value -> System.setProperty(ResolvableNames.PROPERTY, value),
            () -> System.clearProperty(ResolvableNames.PROPERTY)
        );
    }
}
