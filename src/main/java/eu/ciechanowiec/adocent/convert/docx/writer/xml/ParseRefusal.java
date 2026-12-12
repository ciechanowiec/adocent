package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;

/**
 * The answer to the problems an XML parser reports, ending the reading at every one of them, so that
 * none of them is only printed.
 */
final class ParseRefusal implements ErrorHandler {

    @Override
    public void warning(SAXParseException exception) throws SAXParseException {
        throw exception;
    }

    @Override
    public void error(SAXParseException exception) throws SAXParseException {
        throw exception;
    }

    @Override
    public void fatalError(SAXParseException exception) throws SAXParseException {
        throw exception;
    }
}
