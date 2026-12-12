package eu.ciechanowiec.adocent.convert.docx.box;

import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * How a boxed block is drawn in a converted DOCX.
 *
 * <p>An enclosed box carries a line along all four edges, as a marked example does. A sidebar is
 * enclosed in the thin quiet line the document draws its other rules in, and it is not filled. A ruled box
 * carries one heavier line down the edge it is read from and none elsewhere, which is how an
 * admonition is set apart from the prose around it without a fill. An admonition opens with its
 * label, set in the colour of its line, so that the kind of the block is read before its text.
 *
 * <p>The colours of the admonitions are the colours the bundled PDF theme gives their icons, so the
 * two formats that draw a kind of admonition draw it alike.
 *
 * @param fill     the pale fill of the box, or nothing for none
 * @param color    the colour of its lines and of its label
 * @param ruled    whether only the edge the box is read from carries a line
 * @param labelled whether the first paragraph of the box is its label
 */
public record BoxLook(Optional<String> fill, String color, boolean ruled, boolean labelled) {

    /**
     * The thin line the document draws its quiet rules in, a sidebar and a thematic break among them.
     */
    public static final String QUIET_LINE = "B4C1D4";

    private static final Map<String, String> ADMONITIONS = Map.of(
        "caution", "BF3400",
        "important", "BF0000",
        "note", "19407C",
        "tip", "111111",
        "warning", "BF6900"
    );

    /**
     * Draws a sidebar.
     *
     * @return the look of a sidebar
     */
    public static BoxLook sidebar() {
        return new BoxLook(Optional.empty(), QUIET_LINE, false, false);
    }

    /**
     * Names every kind of admonition as DocBook names its element, as alternatives of a pattern.
     *
     * @return the element names, separated by bars
     */
    public static String admonitions() {
        return String.join("|", new TreeSet<>(ADMONITIONS.keySet()));
    }

    /**
     * Draws one kind of admonition, named as DocBook names its element.
     *
     * @param element  the DocBook element of the admonition
     * @param labelled whether the admonition opens with a label
     * @return the look of that kind, or nothing for an element that names no admonition
     */
    public static Optional<BoxLook> admonition(String element, boolean labelled) {
        return Optional.ofNullable(ADMONITIONS.get(element))
            .map(color -> new BoxLook(Optional.empty(), color, true, labelled));
    }
}
