package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * XML checked for bounded depth and size before constructing a tree, without external resources.
 *
 * @param budget the boundaries of the whole asset
 */
record DrawioXml(DrawioBudget budget) {

    Element root(String text) {
        this.budget().expanded(text.getBytes(StandardCharsets.UTF_8).length);
        this.bounded(text);
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setAttribute("jdk.xml.elementAttributeLimit", "0");
            factory.setAttribute("jdk.xml.maxXMLNameLimit", "0");
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            return builder.parse(new InputSource(new StringReader(text))).getDocumentElement();
        } catch (ParserConfigurationException exception) {
            throw new FailedRunException("Draw.io XML parser could not be configured", exception);
        } catch (SAXException | IOException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.MALFORMED_XML, exception);
        }
    }

    /**
     * Reads the source an SVG image carries in the content attribute of its root, without building
     * a tree.
     *
     * @param text the image
     * @return the content attribute of an {@code svg} root, or nothing when the image carries none
     */
    Optional<String> svgContent(String text) {
        this.budget().expanded(text.getBytes(StandardCharsets.UTF_8).length);
        try {
            return this.closedAfterSvg(factory().createXMLStreamReader(new StringReader(text)));
        } catch (XMLStreamException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.MALFORMED_XML, exception);
        }
    }

    private Optional<String> closedAfterSvg(XMLStreamReader reader) throws XMLStreamException {
        try {
            return new DrawioSvg(this.budget()).content(reader);
        } finally {
            reader.close();
        }
    }

    private void bounded(String text) {
        try {
            XMLStreamReader reader = factory().createXMLStreamReader(new StringReader(text));
            this.closedAfterScan(reader);
        } catch (XMLStreamException exception) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.MALFORMED_XML, exception);
        }
    }

    Optional<String> firstElement(String text) {
        DrawioBudget.atMost(text.getBytes(StandardCharsets.UTF_8).length, DrawioBudget.TEXT_BYTES, "XML bytes");
        try {
            return this.closedAfterFirst(factory().createXMLStreamReader(new StringReader(text)));
        } catch (XMLStreamException _) {
            return Optional.empty();
        }
    }

    private Optional<String> closedAfterFirst(XMLStreamReader reader) throws XMLStreamException {
        try {
            return this.first(reader);
        } finally {
            reader.close();
        }
    }

    private Optional<String> first(XMLStreamReader reader) throws XMLStreamException {
        DrawioXmlLimits limits = new DrawioXmlLimits(this.budget());
        while (reader.hasNext()) {
            if (this.next(reader) == XMLStreamConstants.START_ELEMENT) {
                limits.start(reader);
                return Optional.of(reader.getLocalName());
            }
        }
        return Optional.empty();
    }

    private int next(XMLStreamReader reader) throws XMLStreamException {
        this.budget().tick();
        int event = reader.next();
        if (event == XMLStreamConstants.DTD) {
            throw new FailedRunException("Draw.io assessment refuses XML document types");
        }
        return event;
    }

    private static XMLInputFactory factory() {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setProperty("jdk.xml.elementAttributeLimit", "0");
        factory.setProperty("jdk.xml.maxXMLNameLimit", "0");
        return factory;
    }

    private void closedAfterScan(XMLStreamReader reader) throws XMLStreamException {
        try {
            this.scanned(reader);
        } finally {
            reader.close();
        }
    }

    private void scanned(XMLStreamReader reader) throws XMLStreamException {
        DrawioXmlLimits limits = new DrawioXmlLimits(this.budget());
        while (reader.hasNext()) {
            switch (reader.next()) {
                case XMLStreamConstants.START_ELEMENT -> limits.start(reader);
                case XMLStreamConstants.END_ELEMENT -> limits.end();
                case XMLStreamConstants.DTD, XMLStreamConstants.ENTITY_REFERENCE ->
                    throw new FailedRunException("Draw.io assessment refuses XML document types and entity references");
                default -> this.budget().tick();
            }
        }
    }

    static List<Element> children(Node parent) {
        NodeList nodes = parent.getChildNodes();
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item)
            .filter(Element.class::isInstance).map(Element.class::cast).toList();
    }

    static List<Element> children(Node parent, String name) {
        return children(parent).stream().filter(child -> name.equals(child.getTagName())).toList();
    }
}
