package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

/**
 * XML read into a tree, without anything it declares or points at being followed.
 *
 * <p>Neither the DocBook nor a reference document is trusted to declare a document type, so a
 * declaration is refused outright, and with it every entity the document could define or fetch.
 * What is read is the markup as written: comments are dropped, character data sections are read as
 * the text they hold, and every other node is kept, whitespace included.
 */
@UtilityClass
public final class XmlTree {

    private static final String DOCTYPES = "http://apache.org/xml/features/disallow-doctype-decl";

    /**
     * Reads one document.
     *
     * @param bytes       the document, in whatever encoding it declares
     * @param description what the document is, as an error names it
     * @return the element the document consists of
     * @throws FailedRunException when the document is not well-formed or declares a document type
     */
    public static Element root(byte[] bytes, String description) {
        try {
            DocumentBuilder builder = factory().newDocumentBuilder();
            builder.setErrorHandler(new ParseRefusal());
            return builder.parse(new ByteArrayInputStream(bytes)).getDocumentElement();
        } catch (SAXException | IOException | ParserConfigurationException exception) {
            throw new FailedRunException(
                "The %s is not well-formed XML: %s".formatted(description, exception.getMessage()), exception
            );
        }
    }

    private static DocumentBuilderFactory factory() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
        factory.setNamespaceAware(true);
        factory.setCoalescing(true);
        factory.setIgnoringComments(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature(DOCTYPES, true);
        return factory;
    }
}
