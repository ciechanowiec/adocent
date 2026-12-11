package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * A reader of one part of a workbook, moved through the part one event at a time.
 *
 * <p>The workbook formats nest what a cell holds inside the elements that place it, so a reading
 * walks the part and asks, at each event, which element opens there, whether the element being read
 * closes there, and what an element carries. An element whose content is of no interest is passed
 * over whole, however deeply it nests.
 *
 * @param read the reader of the part
 */
public record MarkupCursor(XMLStreamReader read) {

    /**
     * The name given to an event that carries text rather than opening an element.
     */
    public static final String TEXT = "#text";

    private static final String NONE = "";

    private static final String SPACE = " ";

    private static final String RUN = "t";

    private static final String PHONETIC = "rPh";

    /**
     * Moves to the next event.
     *
     * @return the kind of that event
     * @throws XMLStreamException when the part is not well-formed
     */
    public int next() throws XMLStreamException {
        return this.read().next();
    }

    /**
     * Says whether an event closes the element being read or ends the part.
     *
     * @param event the kind of the event the reader stands at
     * @param name  the local name of the element being read
     * @return whether the reading of that element is over
     */
    public boolean closes(int event, String name) {
        boolean ended = event == XMLStreamConstants.END_DOCUMENT;
        boolean closed = event == XMLStreamConstants.END_ELEMENT && name.equals(this.read().getLocalName());
        return ended || closed;
    }

    /**
     * Names what an event is.
     *
     * @param event the kind of the event the reader stands at
     * @return the local name of an element opening there, {@link #TEXT} for text, and nothing else
     */
    public String started(int event) {
        return switch (event) {
            case XMLStreamConstants.START_ELEMENT -> this.read().getLocalName();
            case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA, XMLStreamConstants.SPACE -> TEXT;
            default -> NONE;
        };
    }

    /**
     * Gives the text of the event the reader stands at.
     *
     * @return the text
     */
    public String text() {
        return this.read().getText();
    }

    /**
     * Reads the text of the element opening where the reader stands, with everything inside it, and
     * closes it.
     *
     * @return the text, the text of elements inside it joined without a separator
     * @throws IOException        when the text runs past the most characters a workbook is read into
     * @throws XMLStreamException when the part is not well-formed
     */
    public String elementText() throws IOException, XMLStreamException {
        return this.collected(NONE);
    }

    /**
     * Gives an attribute of the element opening where the reader stands, in any namespace.
     *
     * @param name the local name of the attribute
     * @return the value, absent when the element carries no such attribute
     */
    public Optional<String> attribute(String name) {
        return IntStream.range(0, this.read().getAttributeCount())
            .filter(position -> name.equals(this.read().getAttributeLocalName(position)))
            .mapToObj(this.read()::getAttributeValue)
            .findFirst();
    }

    /**
     * Gives an attribute of the element opening where the reader stands, in one namespace.
     *
     * @param namespace the namespace of the attribute
     * @param name      the local name of the attribute
     * @return the value, absent when the element carries no such attribute
     */
    public Optional<String> attribute(String namespace, String name) {
        return Optional.ofNullable(this.read().getAttributeValue(namespace, name));
    }

    /**
     * Gives every attribute of the element opening where the reader stands, by local name.
     *
     * @return the values, the first of any two attributes sharing a local name kept
     */
    public Map<String, String> attributes() {
        return IntStream.range(0, this.read().getAttributeCount())
            .boxed()
            .collect(
                Collectors.toMap(
                    this.read()::getAttributeLocalName, this.read()::getAttributeValue, (first, _) -> first
                )
            );
    }

    /**
     * Reads the text runs of a string of the office format, and closes the element holding them.
     *
     * <p>The runs of one string join without a separator, since a run ends wherever the formatting
     * changes, which can be in the middle of a word. The phonetic reading a string may carry beside
     * its runs is not its text.
     *
     * @param closing the local name of the element holding the runs
     * @return the text of the string
     * @throws IOException        when the text runs past the most characters a workbook is read into
     * @throws XMLStreamException when the part is not well-formed
     */
    public String runs(String closing) throws IOException, XMLStreamException {
        StringBuilder text = new StringBuilder();
        int event = this.next();
        while (!this.closes(event, closing)) {
            CellBudget.extended(text, this.run(event));
            event = this.next();
        }
        return text.toString();
    }

    /**
     * Passes over the element opening where the reader stands, with everything inside it.
     *
     * @throws XMLStreamException when the part is not well-formed
     */
    void skip() throws XMLStreamException {
        int depth = 1;
        while (depth > 0) {
            depth += depth(this.next());
        }
    }

    /**
     * Reads every piece of text of the element opening where the reader stands, with everything
     * inside it, and closes it.
     *
     * @return the text, each element standing apart from the text around it
     * @throws IOException        when the text runs past the most characters a workbook is read into
     * @throws XMLStreamException when the part is not well-formed
     */
    public String gathered() throws IOException, XMLStreamException {
        return this.collected(SPACE);
    }

    private String collected(String between) throws IOException, XMLStreamException {
        StringBuilder text = new StringBuilder();
        int depth = 1;
        while (depth > 0) {
            int event = this.next();
            depth += depth(event);
            CellBudget.extended(text, TEXT.equals(this.started(event)) ? this.text() : between);
        }
        return text.toString();
    }

    private String run(int event) throws IOException, XMLStreamException {
        return switch (this.started(event)) {
            case RUN -> this.elementText();
            case PHONETIC -> {
                this.skip();
                yield NONE;
            }
            default -> NONE;
        };
    }

    private static int depth(int event) {
        return switch (event) {
            case XMLStreamConstants.START_ELEMENT -> 1;
            case XMLStreamConstants.END_ELEMENT -> -1;
            default -> 0;
        };
    }
}
