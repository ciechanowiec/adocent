package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.zip.ZipEntry;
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
record ReferencePackage(SequencedMap<String, byte[]> parts) {

    private static final String BUNDLED = "/embedded/conversion/reference.docx";

    /**
     * Copies the parts so that the package holds what it was given and nothing reaches them after.
     */
    ReferencePackage {
        parts = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(parts));
    }

    /**
     * Reads the reference document of a conversion.
     *
     * @param archive the reference document
     * @return its parts
     */
    static ReferencePackage read(Path archive) {
        try (InputStream stream = Files.newInputStream(archive)) {
            return parts(stream, archive.toString());
        } catch (IOException exception) {
            throw new FailedRunException("The reference document %s cannot be read".formatted(archive), exception);
        }
    }

    /**
     * Reads the reference document adocent carries.
     *
     * @return its parts
     */
    static ReferencePackage bundled() {
        try (InputStream stream = new ByteArrayInputStream(new CarriedResource(BUNDLED).bytes())) {
            return parts(stream, BUNDLED);
        } catch (IOException exception) {
            throw new FailedRunException("The reference document adocent carries cannot be read", exception);
        }
    }

    private static ReferencePackage parts(InputStream stream, String description) throws IOException {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipInputStream archive = new ZipInputStream(stream)) {
            Optional<ZipEntry> entry = next(archive);
            while (entry.isPresent()) {
                parts.put(entry.get().getName(), archive.readAllBytes());
                entry = next(archive);
            }
        }
        parts.keySet().removeIf(name -> name.endsWith("/"));
        if (parts.isEmpty()) {
            throw new FailedRunException("The reference document %s is not a DOCX archive".formatted(description));
        }
        return new ReferencePackage(parts);
    }

    private static Optional<ZipEntry> next(ZipInputStream archive) throws IOException {
        return Optional.ofNullable(archive.getNextEntry());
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
    Optional<Element> markup(String name) {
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
