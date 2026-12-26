package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import javax.xml.stream.XMLStreamException;

/**
 * What one reading makes of an open container.
 *
 * @param <T> what the reading makes
 */
@FunctionalInterface
public interface ContainerReading<T> {

    /**
     * Reads a container.
     *
     * @param container the container, open for as long as the reading lasts
     * @return what the reading made
     * @throws IOException        when a part cannot be read or asks for more than a workbook is read into
     * @throws XMLStreamException when a part is not well-formed markup
     */
    T read(OpenContainer container) throws IOException, XMLStreamException;
}
