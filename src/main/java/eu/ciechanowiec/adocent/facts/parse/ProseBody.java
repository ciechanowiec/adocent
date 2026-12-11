package eu.ciechanowiec.adocent.facts.parse;

import java.util.List;

/**
 * Direct blocks owned by one section or preamble, in native order.
 *
 * @param blocks the direct blocks, including those that supply no counted prose
 */
public record ProseBody(List<BodyBlock> blocks) {

    /**
     * Retains immutable collections from the native parse.
     */
    public ProseBody {
        blocks = List.copyOf(blocks);
    }

    /**
     * Gives the directly owned prose without nested blocks or continuations.
     *
     * @return paragraph occurrences in their native order
     */
    public List<BodyParagraph> paragraphs() {
        return this.blocks().stream().flatMap(block -> block.paragraphs().stream()).toList();
    }
}
