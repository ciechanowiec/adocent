package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import javax.xml.stream.XMLStreamException;

/**
 * What one reading makes of a part of a container.
 *
 * @param <T> what the reading makes
 */
@FunctionalInterface
public interface PartReading<T> {

    /**
     * Reads a part.
     *
     * @param cursor the reader, standing before the first event of the part
     * @return what the reading made
     * @throws IOException        when the part asks for more than a workbook is read into
     * @throws XMLStreamException when the part is not well-formed markup
     */
    T read(MarkupCursor cursor) throws IOException, XMLStreamException;
}
