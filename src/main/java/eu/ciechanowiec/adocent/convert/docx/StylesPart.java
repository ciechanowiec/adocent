package eu.ciechanowiec.adocent.convert.docx;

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
 */
record StylesPart(Element styles, String language) {

    private static final String ID = "styleId";

    /**
     * Writes the styles part.
     *
     * @return its markup
     */
    String markup() {
        Nodes.child(this.styles(), "docDefaults").flatMap(defaults -> Nodes.child(defaults, "rPrDefault"))
            .flatMap(defaults -> Nodes.child(defaults, "rPr")).flatMap(properties -> Nodes.child(properties, "lang"))
            .ifPresent(lang -> lang.setAttributeNS(WordNamespaces.MAIN, "w:val", this.language()));
        Set<String> defined = Nodes.elements(this.styles()).stream()
            .filter(style -> style.hasAttributeNS(WordNamespaces.MAIN, ID))
            .map(style -> style.getAttributeNS(WordNamespaces.MAIN, ID)).collect(Collectors.toSet());
        String written = PartMarkup.compact(this.styles());
        int closing = written.lastIndexOf("</");
        return WordNamespaces.DECLARATION + written.substring(0, closing) + CodeStyles.missing(defined)
            + written.substring(closing);
    }
}
