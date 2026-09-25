package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLStreamException;

/**
 * What one reading makes of an open container.
 *
 * @param <T> what the reading makes
 */
@FunctionalInterface
interface ContainerReading<T> {

    /**
     * Reads a container.
     *
     * @param archive the container, open for as long as the reading lasts
     * @return what the reading made
     * @throws IOException        when a part cannot be read or asks for more than a workbook is read into
     * @throws XMLStreamException when a part is not well-formed markup
     */
    T read(ZipFile archive) throws IOException, XMLStreamException;
}
