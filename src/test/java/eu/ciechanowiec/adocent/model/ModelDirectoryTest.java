package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The directory hands out a model that matches its digest and stops the run over a model that is
 * missing, altered, or unreadable, or over a run that names no directory at all.
 */
class ModelDirectoryTest {

    private static final String MODEL = "model.bin";

    private static final String CONTENT = "abc";

    private static final int TWICE = 2;

    private static final String CONTENT_DIGEST = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private static final String MISSING = "is missing";

    private static final String ALTERED = "does not match the digest";

    private static final String UNOPENED = "could not be opened";

    private static final Set<PosixFilePermission> NONE = EnumSet.noneOf(PosixFilePermission.class);

    private static final Set<PosixFilePermission> OWNER_READABLE = EnumSet.of(
        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE
    );

    @Test
    void readsTheDirectoryTheRunWasStartedWith() {
        assertEquals(Path.of(System.getProperty(ModelDirectory.PROPERTY)), ModelDirectory.installed().directory());
    }

    @Test
    void stopsTheRunWhenNoDirectoryIsNamed() {
        String named = System.getProperty(ModelDirectory.PROPERTY);
        System.clearProperty(ModelDirectory.PROPERTY);
        try {
            FailedRunException stopped = assertThrows(FailedRunException.class, ModelDirectory::installed);
            assertTrue(String.valueOf(stopped.getMessage()).contains(ModelDirectory.PROPERTY));
        } finally {
            System.setProperty(ModelDirectory.PROPERTY, named);
        }
    }

    @Test
    @SneakyThrows
    void handsOutAModelMatchingItsDigest(@TempDir Path directory) {
        Path written = Files.writeString(directory.resolve(MODEL), CONTENT);
        ModelDirectory models = new ModelDirectory(directory);
        assertEquals(written, models.verified(MODEL, CONTENT_DIGEST));
        assertArrayEquals(CONTENT.getBytes(StandardCharsets.UTF_8), models.bytes(MODEL, CONTENT_DIGEST));
    }

    @Test
    void stopsTheRunOverAMissingModel(@TempDir Path directory) {
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> new ModelDirectory(directory).verified(MODEL, CONTENT_DIGEST)
        );
        assertTrue(String.valueOf(stopped.getMessage()).contains(MISSING));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAnAlteredModel(@TempDir Path directory) {
        Files.writeString(directory.resolve(MODEL), CONTENT.repeat(TWICE));
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> new ModelDirectory(directory).verified(MODEL, CONTENT_DIGEST)
        );
        assertTrue(String.valueOf(stopped.getMessage()).contains(ALTERED));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAModelItCannotRead(@TempDir Path directory) {
        Path model = Files.writeString(directory.resolve(MODEL), CONTENT);
        Files.setPosixFilePermissions(model, NONE);
        try {
            FailedRunException stopped = assertThrows(
                FailedRunException.class, () -> new ModelDirectory(directory).verified(MODEL, CONTENT_DIGEST)
            );
            assertTrue(String.valueOf(stopped.getMessage()).contains(UNOPENED));
        } finally {
            Files.setPosixFilePermissions(model, OWNER_READABLE);
        }
    }
}
