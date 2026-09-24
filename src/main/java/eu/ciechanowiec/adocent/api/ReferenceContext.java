package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * Full native paragraph extents and locally supplied target documents for reference checks.
 *
 * @param paragraphs all native prose occurrences, including independent cells and attached paragraphs
 * @param documents  independently assessed local target documents
 * @param scopes     exact paragraph-to-sibling-list occurrence ownership
 * @param visuals    assessed native visual occurrences and their local figure context
 */
public record ReferenceContext(
    List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes,
    List<NativeVisual> visuals
) {

    /**
     * Retains immutable facts from the existing parse and the supplied target documents.
     */
    public ReferenceContext {
        paragraphs = List.copyOf(paragraphs);
        documents = List.copyOf(documents);
        scopes = List.copyOf(scopes);
        visuals = List.copyOf(visuals);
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

    /**
     * Preserves construction without native visual assessment.
     *
     * @param paragraphs native prose occurrences
     * @param documents  supplied target facts
     * @param scopes     native paragraph-to-list ownership
     */
    public ReferenceContext(
        List<BodyParagraph> paragraphs, List<ReferenceDocument> documents, List<ReferenceScope> scopes
    ) {
        this(paragraphs, documents, scopes, List.of());
    }
}
