package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

/**
 * Code links in the nesting order the DOCX writer preserves.
 *
 * <p>The DOCX writer reads a literal as plain text and discards links nested inside it. Moving the literal
 * formatting down to text nodes leaves each link outside its code while retaining text, emphasis,
 * destinations and the unlinked pieces of a partly linked literal.
 *
 * @param text the rendered DocBook
 */
record DocbookCodeLinks(String text) {

    private static final XmlRewrite NESTING = new XmlRewrite(
        "(?U)<literal\\b[^>]*>.*?</literal>|<link\\b[^>]*>.*?</link>"
    );

    private static final Pattern LITERALS = Pattern.compile("(?U)<literal\\b[^>]*>(.*?)</literal>", Pattern.DOTALL);

    private static final String STYLESHEET = "/embedded/conversion/code-links.xsl";

    private static final String OPENING = "<article xmlns=\"http://docbook.org/ns/docbook\""
        + " xmlns:xl=\"http://www.w3.org/1999/xlink\">";

    private static final String CLOSING = "</article>";

    String normalized() {
        return NESTING.in(this.text(), node -> prepared(node.group()));
    }

    private static String prepared(String fragment) {
        boolean nested = LITERALS.matcher(fragment).results().anyMatch(literal -> literal.group(1).contains("<"));
        return nested && fragment.contains("<link") ? transformed(fragment) : fragment;
    }

    /*
     * Only the affected inline fragment is parsed. DocBook elsewhere can carry named entities,
     * which a parser without a DTD refuses. Normalizing a code link leaves those other blocks untouched.
     */
    private static String transformed(String fragment) {
        try {
            TransformerFactory factory = TransformerFactory.newDefaultInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            StringWriter result = new StringWriter();
            String wrapped = OPENING + fragment.replace("&nbsp;", "&#160;") + CLOSING;
            factory.newTransformer(new StreamSource(new StringReader(new CarriedResource(STYLESHEET).text())))
                .transform(new StreamSource(new StringReader(wrapped)), new StreamResult(result));
            String written = result.toString();
            return written.substring(written.indexOf('>') + 1, written.lastIndexOf(CLOSING));
        } catch (TransformerConfigurationException exception) {
            throw new FailedRunException("The DOCX code-link stylesheet cannot be loaded", exception);
        } catch (TransformerException exception) {
            throw new FailedRunException("The DocBook code links cannot be prepared for DOCX", exception);
        }
    }
}
