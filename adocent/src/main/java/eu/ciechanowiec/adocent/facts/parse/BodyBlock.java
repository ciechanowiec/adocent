package eu.ciechanowiec.adocent.facts.parse;

import java.util.List;

/**
 * One direct native block, retaining the boundary around its counted paragraphs.
 *
 * @param kind       the native block context
 * @param paragraphs direct prose or ordered-item openings, excluding nested content
 */
public record BodyBlock(String kind, List<BodyParagraph> paragraphs) {

    /**
     * Retains immutable paragraph occurrences from the native parse.
     */
    public BodyBlock {
        paragraphs = List.copyOf(paragraphs);
    }
}
