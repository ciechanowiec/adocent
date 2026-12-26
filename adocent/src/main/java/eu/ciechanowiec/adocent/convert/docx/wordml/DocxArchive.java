package eu.ciechanowiec.adocent.convert.docx.wordml;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * The parts one DOCX is made of, held as the bytes of each.
 *
 * <p>The whole archive is read into memory rather than unpacked into a directory, because a DOCX of a
 * document is small, nothing outside adocent reads the parts, and an archive that is never unpacked
 * cannot have anything left behind of it. The parts keep the order the directory of the archive lists
 * them in, which is the order every other reader of a DOCX takes them in and need not be the order
 * they were physically written in.
 *
 * @param parts the bytes of every part, keyed by the name the archive gives it
 */
public record DocxArchive(Map<String, byte[]> parts) {

    /**
     * Copies the parts so that the archive holds what it was given and nothing reaches them after.
     */
    public DocxArchive {
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
    }

    @Override
    public Map<String, byte[]> parts() {
        return new LinkedHashMap<>(this.parts);
    }

    /**
     * Reads every part of one DOCX.
     *
     * @param archive the file to read
     * @return the parts of it
     */
    public static DocxArchive read(Path archive) {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipFile opened = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(opened.entries())) {
                parts.put(entry.getName(), bytes(opened, entry));
            }
        } catch (ZipException exception) {
            throw new FailedRunException(
                "The file %s is not a readable DOCX archive".formatted(archive), exception
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(
                "Reading the DOCX archive %s failed".formatted(archive), exception
            );
        }
        return new DocxArchive(parts);
    }

    /*
     * One part of an archive that is already open, read out whole.
     */
    private static byte[] bytes(ZipFile opened, ZipEntry entry) throws IOException {
        try (InputStream stream = opened.getInputStream(entry)) {
            return stream.readAllBytes();
        }
    }

    /**
     * Writes every part back out as one DOCX.
     *
     * @param archive the file to write
     */
    public void writtenTo(Path archive) {
        try (ZipOutputStream stream = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (Map.Entry<String, byte[]> part : this.parts().entrySet()) {
                written(stream, part);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(
                "Writing the DOCX archive %s failed".formatted(archive), exception
            );
        }
    }

    /*
     * One part written into an archive that is already open, filed under the name it is read back by.
     */
    private static void written(ZipOutputStream stream, Map.Entry<String, byte[]> part) throws IOException {
        stream.putNextEntry(new ZipEntry(part.getKey()));
        stream.write(part.getValue());
        stream.closeEntry();
    }

    /**
     * Tells whether the archive carries one part.
     *
     * @param name the name of the part
     * @return whether the archive carries it
     */
    public boolean carries(String name) {
        return this.parts.containsKey(name);
    }

    /**
     * Reads one part as the text it is.
     *
     * @param name the name of the part
     * @return the text of it, or nothing at all when the archive does not carry it
     */
    public String text(String name) {
        return new String(this.parts.getOrDefault(name, new byte[0]), StandardCharsets.UTF_8);
    }

    /**
     * Puts one part back, in the place the part it replaces held.
     *
     * @param name the name of the part
     * @param text the text to write it as
     * @return the archive carrying the replacement
     */
    public DocxArchive with(String name, String text) {
        Map<String, byte[]> written = this.parts();
        written.put(name, text.getBytes(StandardCharsets.UTF_8));
        return new DocxArchive(written);
    }
}
