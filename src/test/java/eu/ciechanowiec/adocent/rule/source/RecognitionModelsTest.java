package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.model.ModelDirectory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The models the run was started with are opened and list their characters, and a run that names
 * no directory, or a directory that lacks a model or holds an altered one, stops instead of
 * reaching other verdicts.
 */
class RecognitionModelsTest {

    private static final String DETECTOR = "PP-OCRv6_det_small.onnx";

    private static final String READER = "PP-OCRv6_rec_small.onnx";

    private static final int CHARACTERS = 18_708;

    private static final int FIRST = 0;

    private static final String MISSING = "is missing";

    private static final String ALTERED = "does not match the digest";

    private static final String UNOPENED = "could not be opened";

    private static final Set<PosixFilePermission> NONE = EnumSet.noneOf(PosixFilePermission.class);

    private static final Set<PosixFilePermission> OWNER_READABLE = EnumSet.of(
        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE
    );

    @Test
    void listsTheCharactersOfTheInstalledReader() {
        assertEquals(CHARACTERS, RecognitionModels.installed().characters().size());
    }

    @Test
    void stopsTheRunWhenNoDirectoryIsNamed() {
        String named = System.getProperty(ModelDirectory.PROPERTY);
        System.clearProperty(ModelDirectory.PROPERTY);
        try {
            FailedRunException stopped = assertThrows(FailedRunException.class, RecognitionModels::installed);
            assertTrue(String.valueOf(stopped.getMessage()).contains(ModelDirectory.PROPERTY));
        } finally {
            System.setProperty(ModelDirectory.PROPERTY, named);
        }
    }

    @Test
    void stopsTheRunOverAMissingModel(@TempDir Path directory) {
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> RecognitionModels.at(directory));
        assertTrue(String.valueOf(stopped.getMessage()).contains(MISSING));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAnAlteredModel(@TempDir Path directory) {
        Path installed = Path.of(System.getProperty(ModelDirectory.PROPERTY));
        byte[] altered = Files.readAllBytes(installed.resolve(DETECTOR));
        altered[FIRST] = (byte) ~altered[FIRST];
        Files.write(directory.resolve(DETECTOR), altered);
        Files.copy(installed.resolve(READER), directory.resolve(READER));
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> RecognitionModels.at(directory));
        assertTrue(String.valueOf(stopped.getMessage()).contains(ALTERED));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOverAModelItCannotRead(@TempDir Path directory) {
        Path installed = Path.of(System.getProperty(ModelDirectory.PROPERTY));
        Path detector = Files.copy(installed.resolve(DETECTOR), directory.resolve(DETECTOR));
        Files.copy(installed.resolve(READER), directory.resolve(READER));
        Files.setPosixFilePermissions(detector, NONE);
        try {
            FailedRunException stopped = assertThrows(FailedRunException.class, () -> RecognitionModels.at(directory));
            assertTrue(String.valueOf(stopped.getMessage()).contains(UNOPENED));
        } finally {
            Files.setPosixFilePermissions(detector, OWNER_READABLE);
        }
    }
}
