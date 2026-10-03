package eu.ciechanowiec.adocent.facts;

import java.util.List;
import java.util.Optional;

/**
 * One paragraph of body prose, wherever it is written.
 *
 * <p>A paragraph written directly in a list item or in a table cell is still a paragraph, and it
 * names the item or the cell it sits in so that a rule can tell the three apart without walking the
 * document again. The item a paragraph names carries neither siblings nor continuations of its own,
 * which is what keeps the model a tree rather than a ring.
 *
 * @param text          the wording of the paragraph after attribute references have been filled in
 * @param sentences     the sentences the paragraph is made of, in the order they are written
 * @param listItem      the list item the paragraph is written in, when it is written in one
 * @param cell          the table cell the paragraph is written in, when it is written in one
 * @param continuations the paragraphs attached to this one by a list continuation, in order
 * @param location      the physical and expanded-source coordinates of the paragraph
 * @param blockTitle    whether the native parser established this wording as a block title
 */
public record Paragraph(
    String text,
    List<Sentence> sentences,
    Optional<ListItem> listItem,
    Optional<TableCell> cell,
    List<Paragraph> continuations,
    ParagraphLocation location,
    boolean blockTitle
) implements DocumentElement {

    /**
     * Copies both lists so that the paragraph stays the paragraph it was read as.
     */
    public Paragraph {
        sentences = List.copyOf(sentences);
        continuations = List.copyOf(continuations);
    }

    @Override
    public SourceSpan span() {
        return this.location().span();
    }

    @Override
    public List<Sentence> sentences() {
        return List.copyOf(this.sentences);
    }

    @Override
    public List<Paragraph> continuations() {
        return List.copyOf(this.continuations);
    }
}
