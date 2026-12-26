package eu.ciechanowiec.adocent.rule.source.markup;

import java.util.ArrayList;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * A word-processing run, whose vertical alignment applies to all its text elements.
 */
final class OfficeRun {

    private final Collection<String> pieces;

    private final AtomicBoolean superscript;

    private OfficeRun() {
        this.pieces = new ArrayList<>();
        this.superscript = new AtomicBoolean();
    }

    /**
     * Reads one run and retains its explicit superscript property.
     *
     * @param read the cursor at the opening run element
     * @return the run's text, with superscripts marked between carets
     * @throws XMLStreamException when the run is malformed
     */
    static String text(XMLStreamReader read) throws XMLStreamException {
        OfficeRun run = new OfficeRun();
        MarkupCursor cursor = new MarkupCursor(read);
        int event = cursor.next();
        while (!cursor.closes(event, "r")) {
            if (event == XMLStreamConstants.START_ELEMENT) {
                run.opened(read, cursor);
            }
            event = cursor.next();
        }
        return run.marked();
    }

    private String marked() {
        String text = String.join("", this.pieces);
        return this.superscript.get() && !text.isEmpty() ? "^" + text + "^" : text;
    }

    private void opened(XMLStreamReader read, MarkupCursor cursor) throws XMLStreamException {
        switch (read.getLocalName()) {
            case "vertAlign" -> this.superscript.set(cursor.attribute("val").filter("superscript"::equals).isPresent());
            case "t" -> this.pieces.add(read.getElementText());
            case "br", "tab", "cr" -> this.pieces.add(" ");
            case "rPrChange" -> cursor.skip();
            case null, default -> {
                // Other run properties carry no visible text or vertical alignment.
            }
        }
    }
}
