package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The paragraph properties the blocks standing inside some other block are written with.
 *
 * <p>A block such as a block quotation or a footnote sets the paragraphs inside it in a style of its
 * own, and the innermost style is the one written. A paragraph that stands inside no such block is
 * written in a body text style instead, chosen by where it stands. Inside a list or a table, a
 * paragraph without paragraph semantics is set compact. A block such as a table cell may set a
 * property beyond the style, such as an alignment, and every such property is written after the
 * style, the innermost first.
 *
 * @param style       the paragraph style, or nothing when the paragraphs stand inside no styled block
 * @param compact     whether paragraphs without paragraph semantics are set compact
 * @param adjustments the elements of the paragraph properties beyond the style, the innermost first
 */
record ParagraphLook(Optional<String> style, boolean compact, List<String> adjustments) {

    /**
     * Copies the adjustments so that the look holds what it was given and nothing reaches them after.
     */
    ParagraphLook {
        adjustments = List.copyOf(adjustments);
    }

    /**
     * Gives the look of paragraphs that set no property beyond their style.
     *
     * @param style   the paragraph style, or nothing when the paragraphs stand inside no styled block
     * @param compact whether paragraphs without paragraph semantics are set compact
     */
    ParagraphLook(Optional<String> style, boolean compact) {
        this(style, compact, List.of());
    }

    /**
     * Gives the look of paragraphs that stand inside no other block.
     *
     * @return the look of body text
     */
    static ParagraphLook body() {
        return new ParagraphLook(Optional.empty(), false);
    }

    /**
     * Sets the paragraphs in a style, in the place of any style around them.
     *
     * @param inner the paragraph style
     * @return the look of the paragraphs in that style
     */
    ParagraphLook styled(String inner) {
        return new ParagraphLook(Optional.of(inner), this.compact(), this.adjustments());
    }

    /**
     * Sets the paragraphs with one more property beyond the style, written before the ones around it.
     *
     * @param inner the element of the paragraph properties
     * @return the look of the paragraphs with that property
     */
    ParagraphLook adjusted(String inner) {
        List<String> adjusted = new ArrayList<>(this.adjustments());
        adjusted.addFirst(inner);
        return new ParagraphLook(this.style(), this.compact(), adjusted);
    }

    /**
     * Writes the paragraph properties the look consists of.
     *
     * @return the elements of the paragraph properties, empty when the look sets nothing
     */
    List<String> properties() {
        List<String> properties = new ArrayList<>();
        this.style().ifPresent(name -> properties.add(ParagraphStyle.markup(name)));
        properties.addAll(this.adjustments());
        return properties;
    }
}
