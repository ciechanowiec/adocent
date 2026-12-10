package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The archive of a converted document, as the parts it consists of in the order it lists them.
 *
 * <p>Every part is dated at one fixed moment, so writing the same document twice writes the same
 * bytes. The archive is written beside its target under a name of its own and moved into the place of
 * the target in one step once it is complete, so a target is never left half written, and a writing
 * that fails leaves nothing of itself behind.
 *
 * @param parts the bytes of every part, under its name, in order
 */
record WordArchive(SequencedMap<String, byte[]> parts) {

    private static final LocalDateTime MOMENT = LocalDateTime.of(1980, 1, 1, 0, 0);

    /**
     * Copies the parts so that the archive holds what it was given and nothing reaches them after.
     */
    WordArchive {
        parts = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(parts));
    }

    /**
     * Writes the archive into the place of its target.
     *
     * @param target the file to write
     * @throws FailedRunException when the archive cannot be written
     */
    void writtenTo(Path target) {
        Path absolute = target.toAbsolutePath();
        Path staged = staged(absolute);
        try {
            this.written(staged);
            Files.move(staged, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new FailedRunException("The DOCX %s cannot be written".formatted(target), exception);
        } finally {
            discarded(staged);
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

    private static Path staged(Path target) {
        try {
            return Files.createTempFile(target.getParent(), "." + target.getFileName(), ".part");
        } catch (IOException exception) {
            throw new FailedRunException("The DOCX %s cannot be staged".formatted(target), exception);
        }
    }

    /*
     * A staged archive that was moved into place is gone already. One that was not is removed, and
     * a removal that cannot finish leaves the staged file where it lies rather than raising a second
     * failure over the one already on its way out.
     */
    private static void discarded(Path staged) {
        try {
            Files.deleteIfExists(staged);
        } catch (IOException _) {
            // The staged archive is no output of the conversion, and the target is untouched.
        }
    }
}
