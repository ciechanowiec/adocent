package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * Full native paragraph extents and locally supplied target documents for reference checks.
 *
 * @param paragraphs all native prose occurrences, including independent cells and attached paragraphs
 * @param documents  independently assessed local target documents
 * @param scopes     exact paragraph-to-sibling-list occurrence ownership
 */
public record ReferenceContext(
    List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes
) {

    /**
     * Retains immutable facts from the existing parse and the supplied target documents.
     */
    public ReferenceContext {
        paragraphs = List.copyOf(paragraphs);
        documents = List.copyOf(documents);
        scopes = List.copyOf(scopes);
    }

    /**
     * Preserves construction without native paragraph-to-list occurrence assessment.
     *
     * @param paragraphs native paragraphs
     * @param documents  supplied target facts
     */
    public ReferenceContext(List<BodyParagraph> paragraphs, List<ReferenceDocument> documents) {
        this(paragraphs, documents, List.of());
    }
}
