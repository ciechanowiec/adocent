package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.FailureReason;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlTree;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import org.w3c.dom.Element;

/**
 * The parts of a reference document, held as the bytes of each, in the order its archive lists them.
 *
 * <p>A reference document supplies the styles, settings and page layout a document is written with,
 * and the parts carried over into it unchanged. The reference document adocent carries supplies
 * whatever a reference document of a project leaves out.
 *
 * @param parts the bytes of every part, under its name, without the directories of the archive
 */
public record ReferencePackage(Map<String, byte[]> parts) {

    private static final String BUNDLED = "/embedded/conversion/reference.docx";

    /**
     * Copies the parts so that the package holds what it was given and nothing reaches them after.
     */
    public ReferencePackage {
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
    }

    /**
     * Reads the reference document of a conversion.
     *
     * <p>The parts are found through the directory at the end of the archive, which every reader of a
     * DOCX goes by, so an archive whose parts are stored with their sizes told after them is read as
     * well as any other.
     *
     * @param archive the reference document
     * @return its parts
     */
    public static ReferencePackage read(Path archive) {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipFile opened = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(opened.entries())) {
                parts.put(entry.getName(), bytes(opened, entry));
            }
        } catch (ZipException exception) {
            throw new FailedRunException(
                "The reference document %s is not a DOCX archive".formatted(archive), exception
            );
        } catch (IOException exception) {
            throw new FailedRunException(
                "The reference document %s cannot be read: %s".formatted(archive, FailureReason.of(exception)),
                exception
            );
        }
        return packaged(parts, archive.toString());
    }

    /**
     * Reads the reference document adocent carries.
     *
     * @return its parts
     */
    public static ReferencePackage bundled() {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        try (
            ZipInputStream archive = new ZipInputStream(new ByteArrayInputStream(new CarriedResource(BUNDLED).bytes()))
        ) {
            Optional<ZipEntry> entry = next(archive);
            while (entry.isPresent()) {
                parts.put(entry.get().getName(), archive.readAllBytes());
                entry = next(archive);
            }
        } catch (IOException exception) {
            throw new FailedRunException(
                "The reference document adocent carries cannot be read: %s".formatted(FailureReason.of(exception)),
                exception
            );
        }
        return packaged(parts, BUNDLED);
    }

    private static byte[] bytes(ZipFile opened, ZipEntry entry) throws IOException {
        try (InputStream stream = opened.getInputStream(entry)) {
            return stream.readAllBytes();
        }
    }

    private static Optional<ZipEntry> next(ZipInputStream archive) throws IOException {
        return Optional.ofNullable(archive.getNextEntry());
    }

    private static ReferencePackage packaged(SequencedMap<String, byte[]> parts, String description) {
        parts.keySet().removeIf(name -> name.endsWith("/"));
        if (parts.isEmpty()) {
            throw new FailedRunException("The reference document %s is not a DOCX archive".formatted(description));
        }
        return new ReferencePackage(parts);
    }

    /**
     * Gives one part.
     *
     * @param name the name of the part
     * @return its bytes, or nothing when the reference document lacks it
     */
    Optional<byte[]> part(String name) {
        return Optional.ofNullable(this.parts().get(name));
    }

    /**
     * Reads one part as markup.
     *
     * @param name the name of the part
     * @return its root element, or nothing when the reference document lacks it
     */
    public Optional<Element> markup(String name) {
        return this.part(name).map(bytes -> XmlTree.root(bytes, "part %s of the reference document".formatted(name)));
    }

    /**
     * Gives the names of the parts under one folder, in the order the archive lists them.
     *
     * @param folder the folder, ending in a slash
     * @return the names of its parts
     */
    List<String> folder(String folder) {
        return this.parts().keySet().stream().filter(name -> name.startsWith(folder)).toList();
    }
}
