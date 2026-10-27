package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

/**
 * The bytes, or absence, of one file before synchronization changes it.
 *
 * <p>The captured bytes remain private. Restoration skips an unchanged file, including the target
 * whose failed write triggered rollback, so that failure cannot obstruct restoration of earlier files.
 */
final class OriginalFile {

    private final SafePath file;

    private final Optional<byte[]> content;

    OriginalFile(SafePath file) {
        this.file = file;
        this.content = Files.exists(file.value()) ? Optional.of(read(file.value())) : Optional.empty();
    }

    void restored(ProjectRepository repository) {
        SafePath target = repository.required(this.file.value());
        this.content.ifPresentOrElse(original -> restored(repository, target, original), () -> removed(target));
    }

    private static void restored(ProjectRepository repository, SafePath target, byte[] original) {
        if (!Files.isRegularFile(target.value()) || !Arrays.equals(original, read(target.value()))) {
            new StagedWrite(repository, target).written(original, target.value().toString());
        }
    }

    static void removed(SafePath file) {
        try {
            Files.deleteIfExists(file.value());
        } catch (IOException exception) {
            throw new UncheckedIOException("Removing %s failed".formatted(file.value()), exception);
        }
    }

    private static byte[] read(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(file), exception);
        }
    }
}
