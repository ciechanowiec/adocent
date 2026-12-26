package eu.ciechanowiec.adocent.convert.docx.writer.look;

import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ItemNumbering;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The paragraph properties the blocks standing inside some other block are written with.
 *
 * <p>A block such as a block quotation or a footnote sets the paragraphs inside it in a style of its
 * own, and the innermost style is the one written. A paragraph that stands inside no such block is
 * written in a body text style instead, chosen by where it stands. Inside a list or a table, a
 * paragraph without paragraph semantics is set compact. Inside a list item, every paragraph is
 * numbered by the item as well, whatever other block it stands in there, written right after the
 * style. A block such as a table cell may set a property beyond the style, such as an alignment, and
 * every such property is written after the style and the numbering, the innermost first.
 *
 * @param style       the paragraph style, or nothing when the paragraphs stand inside no styled block
 * @param compact     whether paragraphs without paragraph semantics are set compact
 * @param adjustments the elements of the paragraph properties beyond the style, the innermost first
 * @param item        the numbering of the list item the paragraphs stand in, or nothing outside lists
 */
public record ParagraphLook(
    Optional<String> style, boolean compact, List<String> adjustments, Optional<ItemNumbering> item
) {

    /**
     * Copies the adjustments so that the look holds what it was given and nothing reaches them after.
     */
    public ParagraphLook {
        adjustments = List.copyOf(adjustments);
    }

    /**
     * Gives the look of paragraphs that set no property beyond their style and stand in no list item.
     *
     * @param style   the paragraph style, or nothing when the paragraphs stand inside no styled block
     * @param compact whether paragraphs without paragraph semantics are set compact
     */
    public ParagraphLook(Optional<String> style, boolean compact) {
        this(style, compact, List.of(), Optional.empty());
    }

    /**
     * Gives the look of paragraphs that stand inside no other block.
     *
     * @return the look of body text
     */
    public static ParagraphLook body() {
        return new ParagraphLook(Optional.empty(), false);
    }

    /**
     * Sets the paragraphs in a style, in the place of any style around them.
     *
     * @param inner the paragraph style
     * @return the look of the paragraphs in that style
     */
    public ParagraphLook styled(String inner) {
        return new ParagraphLook(Optional.of(inner), this.compact(), this.adjustments(), this.item());
    }

    /**
     * Sets the paragraphs with one more property beyond the style, written before the ones around it.
     *
     * @param inner the element of the paragraph properties
     * @return the look of the paragraphs with that property
     */
    public ParagraphLook adjusted(String inner) {
        List<String> adjusted = new ArrayList<>(this.adjustments());
        adjusted.addFirst(inner);
        return new ParagraphLook(this.style(), this.compact(), adjusted, this.item());
    }

    /**
     * Numbers the paragraphs by a list item, in the place of any item around it, and sets them
     * compact.
     *
     * @param numbering the numbering of the item
     * @return the look of the paragraphs of the item
     */
    public ParagraphLook numbered(ItemNumbering numbering) {
        return new ParagraphLook(this.style(), true, this.adjustments(), Optional.of(numbering));
    }

    /**
     * Takes the paragraphs out of the list item around them, as the cells of a table are.
     *
     * @return the look of the paragraphs, numbered by no item
     */
    public ParagraphLook unnumbered() {
        return new ParagraphLook(this.style(), this.compact(), this.adjustments(), Optional.empty());
    }

    /**
     * Gives how many lists a list written here stands inside.
     *
     * @return the level of a list written here
     */
    public int level() {
        return this.item().map(numbering -> numbering.level() + 1).orElse(0);
    }

    /**
     * Writes the paragraph properties the look consists of, numbering the paragraph by its list item.
     *
     * @return the elements of the paragraph properties, empty when the look sets nothing
     */
    public List<String> properties() {
        List<String> properties = new ArrayList<>();
        this.style().ifPresent(name -> properties.add(ParagraphStyle.markup(name)));
        this.item().map(ItemNumbering::markup).ifPresent(properties::add);
        properties.addAll(this.adjustments());
        return properties;
    }
}
