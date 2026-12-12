package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.FailureReason;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The archive of a converted document, as the parts it consists of in the order it lists them.
 *
 * <p>Every part is dated at one fixed moment, so writing the same document twice writes the same
 * bytes. The archive is written beside its target under a name of its own and moved into the place of
 * the target in one step once it is complete, so a target is never left half written, and a writing
 * that fails leaves nothing of itself behind. The staged archive is created the way any other output
 * file is, so the archive ends with the permissions every new file of its directory is given, as an
 * HTML page or a PDF written beside it does. A staged archive that cannot be removed after a failure
 * is reported together with that failure.
 *
 * @param parts the bytes of every part, under its name, in order
 */
public record WordArchive(Map<String, byte[]> parts) {

    private static final LocalDateTime MOMENT = LocalDateTime.of(1980, 1, 1, 0, 0);

    /**
     * Copies the parts so that the archive holds what it was given and nothing reaches them after.
     */
    public WordArchive {
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
    }

    /**
     * Writes the archive into the place of its target.
     *
     * @param target the file to write
     * @throws FailedRunException when the archive cannot be written
     */
    public void writtenTo(Path target) {
        Path absolute = target.toAbsolutePath();
        Path staged = staged(absolute);
        try {
            this.written(staged);
            Files.move(staged, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw discarded(
                staged,
                new FailedRunException(
                    "The DOCX %s cannot be written: %s".formatted(target, FailureReason.of(exception)), exception
                )
            );
        } catch (IllegalArgumentException exception) {
            throw discarded(
                staged,
                new FailedRunException(
                    "The DOCX %s cannot be written: %s".formatted(target, exception.getMessage()), exception
                )
            );
        }
    }

    private void written(Path staged) throws IOException {
        try (ZipOutputStream archive = new ZipOutputStream(Files.newOutputStream(staged))) {
            for (Map.Entry<String, byte[]> part : this.parts().entrySet()) {
                written(archive, part);
            }
        }
    }

    private static void written(ZipOutputStream archive, Map.Entry<String, byte[]> part) throws IOException {
        ZipEntry entry = new ZipEntry(part.getKey());
        entry.setTimeLocal(MOMENT);
        archive.putNextEntry(entry);
        archive.write(part.getValue());
        archive.closeEntry();
    }

    /*
     * Creates the staged archive under a name no other file takes, failing rather than writing
     * through anything that already stands there.
     */
    private static Path staged(Path target) {
        Path staged = target.resolveSibling(".%s.%s.part".formatted(target.getFileName(), UUID.randomUUID()));
        try {
            return Files.createFile(staged);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The DOCX %s cannot be staged: %s".formatted(target, FailureReason.of(exception)), exception
            );
        }
    }

    /*
     * A staged archive that was not moved into place is removed, and a removal that cannot finish is
     * attached to the failure already on its way out rather than raised over it.
     */
    private static FailedRunException discarded(Path staged, FailedRunException failure) {
        try {
            Files.deleteIfExists(staged);
        } catch (IOException exception) {
            failure.addSuppressed(exception);
        }
        return failure;
    }
}
