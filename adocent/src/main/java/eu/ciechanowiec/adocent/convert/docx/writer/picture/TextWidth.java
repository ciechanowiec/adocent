package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import org.w3c.dom.Element;

/**
 * The width of the text of a page, in whole points, which no picture is drawn wider than.
 *
 * <p>The width is the width of the page less its left and right margins, as the layout of the reference
 * document sets them, rounded down to a whole point. A layout that sets no page size or no margins
 * leaves the text the width a page is given when nothing sets it.
 *
 * @param points the width, in points
 */
public record TextWidth(long points) {

    /**
     * The width of the text of a page whose layout sets no size or no margins.
     */
    public static final TextWidth UNSET = new TextWidth(420);

    private static final long TWIPS = 20;

    /**
     * Reads the width of the text from the section properties of a reference document.
     *
     * @param layout the section properties
     * @return the width of the text
     */
    public static TextWidth of(Element layout) {
        Optional<Element> size = Nodes.child(layout, "pgSz");
        Optional<Element> margins = Nodes.child(layout, "pgMar");
        return size.flatMap(
            page -> margins.map(
                margin -> new TextWidth(
                    Math.floorDiv(twips(page, "w") - twips(margin, "left") - twips(margin, "right"), TWIPS)
                )
            )
        ).orElse(UNSET);
    }

    private static long twips(Element element, String name) {
        String value = element.getAttributeNS(WordNamespaces.MAIN, name);
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new FailedRunException(
                "The reference document sets the page attribute %s to %s, which is no number of twips"
                    .formatted(name, value),
                exception
            );
        }
    }
}
