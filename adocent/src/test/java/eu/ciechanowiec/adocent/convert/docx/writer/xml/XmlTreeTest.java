package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXParseException;

/**
 * Markup is read without anything it declares being followed, and every problem ends the reading.
 */
class XmlTreeTest {

    @Test
    void readsTheRootElementOfMarkup() {
        assertEquals(
            "a", XmlTree.root("<a><!-- gone --></a>".getBytes(StandardCharsets.UTF_8), "markup").getNodeName()
        );
    }

    @Test
    void endsTheReadingAtAWarning() {
        SAXParseException problem = new SAXParseException("warned", null);
        assertSame(problem, assertThrows(SAXParseException.class, () -> new ParseRefusal().warning(problem)));
    }

    @Test
    void endsTheReadingAtAnError() {
        SAXParseException problem = new SAXParseException("erred", null);
        assertSame(problem, assertThrows(SAXParseException.class, () -> new ParseRefusal().error(problem)));
    }

    @Test
    void endsTheReadingAtAFatalError() {
        SAXParseException problem = new SAXParseException("failed", null);
        assertSame(problem, assertThrows(SAXParseException.class, () -> new ParseRefusal().fatalError(problem)));
    }
}
