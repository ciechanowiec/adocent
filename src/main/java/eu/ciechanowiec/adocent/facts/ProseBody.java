package eu.ciechanowiec.adocent.facts;

import java.util.List;

/**
 * Prose paragraphs and item openings directly owned by one section or preamble.
 *
 * @param paragraphs the directly owned prose, excluding nested blocks and continuations
 */
public record ProseBody(List<BodyParagraph> paragraphs) {

    /**
     * Retains immutable collections from the native parse.
     */
    public ProseBody {
        paragraphs = List.copyOf(paragraphs);
    }
}
