package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * A scratch page is read back and taken away, and a scratch path that cannot be taken away leaves
 * the rendering failure for the caller.
 */
class ScratchPageTest {

    private static final String PAGE = "<p>Page.</p>";

    @Test
    void readsThePageBackAndRemovesItsScratchFile() {
        List<Path> scratches = new ArrayList<>();
        String page = ScratchPage.written(target -> write(scratches, target));
        assertEquals(PAGE, page);
        assertFalse(Files.exists(scratches.getFirst()));
    }

    @Test
    @SneakyThrows
    void reportsTheReadingFailureWhenTheScratchPathCannotBeRemoved() {
        List<Path> scratches = new ArrayList<>();
        Rendering occupying = target -> occupy(scratches, target);
        try {
            assertThrows(IOException.class, () -> ScratchPage.written(occupying));
            assertTrue(Files.isDirectory(scratches.getFirst()));
        } finally {
            Files.deleteIfExists(scratches.getFirst().resolve("child"));
            Files.deleteIfExists(scratches.getFirst());
        }
    }

    @SneakyThrows
    private static void write(List<Path> scratches, Path target) {
        scratches.add(target);
        Files.writeString(target, PAGE);
    }

    /*
     * A directory with a child in place of the scratch file can be neither read as a page nor deleted.
     */
    @SneakyThrows
    private static void occupy(List<Path> scratches, Path target) {
        scratches.add(target);
        Files.delete(target);
        Files.createDirectory(target);
        Files.writeString(target.resolve("child"), PAGE);
    }
}
