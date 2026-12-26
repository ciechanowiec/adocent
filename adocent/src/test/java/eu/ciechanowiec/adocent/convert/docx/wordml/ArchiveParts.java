package eu.ciechanowiec.adocent.convert.docx.wordml;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/*
 * The parts of one DOCX, read straight out of the archive rather than through anything adocent owns.
 *
 * A test that compared two archives with the reader the formatting itself uses could not tell a
 * faithful formatting from a reader that misreads both sides the same way. This reads the archive
 * with the library instead, so what it compares is what a word processor opening the file would see.
 */
public record ArchiveParts(Path archive) {

    /**
     * Names the parts this archive and another one hold different bytes for.
     *
     * @param other the archive to compare this one against
     * @return the names of the differing parts in alphabetical order, empty when the two agree
     */
    public List<String> differingFrom(ArchiveParts other) {
        Map<String, byte[]> theirs = other.all();
        return this.all()
            .entrySet()
            .stream()
            .filter(part -> !Arrays.equals(part.getValue(), theirs.getOrDefault(part.getKey(), new byte[0])))
            .map(Map.Entry::getKey)
            .sorted()
            .toList();
    }

    /**
     * Gives every part of the archive.
     *
     * @return the bytes of each part, under the name the archive files it under
     */
    public Map<String, byte[]> all() {
        try (ZipFile opened = new ZipFile(this.archive().toFile())) {
            return opened.stream()
                .collect(Collectors.toUnmodifiableMap(ZipEntry::getName, entry -> read(opened, entry)));
        } catch (ZipException exception) {
            throw new UncheckedIOException("Not a readable archive: " + this.archive(), exception);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static byte[] read(ZipFile opened, ZipEntry entry) {
        try (InputStream stream = opened.getInputStream(entry)) {
            return stream.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
