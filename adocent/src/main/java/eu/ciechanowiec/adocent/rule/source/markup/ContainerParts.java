package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLStreamException;
import lombok.experimental.UtilityClass;

/**
 * The marked-up parts of an archived compressed container, each read on request as it is inflated.
 *
 * <p>A container is opened once for the whole of one reading and closed when the reading is over,
 * and every part the reading asks for is read out of that one opening, so a container of many parts
 * costs one reading of its directory. A part the container does not carry is answered with nothing
 * rather than with a failure, because a workbook carries a table of shared strings only when it has
 * any. A part is read event by event straight from its inflated bytes, so a part is never held
 * whole. The parts of one container are refused once together they inflate past the most one
 * container is read to, because a container can compress almost any amount of repeated bytes into
 * almost none.
 */
@UtilityClass
public final class ContainerParts {

    /**
     * Opens a container for one reading and closes it when the reading is over.
     *
     * @param <T>     what the reading makes of the container
     * @param file    the archived container
     * @param reading what reads the container, given it open
     * @return what the reading made
     * @throws IOException        when the container or one of its parts cannot be read, or its parts
     *                            inflate past {@link BoundedInput#LARGEST} bytes together
     * @throws XMLStreamException when a part is not well-formed markup
     */
    public static <T> T within(Path file, ContainerReading<T> reading) throws IOException, XMLStreamException {
        try (ZipFile archive = new ZipFile(file.toFile())) {
            return reading.read(new OpenContainer(archive));
        } catch (ZipException exception) {
            throw new IOException("The file %s is not a readable container".formatted(file), exception);
        }
    }

    /**
     * Reads one part of an open container.
     *
     * @param <T>       what the reading makes of the part
     * @param container the open container
     * @param name      the name the part is stored under
     * @param reading   what reads the part, given a reader standing before its first event
     * @return what the reading made, or nothing when there is no such part
     * @throws IOException        when the part cannot be read, or the parts of the container read so
     *                            far inflate past {@link BoundedInput#LARGEST} bytes together
     * @throws XMLStreamException when the part is not well-formed markup
     */
    public static <T> Optional<T> read(
        OpenContainer container, String name, PartReading<T> reading
    ) throws IOException, XMLStreamException {
        Optional<ZipEntry> entry = container.entry(name);
        return entry.isPresent() ? Optional.of(read(container, entry.orElseThrow(), reading)) : Optional.empty();
    }

    private static <T> T read(
        OpenContainer container, ZipEntry entry, PartReading<T> reading
    ) throws IOException, XMLStreamException {
        try (InputStream part = container.part(entry)) {
            return reading.read(new MarkupCursor(XmlText.streamed(part)));
        }
    }
}
