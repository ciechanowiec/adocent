package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * One part of a container, read for the text a reader of the container would see.
 *
 * <p>The two readings are the two ways the document formats hold text. A word-processed document and
 * a slide deck put the text of one paragraph in runs that split mid-word, so the runs of a paragraph
 * join without a separator and the paragraphs join with a space. An open-format text or presentation
 * keeps everything in one part, so all of its text is read. A workbook is read by its cells instead,
 * from parts opened here with the same refusals.
 *
 * <p>The part is parsed rather than searched, and the parser is given neither a document type nor an
 * external entity, so a container built to make the parser fetch something reaches nothing and a
 * container that is malformed at all fails here rather than somewhere later.
 *
 * @param written the part, as text
 */
record XmlText(String written) {

    private static final String PARAGRAPH = "p";

    private static final String RUN = "t";

    private static final Set<String> BREAK = Set.of("br", "tab", "cr");

    private static final String NONE = "";

    private static final String SPACE = " ";

    /**
     * Reads the part as paragraphs of runs.
     *
     * @return the text of the paragraphs, joined with a space
     * @throws IOException when the part is not well-formed
     */
    String paragraphs() throws IOException {
        Collection<String> chunks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        XMLStreamReader read = this.opened();
        try {
            while (read.hasNext()) {
                paragraphed(read, chunks, paragraph);
            }
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
        chunks.add(paragraph.toString());
        return joined(chunks);
    }

    /*
     * A paragraph element closes the paragraph being built, and every other event contributes to it
     * whatever text it carries.
     */
    private static void paragraphed(
        XMLStreamReader read, Collection<String> chunks, StringBuilder paragraph
    ) throws XMLStreamException {
        String name = started(read);
        if (PARAGRAPH.equals(name)) {
            chunks.add(paragraph.toString());
            paragraph.setLength(0);
        } else {
            paragraph.append(run(read, name));
        }
    }

    /**
     * Reads every piece of text the part holds.
     *
     * @return the text, joined with a space
     * @throws IOException when the part is not well-formed
     */
    String all() throws IOException {
        Collection<String> chunks = new ArrayList<>();
        XMLStreamReader read = this.opened();
        try {
            while (read.hasNext()) {
                if (read.next() == XMLStreamConstants.CHARACTERS) {
                    chunks.add(read.getText());
                }
            }
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
        return joined(chunks);
    }

    private static String joined(Collection<String> chunks) {
        return chunks.stream().filter(chunk -> !chunk.isBlank()).collect(Collectors.joining(SPACE));
    }

    /*
     * The name of the element that opens here, or nothing when what happens here is not an element
     * opening, because a reader standing anywhere else has no name to give.
     */
    private static String started(XMLStreamReader read) throws XMLStreamException {
        return read.next() == XMLStreamConstants.START_ELEMENT ? read.getLocalName() : NONE;
    }

    private static String run(XMLStreamReader read, String name) throws XMLStreamException {
        if (RUN.equals(name)) {
            return read.getElementText();
        }
        return BREAK.contains(name) ? SPACE : NONE;
    }

    private XMLStreamReader opened() throws IOException {
        try {
            return factory().createXMLStreamReader(new StringReader(this.written()));
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    /**
     * Opens a part for reading one event at a time straight from the bytes it is stored as, with the
     * same refusals as a part read whole.
     *
     * @param part the bytes of the part, in the encoding its declaration names
     * @return the reader, standing before the first event of the part
     * @throws XMLStreamException when the part cannot be opened as markup
     */
    static XMLStreamReader streamed(InputStream part) throws XMLStreamException {
        return factory().createXMLStreamReader(part);
    }

    private static XMLInputFactory factory() {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        List.of(XMLInputFactory.SUPPORT_DTD, XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES)
            .forEach(property -> factory.setProperty(property, false));
        return factory;
    }
}
