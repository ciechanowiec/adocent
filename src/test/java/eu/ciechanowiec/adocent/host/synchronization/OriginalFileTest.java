package eu.ciechanowiec.adocent.host.synchronization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OriginalFileTest {

    @Test
    @SneakyThrows
    void reportsAnOriginalThatCannotBeReadBeforeSynchronization(@TempDir Path root) {
        SafePath target = new ProjectRepository(root).required(root.resolve("original.txt"));
        Files.createDirectory(target.value());
        UncheckedIOException failure = assertThrows(UncheckedIOException.class, () -> new OriginalFile(target));
        assertTrue(String.valueOf(failure.getMessage()).contains(target.value().toString()));
        assertTrue(Files.isDirectory(target.value()));
    }

    @Test
    @SneakyThrows
    void refusesToRecursivelyRemoveAnUnexpectedDirectory(@TempDir Path root) {
        SafePath target = new ProjectRepository(root).required(root.resolve("excluded.adoc"));
        Files.createDirectory(target.value());
        Path retained = target.value().resolve("retained.txt");
        Files.writeString(retained, "retained\n");
        UncheckedIOException failure = assertThrows(UncheckedIOException.class, () -> OriginalFile.removed(target));
        assertTrue(String.valueOf(failure.getMessage()).contains(target.value().toString()));
        assertEquals("retained\n", Files.readString(retained));
    }
}
