package eu.ciechanowiec.adocent.convert.docx;

import java.util.List;
import java.util.Optional;

/**
 * The paragraph properties the blocks standing inside some other block are written with.
 *
 * <p>A block such as a block quotation or a footnote sets the paragraphs inside it in a style of its
 * own, and the innermost style is the one written. A paragraph that stands inside no such block is
 * written in a body text style instead, chosen by where it stands. Inside a list or a table, a
 * paragraph without paragraph semantics is set compact.
 *
 * @param style   the paragraph style, or nothing when the paragraphs stand inside no styled block
 * @param compact whether paragraphs without paragraph semantics are set compact
 */
record ParagraphLook(Optional<String> style, boolean compact) {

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
        return new ParagraphLook(Optional.of(inner), this.compact());
    }

    /**
     * Writes the paragraph properties the look consists of.
     *
     * @return the elements of the paragraph properties, empty when the look sets nothing
     */
    List<String> properties() {
        return this.style().map(name -> List.of(ParagraphStyle.markup(name))).orElse(List.of());
    }
}
