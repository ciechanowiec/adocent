package eu.ciechanowiec.adocent.convert.docx.writer.part;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.docx.writer.code.CodeStyles;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.PartMarkup;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.w3c.dom.Element;

/**
 * The styles of a converted document: the styles of its reference document, in its language, with
 * the code styles the reference document lacks after them.
 *
 * <p>The language is set on the default run properties, where the reference document sets one. A
 * reference document that sets none is left without one. Nothing else of its styles is changed.
 *
 * @param styles   the styles part of the reference document
 * @param language the tag of the language the document is written in
 * @param tokens   the character styles of the tokens of highlighted code, one style each
 */
@SuppressFBWarnings(
    justification = "The styles are an element of the parsed reference document, which the part changes in place",
    value = "EI_EXPOSE_REP"
)
public record StylesPart(Element styles, String language, List<String> tokens) {

    private static final String ID = "styleId";

    /**
     * Copies the token styles so that the part holds what it was given and nothing reaches them after.
     */
    public StylesPart {
        tokens = List.copyOf(tokens);
    }

    /**
     * Writes the styles part.
     *
     * @return its markup
     */
    public String markup() {
        Nodes.child(this.styles(), "docDefaults").flatMap(defaults -> Nodes.child(defaults, "rPrDefault"))
            .flatMap(defaults -> Nodes.child(defaults, "rPr")).flatMap(properties -> Nodes.child(properties, "lang"))
            .ifPresent(lang -> lang.setAttributeNS(WordNamespaces.MAIN, "w:val", this.language()));
        Set<String> defined = Nodes.elements(this.styles()).stream()
            .filter(style -> style.hasAttributeNS(WordNamespaces.MAIN, ID))
            .map(style -> style.getAttributeNS(WordNamespaces.MAIN, ID)).collect(Collectors.toSet());
        String written = PartMarkup.compact(this.styles());
        int closing = written.lastIndexOf("</");
        return WordNamespaces.DECLARATION + written.substring(0, closing) + CodeStyles.missing(defined, this.tokens())
            + written.substring(closing);
    }
}
